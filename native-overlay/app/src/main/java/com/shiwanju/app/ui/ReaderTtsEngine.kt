package com.shiwanju.app.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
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
    private var tts: TextToSpeech? = null
    private var chunks: List<String> = emptyList()
    private var current = 0
    private var rate = 1f
    private var selectedVoice: String? = null
    private var disposed = false
    private var session = 0
    var ready: Boolean = false
        private set
    var speaking: Boolean = false
        private set

    init {
        onStatus("正在连接系统朗读服务…")
        tts = if (enginePackage.isNullOrBlank()) {
            TextToSpeech(appContext) { status -> onInitialized(status) }
        } else {
            TextToSpeech(appContext, { status -> onInitialized(status) }, enginePackage)
        }
    }

    private fun onInitialized(status: Int) {
        if (disposed) return
        if (status != TextToSpeech.SUCCESS) {
            ready = false
            onVoices(emptyList())
            onStatus("朗读引擎初始化失败，请更换系统引擎或检查引擎数据")
            return
        }
        val engine = tts ?: return
        ready = true
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                speaking = true
                onStatus("正在朗读")
            }
            override fun onDone(utteranceId: String?) {
                if (disposed || utteranceId != "reader_${session}_$current") return
                current += 1
                onProgress(current, chunks.size)
                if (current < chunks.size) speakCurrent() else {
                    speaking = false
                    onStatus("朗读完成")
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (utteranceId?.startsWith("reader_${session}_") == true) {
                    speaking = false
                    onStatus("朗读失败，请检查所选音色或网络连接")
                }
            }
            override fun onError(utteranceId: String?, errorCode: Int) {
                if (utteranceId?.startsWith("reader_${session}_") == true) {
                    speaking = false
                    onStatus("朗读失败（错误码：$errorCode）")
                }
            }
        })
        val available = voices()
        onVoices(available)
        applyVoiceAndRate()
        val engineLabel = runCatching {
            appContext.packageManager.getApplicationLabel(
                appContext.packageManager.getApplicationInfo(engine.defaultEngine ?: "", 0)
            ).toString()
        }.getOrNull() ?: engine.defaultEngine ?: "系统默认引擎"
        onStatus(if (available.isEmpty()) "已连接：$engineLabel（引擎未提供音色列表）" else "已连接：$engineLabel · ${available.size} 个音色")
    }

    fun voices(): List<ReaderTtsVoice> = tts?.voices.orEmpty().map { voice ->
        val localeName = runCatching { voice.locale.getDisplayName(Locale.getDefault()) }.getOrDefault(voice.locale.toLanguageTag())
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
        tts?.setSpeechRate(rate)
    }

    fun setVoice(id: String?) {
        selectedVoice = id
        val engine = tts ?: return
        val voice = if (id.isNullOrBlank()) engine.defaultVoice
            else engine.voices.orEmpty().firstOrNull { it.name == id }
        if (voice != null) engine.setVoice(voice)
    }

    fun speak(text: String) {
        if (!ready) {
            onStatus("朗读引擎尚未就绪，请稍后重试")
            return
        }
        chunks = splitReaderTtsText(text)
        current = 0
        session += 1
        onProgress(0, chunks.size)
        if (chunks.isEmpty()) {
            onStatus("没有可朗读的正文，请确认文件内容已成功加载")
            return
        }
        applyVoiceAndRate()
        speakCurrent()
    }

    fun pause() {
        if (!ready || !speaking) return
        session += 1
        tts?.stop()
        speaking = false
        onStatus("已暂停")
    }

    fun resume() {
        if (!ready || chunks.isEmpty() || current >= chunks.size) return
        session += 1
        applyVoiceAndRate()
        speakCurrent()
    }

    fun stop() {
        session += 1
        tts?.stop()
        speaking = false
        chunks = emptyList()
        current = 0
        onProgress(0, 0)
        onStatus(if (ready) "已停止" else "朗读引擎未就绪")
    }

    private fun applyVoiceAndRate() {
        val engine = tts ?: return
        val voice = selectedVoice?.let { id -> engine.voices.orEmpty().firstOrNull { it.name == id } }
            ?: engine.defaultVoice
        if (voice != null) engine.setVoice(voice)
        engine.setSpeechRate(rate)
    }

    private fun speakCurrent() {
        val engine = tts ?: return
        if (current !in chunks.indices) return
        val id = "reader_${session}_$current"
        val result = engine.speak(chunks[current], TextToSpeech.QUEUE_FLUSH, null, id)
        if (result == TextToSpeech.ERROR) {
            speaking = false
            onStatus("系统 TTS 拒绝开始朗读，请检查引擎语言数据")
        }
    }

    fun release() {
        if (disposed) return
        disposed = true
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
                context.packageManager.queryIntentServices(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.queryIntentServices(intent, PackageManager.MATCH_ALL)
            }
            return services.mapNotNull { resolve ->
                val service = resolve.serviceInfo ?: return@mapNotNull null
                ReaderTtsEngineInfo(
                    service.packageName,
                    runCatching { resolve.loadLabel(context.packageManager).toString() }.getOrDefault(service.packageName)
                )
            }.distinctBy { it.packageName }.sortedBy { it.label }
        }
    }
}

private fun splitReaderTtsText(text: String): List<String> {
    val maxLength = TextToSpeech.getMaxSpeechInputLength().coerceAtMost(2800).coerceAtLeast(200)
    return text.split(Regex("\\n+")).filter { it.isNotBlank() }.flatMap { paragraph ->
        if (paragraph.length <= maxLength) listOf(paragraph)
        else paragraph.chunked(maxLength)
    }
}
