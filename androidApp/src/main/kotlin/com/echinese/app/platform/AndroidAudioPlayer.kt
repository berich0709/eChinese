package com.echinese.app.platform

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.echinese.core.model.play.MediaRef
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.AudioState
import com.echinese.core.platform.api.MediaAsset
import java.io.File
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Android 音频播放器：演示音频用系统中文语音合成（[TextToSpeech]），网络音频用 [MediaPlayer]。
 *
 * - 网络音频先查 [MediaCacheFiles] 的本地缓存（预取 / 上次播放下过的），有本地文件就播本地文件；
 * - 全局只有一个播放器实例，[play] 会先打断当前播放；
 * - TTS 初始化与语种检查异步完成，初始化期间收到的 TTS 请求会排队等待；
 * - 初始化失败、没有中文语音、找不到文件、网络播放失败都回到 [AudioState.Failed]，不崩溃；
 * - Activity 销毁时必须调用 [release]（MainActivity.onDestroy）。
 */
class AndroidAudioPlayer(context: Context) : AudioPlayer {
    private val appContext = context.applicationContext
    private val _state = MutableStateFlow<AudioState>(AudioState.Idle)
    override val state: StateFlow<AudioState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ttsFailure: String? = null
    private var pendingTts: PendingTts? = null
    private var utteranceId: String? = null
    private var utteranceSeq = 0

    private var player: MediaPlayer? = null
    private var activeUrl: String? = null
    private var released = false

    init {
        tts = TextToSpeech(appContext) { status -> onTtsInit(status) }
    }

    private fun onTtsInit(status: Int) {
        if (released) return
        if (status != TextToSpeech.SUCCESS) {
            failTts(TTS_INIT_FAILED)
            return
        }
        val engine = tts
        if (engine == null) {
            failTts(TTS_INIT_FAILED)
            return
        }
        val language = runCatching { engine.setLanguage(Locale.SIMPLIFIED_CHINESE) }
            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (language == TextToSpeech.LANG_MISSING_DATA || language == TextToSpeech.LANG_NOT_SUPPORTED) {
            failTts(TTS_LANGUAGE_UNAVAILABLE)
            return
        }
        engine.setOnUtteranceProgressListener(progressListener)
        ttsReady = true
        pendingTts?.let { startTts(it) }
    }

    private fun failTts(reason: String) {
        ttsFailure = reason
        val pending = pendingTts
        if (pending != null) {
            pendingTts = null
            _state.value = AudioState.Failed(pending.url, reason)
        } else if (player == null) {
            // 没有别的播放任务时也把初始化失败暴露给界面；之后 play() 仍可尝试网络音频。
            _state.value = AudioState.Failed(activeUrl ?: TTS_URL_PREFIX, reason)
        }
    }

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(id: String?) = Unit

        override fun onDone(id: String?) {
            if (id != null && id == utteranceId) {
                utteranceId = null
                activeUrl = null
                _state.value = AudioState.Idle
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(id: String?) {
            if (id != null && id == utteranceId) {
                utteranceId = null
                val url = activeUrl
                activeUrl = null
                if (url != null) _state.value = AudioState.Failed(url, TTS_PLAYBACK_FAILED)
            }
        }
    }

    override fun play(ref: MediaRef, speed: Float) {
        if (released) return
        val rate = playbackSpeed(speed)
        stopCurrent()
        when (val source = classifyAudioUrl(ref.url)) {
            is AudioSource.Tts -> requestTts(PendingTts(ref.url, source.text, rate))
            is AudioSource.Network -> startNetwork(ref.url, cachedAudioFile(source.url)?.absolutePath ?: source.url, rate)
            AudioSource.MissingFile -> _state.value = AudioState.Failed(ref.url, FILE_NOT_FOUND)
        }
    }

    private fun requestTts(request: PendingTts) {
        val failure = ttsFailure
        if (failure != null) {
            _state.value = AudioState.Failed(request.url, failure)
            return
        }
        if (!ttsReady) {
            pendingTts = request
            _state.value = AudioState.Loading(request.url)
            return
        }
        startTts(request)
    }

    private fun startTts(request: PendingTts) {
        val engine = tts
        if (engine == null || !ttsReady) {
            pendingTts = request
            _state.value = AudioState.Loading(request.url)
            return
        }
        pendingTts = null
        activeUrl = request.url
        val id = "echinese-${++utteranceSeq}"
        utteranceId = id
        _state.value = AudioState.Playing(request.url)
        val result = runCatching {
            engine.setSpeechRate(request.rate)
            engine.speak(request.text, TextToSpeech.QUEUE_FLUSH, null, id)
        }.getOrDefault(TextToSpeech.ERROR)
        if (result == TextToSpeech.ERROR) {
            utteranceId = null
            activeUrl = null
            _state.value = AudioState.Failed(request.url, TTS_PLAYBACK_FAILED)
        }
    }

    /** 预取到 `cacheDir/media` 的网络音频（没有时返回 null，继续走网络）。 */
    private fun cachedAudioFile(url: String): File? {
        val directory = File(appContext.cacheDir, MediaCacheFiles.DIRECTORY)
        return MediaCacheFiles.cachedFile(directory, url, MediaAsset.Kind.AUDIO)
            .takeIf { MediaCacheFiles.isCached(it) }
    }

    private fun startNetwork(displayUrl: String, url: String, speed: Float) {
        activeUrl = displayUrl
        _state.value = AudioState.Loading(displayUrl)
        val mediaPlayer = MediaPlayer()
        player = mediaPlayer
        mediaPlayer.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        mediaPlayer.setOnPreparedListener { prepared ->
            // 已被新的播放请求替换或播放器已释放：旧回调直接忽略（旧的 MediaPlayer 已由 releasePlayer 释放）。
            if (released || player !== prepared) return@setOnPreparedListener
            // 播放倍速：setPlaybackParams 在 API 23+ 可用（minSdk 24）。设速失败时按正常语速播放。
            runCatching { prepared.playbackParams = prepared.playbackParams.setSpeed(speed) }
            prepared.start()
            _state.value = AudioState.Playing(displayUrl, 0, prepared.duration.toLong())
        }
        mediaPlayer.setOnCompletionListener { completed ->
            if (player === completed) {
                releasePlayer()
                activeUrl = null
                _state.value = AudioState.Idle
            }
        }
        mediaPlayer.setOnErrorListener { _, _, _ ->
            if (player === mediaPlayer) {
                releasePlayer()
                activeUrl = null
                _state.value = AudioState.Failed(displayUrl, NETWORK_PLAYBACK_FAILED)
            }
            true
        }
        try {
            mediaPlayer.setDataSource(url)
            mediaPlayer.prepareAsync()
        } catch (_: Exception) {
            releasePlayer()
            activeUrl = null
            _state.value = AudioState.Failed(displayUrl, NETWORK_PLAYBACK_FAILED)
        }
    }

    override fun pause() {
        if (released) return
        stopCurrent()
        activeUrl = null
        _state.value = AudioState.Idle
    }

    override fun stop() {
        if (released) return
        stopCurrent()
        activeUrl = null
        _state.value = AudioState.Idle
    }

    /** 释放 TTS 引擎和 MediaPlayer；Activity 销毁时调用，之后不再播放。 */
    fun release() {
        if (released) return
        released = true
        pendingTts = null
        utteranceId = null
        releasePlayer()
        activeUrl = null
        val engine = tts
        tts = null
        ttsReady = false
        runCatching { engine?.stop() }
        runCatching { engine?.shutdown() }
        _state.value = AudioState.Idle
    }

    private fun stopCurrent() {
        pendingTts = null
        utteranceId = null
        runCatching { tts?.stop() }
        releasePlayer()
    }

    private fun releasePlayer() {
        val current = player ?: return
        player = null
        current.setOnPreparedListener(null)
        current.setOnCompletionListener(null)
        current.setOnErrorListener(null)
        runCatching { current.stop() }
        current.release()
    }

    private data class PendingTts(val url: String, val text: String, val rate: Float)

    private companion object {
        const val TTS_INIT_FAILED = "tts_init_failed"
        const val TTS_LANGUAGE_UNAVAILABLE = "tts_language_unavailable"
        const val TTS_PLAYBACK_FAILED = "tts_playback_failed"
        const val NETWORK_PLAYBACK_FAILED = "network_playback_failed"
        const val FILE_NOT_FOUND = "file_not_found"
    }
}
