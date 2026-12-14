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
 * Readest local-engine adapter. This replaces the previous standalone TTS
 * implementation and follows the provider discovery/selection model used by
 * shengyu-offline-tts: each installed Android TTS service is an engine, and
 * speech is sent directly to that on-device service (no cloud synthesis).
 */
internal class ReaderTtsController(
    context: Context,
    private val enginePackage: String? = null,
    private val onStatus: (String) -> Unit,
    private val onProgress: (Int, Int) -> Unit,
    private val onVoices: (List<ReaderTtsVoice>) -> Unit
) {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var disposed = false
    private var initialized = false
    private var ready = false
    private var speaking = false
    private var generation = 0
    private var requestText: String? = null
    private var segments: List<String> = emptyList()
    private var segmentIndex = 0
    private var rate = 1f
    private var requestedVoiceId: String? = null
    private var activeUtteranceId: String? = null
    private var voicesCache: List<ReaderTtsVoice> = emptyList()

    private val initTimeout = Runnable {
        if (!disposed && !initialized && !ready) {
            publish("本地语音引擎连接超时，请检查已安装的文字转语音引擎")
        }
    }

    init { connect() }

    private fun publish(message: String) {
        if (disposed) return
        if (Looper.myLooper() == Looper.getMainLooper()) onStatus(message)
        else main.post { if (!disposed) onStatus(message) }
    }

    private fun connect() {
        if (disposed) return
        val token = ++generation
        initialized = false
        ready = false
        speaking = false
        main.removeCallbacks(initTimeout)
        publish(if (enginePackage.isNullOrBlank()) "正在连接手机本地默认语音引擎…" else "正在连接本地语音引擎…")
        main.postDelayed(initTimeout, 20000L)
        try {
            val listener = TextToSpeech.OnInitListener { status ->
                main.post {
                    if (disposed || token != generation) return@post
                    initialized = true
                    main.removeCallbacks(initTimeout)
                    if (status != TextToSpeech.SUCCESS) {
                        ready = false
                        voicesCache = emptyList()
                        onVoices(emptyList())
                        publish("本地语音引擎初始化失败（$status），请检查该引擎及其语音包")
                    } else {
                        onInitialized()
                    }
                }
            }
            val instance = if (enginePackage.isNullOrBlank()) {
                TextToSpeech(appContext, listener)
            } else {
                TextToSpeech(appContext, listener, enginePackage)
            }
            tts = instance
        } catch (error: Throwable) {
            initialized = true
            main.removeCallbacks(initTimeout)
            publish("本地语音引擎启动失败：${error.message ?: error.javaClass.simpleName}")
        }
    }

    private fun onInitialized() {
        val engine = tts ?: run {
            publish("本地语音引擎未返回有效实例，请重新连接")
            return
        }
        runCatching {
            engine.setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build())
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
                    segmentIndex++
                    onProgress(segmentIndex, segments.size)
                    if (segmentIndex < segments.size) enqueueCurrent()
                    else {
                        speaking = false
                        activeUtteranceId = null
                        publish("朗读完成")
                    }
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = reportError(utteranceId, null)
            override fun onError(utteranceId: String?, errorCode: Int) = reportError(utteranceId, errorCode)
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
        voicesCache = readVoices(engine)
        onVoices(voicesCache)
        configureChinese(engine)
        val provider = enginePackage ?: runCatching { engine.defaultEngine }.getOrNull()
        val label = installedEngines(appContext).firstOrNull { it.packageName == provider }?.label
            ?: if (provider.isNullOrBlank()) "手机系统默认引擎" else provider
        val offlineChinese = voicesCache.count { it.offline && it.locale.startsWith("zh", true) }
        publish("已连接本地引擎：$label · 中文离线音色 $offlineChinese 个")
        val pending = requestText
        requestText = null
        if (!pending.isNullOrBlank()) beginPlayback(pending)
    }

    private fun readVoices(engine: TextToSpeech): List<ReaderTtsVoice> {
        val raw = runCatching { engine.voices.orEmpty().toList() }.getOrDefault(emptyList())
        return raw.map { voice ->
            val locale = voice.locale
            val localeLabel = runCatching { locale.getDisplayName(Locale.SIMPLIFIED_CHINESE) }
                .getOrDefault(locale.toLanguageTag())
            val variant = voice.name.substringAfter('#', "").takeIf { it.isNotBlank() }
                ?: voice.name.substringAfterLast('-', voice.name).takeIf { it != voice.name }
            val label = buildString {
                append(localeLabel.ifBlank { locale.toLanguageTag() })
                if (!variant.isNullOrBlank()) append(" · ").append(variant.replace('_', ' '))
                append(if (voice.isNetworkConnectionRequired) " · 在线" else " · 本地")
            }
            ReaderTtsVoice(voice.name, label, locale.toLanguageTag(), !voice.isNetworkConnectionRequired)
        }.distinctBy { it.id }
            .sortedWith(compareBy<ReaderTtsVoice>(
                { if (it.locale.startsWith("zh", true) && it.offline) 0 else if (it.offline) 1 else 2 },
                { it.locale }, { it.label }
            ))
    }

    private fun configureChinese(engine: TextToSpeech) {
        val installed = runCatching { engine.voices.orEmpty().toList() }.getOrDefault(emptyList())
        val preferred = installed.firstOrNull { it.locale.language.equals("zh", true) && !it.isNetworkConnectionRequired }
            ?: installed.firstOrNull { it.locale.language.equals("zh", true) }
        val result = if (preferred != null) runCatching { engine.setVoice(preferred) }.getOrDefault(TextToSpeech.ERROR)
            else runCatching { engine.setLanguage(Locale.SIMPLIFIED_CHINESE) }.getOrDefault(TextToSpeech.ERROR)
        runCatching { engine.setSpeechRate(rate) }
        if (result < TextToSpeech.LANG_AVAILABLE) {
            publish("本地引擎已连接，但没有可用的中文语音数据；请先在本机引擎中安装中文音色")
        }
    }

    private fun applyVoice(text: String): Boolean {
        val engine = tts ?: return false
        val chineseText = text.any { it.code in 0x3400..0x9FFF || it.code in 0xF900..0xFAFF }
        val voices = runCatching { engine.voices.orEmpty().toList() }.getOrDefault(emptyList())
        val explicit = requestedVoiceId?.let { id -> voices.firstOrNull { it.name == id } }
        val chosen = if (chineseText) {
            explicit?.takeIf { it.locale.language.equals("zh", true) }
                ?: voices.firstOrNull { it.locale.language.equals("zh", true) && !it.isNetworkConnectionRequired }
                ?: voices.firstOrNull { it.locale.language.equals("zh", true) }
        } else explicit
        var result = when {
            chosen != null -> runCatching { engine.setVoice(chosen) }.getOrDefault(TextToSpeech.ERROR)
            chineseText -> runCatching { engine.setLanguage(Locale.SIMPLIFIED_CHINESE) }.getOrDefault(TextToSpeech.ERROR)
            else -> TextToSpeech.LANG_AVAILABLE
        }
        if (chineseText && result < TextToSpeech.LANG_AVAILABLE) {
            result = runCatching { engine.setLanguage(Locale.CHINESE) }.getOrDefault(TextToSpeech.ERROR)
        }
        runCatching { engine.setSpeechRate(rate) }
        if (chineseText && result < TextToSpeech.LANG_AVAILABLE) {
            publish("当前本地引擎没有可用的中文音色，请在该引擎中安装中文语音包")
            return false
        }
        return true
    }

    private fun isActive(id: String?): Boolean = !disposed && id != null && id == activeUtteranceId

    private fun reportError(id: String?, code: Int?) {
        main.post {
            if (!isActive(id)) return@post
            speaking = false
            activeUtteranceId = null
            publish("本地语音朗读失败${code?.let { "（错误码 $it）" } ?: ""}，请检查引擎语音包和媒体音量")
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
            if (ready && id != null && voicesCache.none { it.id == id }) {
                requestedVoiceId = null
                publish("所选本地音色已不可用，已恢复自动选择离线中文音色")
            }
        }
    }

    fun speak(text: String) {
        runOnMain {
            if (disposed) return@runOnMain
            if (text.isBlank()) {
                publish("当前没有可朗读的正文")
                return@runOnMain
            }
            if (!ready) {
                requestText = text
                publish(if (initialized) "本地引擎未就绪，请点击重新连接" else "本地引擎连接中，连接成功后自动开始朗读")
                return@runOnMain
            }
            beginPlayback(text)
        }
    }

    private fun beginPlayback(text: String) {
        if (!ready || disposed) return
        val chunks = splitForSpeech(text)
        if (chunks.isEmpty()) {
            publish("当前没有可朗读的正文")
            return
        }
        runCatching { tts?.stop() }
        generation++
        segments = chunks
        segmentIndex = 0
        speaking = false
        activeUtteranceId = null
        onProgress(0, segments.size)
        enqueueCurrent()
    }

    private fun enqueueCurrent() {
        val engine = tts ?: return
        if (!ready || segmentIndex !in segments.indices) return
        val text = segments[segmentIndex]
        if (!applyVoice(text)) {
            speaking = false
            segments = emptyList()
            segmentIndex = 0
            onProgress(0, 0)
            return
        }
        val id = "readest_local_${generation}_${segmentIndex}"
        activeUtteranceId = id
        val result = runCatching { engine.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), id) }
            .getOrDefault(TextToSpeech.ERROR)
        if (result == TextToSpeech.ERROR) {
            activeUtteranceId = null
            speaking = false
            publish("本地引擎拒绝了朗读请求，请确认所选引擎已安装并启用")
        }
    }

    fun pause() {
        runOnMain {
            if (!ready || segments.isEmpty() || segmentIndex !in segments.indices) return@runOnMain
            generation++
            activeUtteranceId = null
            runCatching { tts?.stop() }
            speaking = false
            publish("已暂停")
        }
    }

    fun resume() {
        runOnMain {
            if (!ready || segments.isEmpty() || segmentIndex !in segments.indices) return@runOnMain
            generation++
            enqueueCurrent()
        }
    }

    fun stop() {
        runOnMain {
            generation++
            requestText = null
            activeUtteranceId = null
            runCatching { tts?.stop() }
            speaking = false
            segments = emptyList()
            segmentIndex = 0
            onProgress(0, 0)
            publish(if (ready) "已停止" else "本地引擎未就绪")
        }
    }

    fun retry() {
        runOnMain {
            if (disposed) return@runOnMain
            generation++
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
        generation++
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
                    intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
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
            }.distinctBy { it.packageName }
                .sortedWith(compareBy<ReaderTtsEngineInfo>(
                    { if (it.packageName == "org.nobody.multitts") 0 else 1 },
                    { it.label.lowercase(Locale.ROOT) }
                ))
        }
    }
}

private fun splitForSpeech(source: String): List<String> {
    val max = TextToSpeech.getMaxSpeechInputLength().coerceIn(200, 3000)
    val paragraphs = source.replace("\r\n", "\n").replace('\r', '\n')
        .split(Regex("\\n+")).map { it.trim() }.filter { it.isNotBlank() }
    val output = mutableListOf<String>()
    paragraphs.forEach { paragraph ->
        val sentences = paragraph.split(Regex("(?<=[。！？!?；;])")).filter { it.isNotBlank() }
        var buffer = StringBuilder()
        fun flush() {
            if (buffer.isNotEmpty()) output += buffer.toString().trim()
            buffer = StringBuilder()
        }
        sentences.forEach { sentence ->
            if (sentence.length > max) {
                flush()
                sentence.chunked(max).forEach { output += it }
            } else {
                if (buffer.length + sentence.length > max) flush()
                buffer.append(sentence)
            }
        }
        flush()
    }
    return output
}
