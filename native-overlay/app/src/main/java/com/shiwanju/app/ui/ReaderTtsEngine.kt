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
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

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
 * Readest local TTS adapter, following shengyu-offline-tts:
 * - initialize the selected Android TTS provider through a cancellable continuation;
 * - wait for utterance callbacks instead of assuming speak() means playback;
 * - enumerate real provider voices and prefer installed offline Chinese voices;
 * - serialize long-document playback as completed utterances.
 *
 * No cloud speech endpoint or bundled model is used. Speech models are supplied
 * by Android TTS providers installed on the device.
 */
internal class ReaderTtsController(
    context: Context,
    private val enginePackage: String? = null,
    private val onStatus: (String) -> Unit,
    private val onProgress: (Int, Int) -> Unit,
    private val onVoices: (List<ReaderTtsVoice>) -> Unit
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val callbacks = ConcurrentHashMap<String, CancellableContinuation<Unit>>()

    @Volatile private var tts: TextToSpeech? = null
    @Volatile private var disposed = false
    @Volatile private var ready = false
    @Volatile private var speaking = false

    private var initJob: Job? = null
    private var playbackJob: Job? = null
    private var voicesCache: List<ReaderTtsVoice> = emptyList()
    private var requestedVoiceId: String? = null
    private var rate = 1.0f
    private var segments: List<String> = emptyList()
    private var segmentIndex = 0
    private var pendingText: String? = null
    private var paused = false
    private var playbackGeneration = 0

    init {
        retry()
    }

    private fun publish(message: String) {
        if (disposed) return
        if (Looper.myLooper() == Looper.getMainLooper()) {
            if (!disposed) onStatus(message)
        } else {
            mainHandler.post { if (!disposed) onStatus(message) }
        }
    }

    private fun runOnMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) action()
        else mainHandler.post { if (!disposed) action() }
    }

    private suspend fun initializeProvider(): Boolean = suspendCancellableCoroutine { continuation ->
        val lock = Any()
        var created: TextToSpeech? = null
        var earlyStatus: Int? = null

        fun finish(instance: TextToSpeech, status: Int) {
            if (status == TextToSpeech.SUCCESS) {
                instance.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        runOnMain {
                            if (utteranceId != null && callbacks.containsKey(utteranceId)) {
                                speaking = true
                            }
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        utteranceId?.let { id ->
                            callbacks.remove(id)?.let { callback ->
                                if (callback.isActive) callback.resume(Unit)
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        failCallback(utteranceId, "本地语音引擎合成失败")
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        failCallback(utteranceId, "本地语音引擎错误：$errorCode")
                    }

                    override fun onStop(utteranceId: String?, interrupted: Boolean) {
                        if (!interrupted) return
                        utteranceId?.let { id ->
                            callbacks.remove(id)?.let { callback ->
                                if (callback.isActive) {
                                    callback.resumeWithException(CancellationException("朗读已停止"))
                                }
                            }
                        }
                    }
                })
                runCatching {
                    instance.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                }
                tts = instance
                ready = true
                voicesCache = readVoices(instance)
                runOnMain {
                    onVoices(voicesCache)
                    publish("本地语音引擎已连接：${providerLabel(instance)} · ${voicesCache.size} 个音色")
                }
                if (continuation.isActive) continuation.resume(true)
            } else {
                ready = false
                if (tts === instance) tts = null
                instance.shutdown()
                if (continuation.isActive) continuation.resume(false)
            }
        }

        val listener = TextToSpeech.OnInitListener { status ->
            val instance = synchronized(lock) {
                created ?: run {
                    earlyStatus = status
                    null
                }
            }
            if (instance != null) finish(instance, status)
        }

        val instance = if (enginePackage.isNullOrBlank()) {
            TextToSpeech(appContext, listener)
        } else {
            TextToSpeech(appContext, listener, enginePackage)
        }
        val pendingStatus = synchronized(lock) {
            created = instance
            earlyStatus.also { earlyStatus = null }
        }
        tts = instance
        pendingStatus?.let { finish(instance, it) }

        continuation.invokeOnCancellation {
            instance.shutdown()
            if (tts === instance) tts = null
            ready = false
        }
    }

    private fun providerLabel(engine: TextToSpeech): String = runCatching {
        val packageName = engine.defaultEngine
        if (packageName.isNullOrBlank()) "手机默认 TTS"
        else {
            val info = appContext.packageManager.getApplicationInfo(packageName, 0)
            appContext.packageManager.getApplicationLabel(info).toString()
        }
    }.getOrDefault(enginePackage ?: "手机默认 TTS")

    private fun readVoices(engine: TextToSpeech): List<ReaderTtsVoice> =
        runCatching { engine.voices.orEmpty().toList() }.getOrDefault(emptyList())
            .map { voice ->
                val locale = voice.locale
                val localeLabel = runCatching {
                    locale.getDisplayName(Locale.SIMPLIFIED_CHINESE)
                }.getOrDefault(locale.toLanguageTag())
                val variant = voice.name.substringAfter('#', "")
                    .takeIf { it.isNotBlank() }
                    ?: voice.name.substringAfterLast('-', voice.name)
                        .takeIf { it != voice.name }
                val label = buildString {
                    append(localeLabel.ifBlank { locale.toLanguageTag() })
                    if (!variant.isNullOrBlank()) append(" · ").append(variant.replace('_', ' '))
                    append(if (voice.isNetworkConnectionRequired) " · 在线" else " · 离线")
                }
                ReaderTtsVoice(
                    id = voice.name,
                    label = label,
                    locale = locale.toLanguageTag(),
                    offline = !voice.isNetworkConnectionRequired
                )
            }
            .distinctBy { it.id }
            .sortedWith(compareBy<ReaderTtsVoice>(
                { if (it.offline) 0 else 1 },
                { if (it.locale.startsWith("zh", true)) 0 else 1 },
                { it.locale },
                { it.label }
            ))

    private fun applyOptions(text: String) {
        val engine = tts ?: error("本地 TTS 引擎尚未初始化")
        val hasChinese = text.any {
            it.code in 0x3400..0x9FFF || it.code in 0xF900..0xFAFF
        }
        val available = engine.voices.orEmpty().toList()
        val explicit = requestedVoiceId?.let { id -> available.firstOrNull { it.name == id } }
        val chosen = explicit ?: when {
            hasChinese -> available.firstOrNull {
                it.locale.language.equals("zh", true) && !it.isNetworkConnectionRequired
            } ?: available.firstOrNull { it.locale.language.equals("zh", true) }
            else -> null
        }

        val result = if (chosen != null) {
            engine.setVoice(chosen)
        } else {
            engine.setLanguage(if (hasChinese) Locale.SIMPLIFIED_CHINESE else Locale.getDefault())
        }
        if (result == TextToSpeech.LANG_MISSING_DATA ||
            result == TextToSpeech.LANG_NOT_SUPPORTED ||
            result == TextToSpeech.ERROR
        ) {
            if (hasChinese) {
                val fallback = engine.setLanguage(Locale.CHINESE)
                if (fallback < TextToSpeech.LANG_AVAILABLE) {
                    error("当前本地引擎没有可用的中文语音，请先在手机文字转语音设置中安装中文语音包")
                }
            } else {
                error("本地语音引擎不支持当前文本语言")
            }
        }
        engine.setSpeechRate(rate.coerceIn(0.5f, 2.5f))
    }

    private suspend fun speakPart(text: String, id: String) {
        val engine = tts ?: error("本地 TTS 引擎不可用")
        suspendCancellableCoroutine<Unit> { continuation ->
            callbacks[id] = continuation
            val result = runCatching {
                engine.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), id)
            }.getOrDefault(TextToSpeech.ERROR)
            if (result == TextToSpeech.ERROR) {
                callbacks.remove(id)
                if (continuation.isActive) {
                    continuation.resumeWithException(
                        IllegalStateException("本地语音引擎拒绝了朗读请求")
                    )
                }
            }
            continuation.invokeOnCancellation {
                callbacks.remove(id)
                runCatching { engine.stop() }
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
                pendingText = text
                publish("本地语音引擎正在初始化，连接成功后开始朗读")
                return@runOnMain
            }
            pendingText = null
            segments = splitForPlayback(text)
            segmentIndex = 0
            paused = false
            startPlayback()
        }
    }

    private fun startPlayback() {
        if (disposed || !ready || segments.isEmpty()) return
        playbackJob?.cancel()
        runCatching { tts?.stop() }
        playbackGeneration += 1
        val generation = playbackGeneration
        playbackJob = scope.launch {
            try {
                while (segmentIndex < segments.size && generation == playbackGeneration) {
                    val index = segmentIndex
                    val part = segments[index]
                    applyOptions(part)
                    speaking = true
                    publish("正在朗读 · ${index + 1}/${segments.size}")
                    speakPart(part, "readest_${generation}_$index")
                    if (generation != playbackGeneration) return@launch
                    segmentIndex = index + 1
                    onProgress(segmentIndex, segments.size)
                }
                if (generation == playbackGeneration) {
                    speaking = false
                    paused = false
                    publish("朗读完成")
                }
            } catch (_: CancellationException) {
                // Pause, stop, replacement playback, and disposal are intentional.
            } catch (error: Throwable) {
                speaking = false
                paused = false
                publish(error.message ?: "本地语音引擎朗读失败")
            }
        }
        onProgress(segmentIndex, segments.size)
    }

    fun previewVoice(id: String) {
        runOnMain {
            if (disposed || !ready) {
                publish("本地语音引擎尚未就绪，暂时无法试听")
                return@runOnMain
            }
            if (voicesCache.none { it.id == id }) {
                publish("该音色已不在当前本地引擎中")
                return@runOnMain
            }
            playbackGeneration += 1
            playbackJob?.cancel()
            playbackJob = null
            runCatching { tts?.stop() }
            val previousVoice = requestedVoiceId
            requestedVoiceId = id
            playbackJob = scope.launch {
                try {
                    val sample = "你好，这是一段本地语音试听。"
                    applyOptions(sample)
                    publish("正在试听：${voicesCache.firstOrNull { it.id == id }?.label ?: id}")
                    speakPart(sample, "readest_preview_${System.currentTimeMillis()}")
                    publish("试听完成")
                } catch (error: Throwable) {
                    if (error !is CancellationException) publish(error.message ?: "音色试听失败")
                } finally {
                    requestedVoiceId = previousVoice
                }
            }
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
                publish("所选音色已不在本地引擎中，已恢复自动选择")
            }
        }
    }

    fun pause() {
        runOnMain {
            if (!speaking || segments.isEmpty()) return@runOnMain
            paused = true
            playbackJob?.cancel()
            playbackJob = null
            runCatching { tts?.stop() }
            speaking = false
            publish("已暂停")
        }
    }

    fun resume() {
        runOnMain {
            if (!ready || !paused || segmentIndex !in segments.indices) return@runOnMain
            paused = false
            startPlayback()
        }
    }

    fun stop() {
        runOnMain {
            playbackGeneration += 1
            playbackJob?.cancel()
            playbackJob = null
            runCatching { tts?.stop() }
            pendingText = null
            segments = emptyList()
            segmentIndex = 0
            paused = false
            speaking = false
            onProgress(0, 0)
            publish(if (ready) "已停止" else "本地语音引擎未就绪")
        }
    }

    fun retry() {
        runOnMain {
            if (disposed) return@runOnMain
            playbackGeneration += 1
            playbackJob?.cancel()
            playbackJob = null
            initJob?.cancel()
            runCatching { tts?.stop() }
            runCatching { tts?.shutdown() }
            tts = null
            ready = false
            speaking = false
            paused = false
            segments = emptyList()
            segmentIndex = 0
            onProgress(0, 0)
            publish("正在连接手机已安装的本地 TTS 引擎…")
            initJob = scope.launch {
                val result = runCatching {
                    withTimeout(20_000L) { initializeProvider() }
                }.getOrElse { error ->
                    publish(
                        if (error is kotlinx.coroutines.TimeoutCancellationException)
                            "本地 TTS 引擎连接超时，请检查手机文字转语音设置"
                        else error.message ?: "本地 TTS 引擎初始化失败"
                    )
                    false
                }
                if (!disposed && result) {
                    val pending = pendingText
                    pendingText = null
                    if (!pending.isNullOrBlank()) speak(pending)
                } else if (!disposed && !result) {
                    publish("本地 TTS 引擎初始化失败，请检查是否安装并启用了语音服务")
                }
            }
        }
    }

    private fun failCallback(id: String?, message: String) {
        id?.let { key ->
            callbacks.remove(key)?.let { callback ->
                if (callback.isActive) callback.resumeWithException(IllegalStateException(message))
            }
        }
    }

    fun release() {
        if (disposed) return
        disposed = true
        playbackGeneration += 1
        playbackJob?.cancel()
        initJob?.cancel()
        callbacks.values.toList().forEach { callback ->
            if (callback.isActive) callback.cancel(CancellationException("Readest disposed"))
        }
        callbacks.clear()
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
        ready = false
        speaking = false
        scope.cancel()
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

private fun splitForPlayback(source: String): List<String> {
    val maxLength = TextToSpeech.getMaxSpeechInputLength().coerceIn(200, 3000)
    val paragraphs = source
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .split(Regex("\\n+"))
        .map { it.trim() }
        .filter { it.isNotBlank() }
    val result = mutableListOf<String>()
    for (paragraph in paragraphs) {
        val sentences = paragraph.split(Regex("(?<=[。！？!?；;])"))
        var buffer = StringBuilder()
        fun flush() {
            buffer.toString().trim().takeIf { it.isNotBlank() }?.let(result::add)
            buffer = StringBuilder()
        }
        for (sentence in sentences) {
            if (sentence.length > maxLength) {
                flush()
                var offset = 0
                while (offset < sentence.length) {
                    val end = (offset + maxLength).coerceAtMost(sentence.length)
                    result += sentence.substring(offset, end)
                    offset = end
                }
            } else {
                if (buffer.isNotEmpty() && buffer.length + sentence.length > maxLength) flush()
                buffer.append(sentence)
            }
        }
        flush()
    }
    return result
}
