package com.shiwanju.app.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale

internal data class ReaderTtsVoice(val id: String, val label: String, val locale: String, val offline: Boolean)
internal data class ReaderTtsEngineInfo(val packageName: String, val label: String)

internal class ReaderTtsController(
    context: Context,
    private val enginePackage: String?,
    private val onStatus: (String) -> Unit,
    private val onProgress: (Int, Int) -> Unit,
    private val onVoices: (List<ReaderTtsVoice>) -> Unit
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var chunks: List<String> = emptyList()
    private var current = 0
    private var rate = 1f
    private var selectedVoice: String? = null
    private var pendingText: String? = null
    private var disposed = false
    var ready: Boolean = false
        private set
    var speaking: Boolean = false
        private set
    private var session = 0
    private var initializationFinished = false
    private var fallbackAttempted = false
    private var engineGeneration = 0

    private val initializationTimeout = Runnable {
        if (!disposed && !ready && !initializationFinished) {
            initializationFinished = true
            publish("朗读引擎连接超时，可检查系统语音服务后点击重试")
        }
    }

    init {
        publish("正在连接系统朗读服务…")
        connectEngine(enginePackage)
    }

    // Always serialize engine callbacks on the main thread. Android may invoke the
    // initialization callback before the constructor assignment has completed.
    private fun connectEngine(packageName: String?) {
        val generation = ++engineGeneration
        initializationFinished = false
        mainHandler.removeCallbacks(initializationTimeout)
        mainHandler.postDelayed(initializationTimeout, 15000L)
        val created = runCatching {
            if (packageName.isNullOrBlank()) {
                TextToSpeech(appContext) { status ->
                    mainHandler.post { onInitialized(generation, packageName, status) }
                }
            } else {
                TextToSpeech(appContext, { status ->
                    mainHandler.post { onInitialized(generation, packageName, status) }
                }, packageName)
            }
        }.getOrElse { error ->
            initializationFinished = true
            mainHandler.removeCallbacks(initializationTimeout)
            ready = false
            publish("无法启动朗读引擎：${error.localizedMessage ?: "系统服务不可用"}")
            return
        }
        tts = created
    }

    fun retry() {
        if (disposed) return
        mainHandler.removeCallbacks(initializationTimeout)
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
        speaking = false
        initializationFinished = false
        fallbackAttempted = false
        publish("正在重新连接系统朗读服务…")
        connectEngine(enginePackage)
    }

    private fun publish(message: String) {
        if (!disposed) mainHandler.post { if (!disposed) onStatus(message) }
    }

    private fun onInitialized(generation: Int, packageName: String?, status: Int) {
        if (disposed || generation != engineGeneration) return
        if (status != TextToSpeech.SUCCESS) {
            ready = false
            onVoices(emptyList())
            // A user-selected provider can be installed but unavailable/broken.
            // Retry once with Android's configured default provider before failing.
            if (!packageName.isNullOrBlank() && !fallbackAttempted) {
                fallbackAttempted = true
                tts?.shutdown()
                tts = null
                publish("所选朗读引擎连接失败，正在尝试系统默认引擎…")
                connectEngine(null)
                return
            }
            initializationFinished = true
            mainHandler.removeCallbacks(initializationTimeout)
            publish("朗读引擎初始化失败，请检查系统文字转语音服务；可点击重试")
            return
        }

        initializationFinished = true
        mainHandler.removeCallbacks(initializationTimeout)
        val engine = tts ?: return
        ready = true
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                mainHandler.post {
                    if (!disposed && isCurrentUtterance(utteranceId)) {
                        speaking = true
                        onStatus("正在朗读")
                    }
                }
            }

            override fun onDone(utteranceId: String?) {
                mainHandler.post {
                    if (disposed || !isCurrentUtterance(utteranceId)) return@post
                    current += 1
                    onProgress(current, chunks.size)
                    if (current < chunks.size) {
                        speakCurrent()
                    } else {
                        speaking = false
                        onStatus("朗读完成")
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                handleUtteranceError(utteranceId, null)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                handleUtteranceError(utteranceId, errorCode)
            }
        })
        val availableVoices = runCatching { voices() }.getOrDefault(emptyList())
        onVoices(availableVoices)
        applyVoiceAndRate(null)
        val engineLabel = runCatching {
            appContext.packageManager.getApplicationLabel(
                appContext.packageManager.getApplicationInfo(engine.defaultEngine ?: "", 0)
            ).toString()
        }.getOrNull() ?: engine.defaultEngine ?: "系统默认引擎"
        onStatus(if (availableVoices.isEmpty()) "已连接：$engineLabel（未发现可用音色）"
            else "已连接：$engineLabel · ${availableVoices.size} 个音色")

        val queued = pendingText
        pendingText = null
        if (!queued.isNullOrBlank()) speak(queued)
    }

    private fun isCurrentUtterance(utteranceId: String?): Boolean =
        utteranceId == "reader_${session}_$current"

    private fun handleUtteranceError(utteranceId: String?, errorCode: Int?) {
        mainHandler.post {
            if (disposed || utteranceId?.startsWith("reader_${session}_") != true) return@post
            speaking = false
            onStatus(if (errorCode == null) "朗读失败，请检查当前引擎的语音数据"
                else "朗读失败（错误码：$errorCode），请更换音色或朗读引擎")
        }
    }

    fun voices(): List<ReaderTtsVoice> = tts?.voices.orEmpty().map { voice ->
        val localeName = runCatching { voice.locale.getDisplayName(Locale.getDefault()) }
            .getOrDefault(voice.locale.toLanguageTag())
        val variant = voice.name.substringAfter('#', "").takeIf { it.isNotBlank() }
            ?: voice.name.substringAfterLast('-', voice.name).takeIf { it != voice.name }
        val label = buildString {
            append(localeName.ifBlank { voice.locale.toLanguageTag() })
            if (!variant.isNullOrBlank()) append(" · ").append(variant.replace('_', ' '))
            if (voice.isNetworkConnectionRequired) append(" · 在线") else append(" · 离线")
        }
        ReaderTtsVoice(voice.name, label, voice.locale.toLanguageTag(), !voice.isNetworkConnectionRequired)
    }.distinctBy { it.id }
        .sortedWith(compareBy<ReaderTtsVoice>({ if (it.offline) 0 else 1 }, { it.locale }, { it.label }))

    fun setRate(value: Float) {
        rate = value.coerceIn(0.5f, 2.5f)
        runCatching { tts?.setSpeechRate(rate) }
    }

    fun setVoice(id: String?) {
        selectedVoice = id
        if (ready) {
            val applied = applyVoiceAndRate(null)
            if (!applied) publish("所选音色不可用，请选择中文音色或恢复默认音色")
        }
    }

    private fun applyVoiceAndRate(sampleText: String?): Boolean {
        val engine = tts ?: return false
        val available = engine.voices.orEmpty()
        val explicit = selectedVoice?.let { id -> available.firstOrNull { it.name == id } }
        val chineseText = sampleText?.any { it.code in 0x3400..0x9FFF || it.code in 0xF900..0xFAFF } == true

        // A previously saved English/other-language voice must never override a
        // Chinese passage. Prefer an installed offline Chinese voice, then an
        // online Chinese voice, and finally ask Android for Simplified Chinese.
        val chineseVoice = if (chineseText) {
            available.firstOrNull { it.locale.language.equals("zh", true) && !it.isNetworkConnectionRequired }
                ?: available.firstOrNull { it.locale.language.equals("zh", true) }
        } else null
        val voice: Voice? = when {
            chineseText -> explicit?.takeIf { it.locale.language.equals("zh", true) } ?: chineseVoice
            else -> explicit
        }

        var languageResult = runCatching {
            when {
                voice != null -> engine.setVoice(voice)
                chineseText -> engine.setLanguage(Locale.SIMPLIFIED_CHINESE)
                else -> TextToSpeech.LANG_AVAILABLE
            }
        }.getOrDefault(TextToSpeech.ERROR)

        // Some providers list voices that they cannot activate. Fall back through
        // the selected voice locale and then Android's Chinese locale resolver.
        if (voice != null && languageResult != TextToSpeech.SUCCESS) {
            languageResult = runCatching { engine.setLanguage(voice.locale) }
                .getOrDefault(TextToSpeech.ERROR)
        }
        if (chineseText && languageResult in setOf(
                TextToSpeech.LANG_MISSING_DATA,
                TextToSpeech.LANG_NOT_SUPPORTED,
                TextToSpeech.ERROR
            )) {
            languageResult = runCatching { engine.setLanguage(Locale.SIMPLIFIED_CHINESE) }
                .getOrDefault(TextToSpeech.ERROR)
        }
        runCatching { engine.setSpeechRate(rate) }
        if (chineseText && languageResult in setOf(
                TextToSpeech.LANG_MISSING_DATA,
                TextToSpeech.LANG_NOT_SUPPORTED,
                TextToSpeech.ERROR
            )) {
            publish("系统默认朗读引擎没有可用的中文语音数据，请在手机文字转语音设置中安装中文语音")
            return false
        }
        return true
    }

    fun speak(text: String) {
        if (disposed) return
        if (!ready) {
            if (text.isBlank()) {
                publish("没有可朗读的正文，请确认文件内容已成功加载")
            } else {
                // Keep the user's request while a slow provider is connecting. If the
                // callback arrives after the timeout, playback can still start.
                pendingText = text
                publish(if (initializationFinished) "朗读服务响应较慢，仍在等待连接；连接成功后会自动开始"
                    else "朗读引擎连接中，连接完成后将自动开始朗读")
            }
            return
        }
        val nextChunks = splitReaderTtsText(text)
        if (nextChunks.isEmpty()) {
            publish("没有可朗读的正文，请确认文件内容已成功加载")
            return
        }
        tts?.stop()
        chunks = nextChunks
        current = 0
        session += 1
        speaking = false
        onProgress(0, chunks.size)
        speakCurrent()
    }

    fun pause() {
        if (!ready || chunks.isEmpty() || current >= chunks.size) return
        session += 1
        tts?.stop()
        speaking = false
        onStatus("已暂停")
    }

    fun resume() {
        if (!ready || chunks.isEmpty() || current >= chunks.size) return
        session += 1
        speakCurrent()
    }

    fun stop() {
        session += 1
        pendingText = null
        tts?.stop()
        speaking = false
        chunks = emptyList()
        current = 0
        onProgress(0, 0)
        onStatus(if (ready) "已停止" else "朗读引擎未就绪")
    }

    private fun speakCurrent() {
        val engine = tts ?: return
        if (!ready || current !in chunks.indices) return
        if (!applyVoiceAndRate(chunks[current])) {
            speaking = false
            chunks = emptyList()
            current = 0
            onProgress(0, 0)
            return
        }
        val id = "reader_${session}_$current"
        val result = runCatching {
            engine.speak(chunks[current], TextToSpeech.QUEUE_FLUSH, null, id)
        }.getOrElse { TextToSpeech.ERROR }
        if (result == TextToSpeech.ERROR) {
            speaking = false
            onStatus("系统 TTS 无法开始朗读，请检查引擎语言数据、音色或系统朗读服务")
        }
    }

    fun release() {
        if (disposed) return
        disposed = true
        mainHandler.removeCallbacks(initializationTimeout)
        pendingText = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
        speaking = false
    }

    companion object {
        fun installedEngines(context: Context): List<ReaderTtsEngineInfo> {
            val intent = Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE)
            val services = if (Build.VERSION.SDK_INT >= 33) {
                context.packageManager.queryIntentServices(
                    intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.queryIntentServices(intent, PackageManager.MATCH_ALL)
            }
            return services.mapNotNull { resolve ->
                val service = resolve.serviceInfo ?: return@mapNotNull null
                ReaderTtsEngineInfo(
                    service.packageName,
                    runCatching { resolve.loadLabel(context.packageManager).toString() }
                        .getOrDefault(service.packageName)
                )
            }.distinctBy { it.packageName }.sortedBy { it.label }
        }
    }
}

private fun splitReaderTtsText(text: String): List<String> {
    val maxLength = TextToSpeech.getMaxSpeechInputLength().coerceAtMost(1800).coerceAtLeast(200)
    val result = mutableListOf<String>()
    text.replace('\r', '\n').split(Regex("\\n+")).filter { it.isNotBlank() }.forEach { paragraph ->
        val sentences = paragraph.split(Regex("(?<=[。！？!?；;])")).filter { it.isNotBlank() }
        var buffer = StringBuilder()
        fun flush() {
            val value = buffer.toString().trim()
            if (value.isNotEmpty()) result += value
            buffer = StringBuilder()
        }
        sentences.forEach { sentence ->
            if (sentence.length <= maxLength) {
                if (buffer.isNotEmpty() && buffer.length + sentence.length > maxLength) flush()
                buffer.append(sentence)
            } else {
                flush()
                var start = 0
                while (start < sentence.length) {
                    val remaining = sentence.codePointCount(start, sentence.length)
                    val count = minOf(maxLength, remaining)
                    val end = sentence.offsetByCodePoints(start, count)
                    result += sentence.substring(start, end)
                    start = end
                }
            }
        }
        flush()
    }
    return result
}
