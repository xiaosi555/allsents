package com.shiwanju.app.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale

internal data class ReaderTtsVoice(
    val id: String,
    val label: String,
    val locale: String,
    val offline: Boolean
)

internal data class ReaderTtsEngineInfo(
    val packageName: String,
    val label: String
)

/**
 * Readest's standalone Android TTS controller.
 *
 * Phase one intentionally uses Android's configured default TTS provider only.
 * The controller owns one TextToSpeech instance, all calls are serialized onto
 * the main thread, and each playback request has its own generation token.
 * Third-party provider discovery/switching will be added as a separate phase.
 */
internal class ReaderTtsController(
    context: Context,
    @Suppress("UNUSED_PARAMETER") enginePackage: String? = null,
    private val onStatus: (String) -> Unit,
    private val onProgress: (Int, Int) -> Unit,
    private val onVoices: (List<ReaderTtsVoice>) -> Unit
) {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    private var tts: TextToSpeech? = null
    private var disposed = false
    private var initialized = false
    private var initGeneration = 0
    private var playbackGeneration = 0
    private var requestText: String? = null
    private var segments: List<String> = emptyList()
    private var segmentIndex = 0
    private var rate = 1.0f
    private var requestedVoiceId: String? = null
    private var voicesCache: List<ReaderTtsVoice> = emptyList()
    private var activeUtteranceId: String? = null

    var ready: Boolean = false
        private set
    var speaking: Boolean = false
        private set

    private val initTimeout = Runnable {
        if (!disposed && !initialized && !ready) {
            publish("系统朗读服务连接超时。请检查手机的文字转语音设置后重试")
        }
    }

    init {
        connect()
    }

    private fun publish(message: String) {
        if (disposed) return
        if (Looper.myLooper() == Looper.getMainLooper()) {
            if (!disposed) onStatus(message)
        } else {
            main.post { if (!disposed) onStatus(message) }
        }
    }

    private fun connect() {
        if (disposed) return
        val generation = ++initGeneration
        initialized = false
        ready = false
        speaking = false
        main.removeCallbacks(initTimeout)
        publish("正在启动手机系统默认朗读引擎…")
        main.postDelayed(initTimeout, 20000L)

        val instance = try {
            // No explicit engine package: use the provider selected in Android settings.
            TextToSpeech(appContext) { result ->
                main.post {
                    if (disposed || generation != initGeneration) return@post
                    handleInitialization(result)
                }
            }
        } catch (error: Throwable) {
            main.removeCallbacks(initTimeout)
            initialized = true
            publish("系统朗读服务启动失败：${error.message ?: error.javaClass.simpleName}")
            return
        }
        tts = instance
    }

    private fun handleInitialization(result: Int) {
        if (disposed) return
        initialized = true
        main.removeCallbacks(initTimeout)
        if (result != TextToSpeech.SUCCESS) {
            ready = false
            voicesCache = emptyList()
            onVoices(emptyList())
            publish("手机系统默认朗读引擎初始化失败（${result}）。请在系统设置中选择可用的文字转语音引擎")
            return
        }

        val engine = tts
        if (engine == null) {
            publish("朗读服务已返回，但引擎实例不存在，请点击重试")
            return
        }

        runCatching {
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
        }

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                main.post {
                    if (isActive(utteranceId)) {
                        speaking = true
                        publish("正在朗读 · ${segmentIndex + 1}/${segments.size}")
                    }
                }
            }

            override fun onDone(utteranceId: String?) {
                main.post {
                    if (!isActive(utteranceId)) return@post
                    segmentIndex += 1
                    onProgress(segmentIndex, segments.size)
                    if (segmentIndex < segments.size) {
                        enqueueCurrentSegment()
                    } else {
                        speaking = false
                        activeUtteranceId = null
                        publish("朗读完成")
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                reportUtteranceError(utteranceId, null)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                reportUtteranceError(utteranceId, errorCode)
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                main.post {
                    if (isActive(utteranceId)) {
                        speaking = false
                        activeUtteranceId = null
                    }
                }
            }
        })

        ready = true
        voicesCache = readVoices()
        onVoices(voicesCache)
        configureLanguageForDefault()
        val engineName = runCatching {
            val packageName = engine.defaultEngine
            if (packageName.isNullOrBlank()) "Android 系统默认引擎"
            else {
                val info = appContext.packageManager.getApplicationInfo(packageName, 0)
                appContext.packageManager.getApplicationLabel(info).toString()
            }
        }.getOrDefault("Android 系统默认引擎")
        publish("已连接：$engineName · 已发现 ${voicesCache.size} 个系统音色")

        val pending = requestText
        requestText = null
        if (!pending.isNullOrBlank()) beginPlayback(pending)
    }

    private fun readVoices(): List<ReaderTtsVoice> {
        val raw = runCatching { tts?.voices.orEmpty().toList() }.getOrDefault(emptyList())
        return raw.map { voice ->
            val locale = voice.locale
            val localeLabel = runCatching { locale.getDisplayName(Locale.getDefault()) }
                .getOrDefault(locale.toLanguageTag())
            val variant = voice.name.substringAfter('#', "")
                .takeIf { it.isNotBlank() }
                ?: voice.name.substringAfterLast('-', voice.name).takeIf { it != voice.name }
            val label = buildString {
                append(localeLabel.ifBlank { locale.toLanguageTag() })
                if (!variant.isNullOrBlank()) append(" · ").append(variant.replace('_', ' '))
                append(if (voice.isNetworkConnectionRequired) " · 在线" else " · 离线")
            }
            ReaderTtsVoice(voice.name, label, locale.toLanguageTag(), !voice.isNetworkConnectionRequired)
        }.distinctBy { it.id }
            .sortedWith(compareBy<ReaderTtsVoice>({ if (it.offline) 0 else 1 }, { it.locale }, { it.label }))
    }

    private fun configureLanguageForDefault() {
        val engine = tts ?: return
        val chinese = voicesCache
            .mapNotNull { item -> runCatching { engine.voices?.firstOrNull { it.name == item.id } }.getOrNull() }
            .filter { it.locale.language.equals("zh", ignoreCase = true) }
        val preferred = chinese.firstOrNull { !it.isNetworkConnectionRequired } ?: chinese.firstOrNull()
        val result = if (preferred != null) {
            runCatching { engine.setVoice(preferred) }.getOrDefault(TextToSpeech.ERROR)
        } else {
            runCatching { engine.setLanguage(Locale.SIMPLIFIED_CHINESE) }.getOrDefault(TextToSpeech.ERROR)
        }
        runCatching { engine.setSpeechRate(rate) }
        if (result < TextToSpeech.LANG_AVAILABLE) {
            publish("系统引擎已连接，但未确认中文语音可用；开始朗读时会再次检测")
        }
    }

    private fun applyVoiceAndLanguage(text: String): Boolean {
        val engine = tts ?: return false
        val hasChinese = text.any { it.code in 0x3400..0x9FFF || it.code in 0xF900..0xFAFF }
        val available = runCatching { engine.voices.orEmpty().toList() }.getOrDefault(emptyList())
        val explicit = requestedVoiceId?.let { id -> available.firstOrNull { it.name == id } }
        val chosen = when {
            hasChinese -> explicit?.takeIf { it.locale.language.equals("zh", true) }
                ?: available.firstOrNull { it.locale.language.equals("zh", true) && !it.isNetworkConnectionRequired }
                ?: available.firstOrNull { it.locale.language.equals("zh", true) }
            else -> explicit
        }

        var result = when {
            chosen != null -> runCatching { engine.setVoice(chosen) }.getOrDefault(TextToSpeech.ERROR)
            hasChinese -> runCatching { engine.setLanguage(Locale.SIMPLIFIED_CHINESE) }.getOrDefault(TextToSpeech.ERROR)
            else -> TextToSpeech.LANG_AVAILABLE
        }

        if (hasChinese && result < TextToSpeech.LANG_AVAILABLE) {
            result = runCatching { engine.setLanguage(Locale.CHINESE) }.getOrDefault(TextToSpeech.ERROR)
        }
        runCatching { engine.setSpeechRate(rate) }

        if (hasChinese && result < TextToSpeech.LANG_AVAILABLE) {
            publish("当前系统默认引擎没有可用的中文语音数据。请到手机「文字转语音输出」中安装中文语音")
            return false
        }
        return true
    }

    private fun isActive(id: String?): Boolean =
        !disposed && id != null && id == activeUtteranceId

    private fun reportUtteranceError(id: String?, code: Int?) {
        main.post {
            if (!isActive(id)) return@post
            speaking = false
            activeUtteranceId = null
            val detail = if (code == null) "未知错误" else "错误码 $code"
            publish("系统朗读失败（$detail）。请检查系统音量、语音数据和 TTS 引擎")
        }
    }

    fun setRate(value: Float) {
        runOnMain {
            rate = value.coerceIn(0.5f, 2.5f)
            runCatching { tts?.setSpeechRate(rate) }
        }
    }

    fun setVoice(id: String?) {
        runOnMain {
            requestedVoiceId = id
            if (ready && id != null) {
                val exists = voicesCache.any { it.id == id }
                if (!exists) {
                    requestedVoiceId = null
                    publish("之前选择的音色已不可用，已恢复系统默认音色")
                }
            }
        }
    }

    fun speak(text: String) {
        runOnMain {
            if (disposed) return@runOnMain
            if (text.isBlank()) {
                publish("没有可朗读的文字，请确认当前文档正文已加载")
                return@runOnMain
            }
            if (!ready) {
                requestText = text
                publish(if (initialized) "系统朗读引擎尚未就绪，请点击重试" else "系统朗读引擎连接中，连接成功后自动开始")
                return@runOnMain
            }
            beginPlayback(text)
        }
    }

    private fun beginPlayback(text: String) {
        if (disposed || !ready) return
        val prepared = splitText(text)
        if (prepared.isEmpty()) {
            publish("没有可朗读的文字")
            return
        }
        runCatching { tts?.stop() }
        playbackGeneration += 1
        segments = prepared
        segmentIndex = 0
        speaking = false
        activeUtteranceId = null
        onProgress(0, segments.size)
        enqueueCurrentSegment()
    }

    private fun enqueueCurrentSegment() {
        val engine = tts ?: return
        if (!ready || segmentIndex !in segments.indices) return
        val text = segments[segmentIndex]
        if (!applyVoiceAndLanguage(text)) {
            speaking = false
            segments = emptyList()
            segmentIndex = 0
            onProgress(0, 0)
            return
        }
        val id = "readest_${playbackGeneration}_${segmentIndex}"
        activeUtteranceId = id
        val result = runCatching {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), id)
        }.getOrDefault(TextToSpeech.ERROR)
        if (result == TextToSpeech.ERROR) {
            activeUtteranceId = null
            speaking = false
            publish("系统 TTS 拒绝了朗读请求，请检查系统默认引擎")
        }
    }

    fun pause() {
        runOnMain {
            if (!ready || segments.isEmpty() || segmentIndex !in segments.indices) return@runOnMain
            playbackGeneration += 1
            activeUtteranceId = null
            runCatching { tts?.stop() }
            speaking = false
            publish("已暂停")
        }
    }

    fun resume() {
        runOnMain {
            if (!ready || segments.isEmpty() || segmentIndex !in segments.indices) return@runOnMain
            playbackGeneration += 1
            enqueueCurrentSegment()
        }
    }

    fun stop() {
        runOnMain {
            playbackGeneration += 1
            requestText = null
            activeUtteranceId = null
            runCatching { tts?.stop() }
            speaking = false
            segments = emptyList()
            segmentIndex = 0
            onProgress(0, 0)
            publish(if (ready) "已停止" else "朗读引擎未就绪")
        }
    }

    fun retry() {
        runOnMain {
            if (disposed) return@runOnMain
            playbackGeneration += 1
            initGeneration += 1
            activeUtteranceId = null
            requestText = null
            segments = emptyList()
            segmentIndex = 0
            onProgress(0, 0)
            runCatching { tts?.stop() }
            runCatching { tts?.shutdown() }
            tts = null
            ready = false
            speaking = false
            connect()
        }
    }

    private fun runOnMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) action()
        else main.post { if (!disposed) action() }
    }

    fun release() {
        if (disposed) return
        disposed = true
        initGeneration += 1
        playbackGeneration += 1
        main.removeCallbacks(initTimeout)
        requestText = null
        activeUtteranceId = null
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
        ready = false
        speaking = false
    }

    companion object {
        fun installedEngines(context: Context): List<ReaderTtsEngineInfo> {
            val intent = Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE)
            val services = if (Build.VERSION.SDK_INT >= 33) {
                context.packageManager.queryIntentServices(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.queryIntentServices(intent, PackageManager.MATCH_ALL)
            }
            return services.mapNotNull { item ->
                val service = item.serviceInfo ?: return@mapNotNull null
                ReaderTtsEngineInfo(
                    service.packageName,
                    runCatching { item.loadLabel(context.packageManager).toString() }
                        .getOrDefault(service.packageName)
                )
            }.distinctBy { it.packageName }.sortedBy { it.label }
        }
    }
}

private fun splitText(text: String): List<String> {
    val maxLength = TextToSpeech.getMaxSpeechInputLength().coerceIn(200, 3500)
    val output = ArrayList<String>()
    val paragraphs = text
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .split(Regex("\n{2,}"))
        .map { it.trim().replace(Regex("""\s*\n\s*"""), " ") }
        .filter { it.isNotBlank() }

    for (paragraph in paragraphs) {
        val sentences = paragraph.split(Regex("(?<=[。！？!?；;])")).filter { it.isNotBlank() }
        var buffer = StringBuilder()

        fun flush() {
            val value = buffer.toString().trim()
            if (value.isNotEmpty()) output += value
            buffer = StringBuilder()
        }

        for (sentence in sentences) {
            if (sentence.length <= maxLength) {
                if (buffer.isNotEmpty() && buffer.length + sentence.length > maxLength) flush()
                buffer.append(sentence)
            } else {
                flush()
                var offset = 0
                while (offset < sentence.length) {
                    val end = (offset + maxLength).coerceAtMost(sentence.length)
                    output += sentence.substring(offset, end)
                    offset = end
                }
            }
        }
        flush()
    }
    return output
}
