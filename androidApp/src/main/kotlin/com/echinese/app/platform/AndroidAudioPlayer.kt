package com.echinese.app.platform

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.echinese.core.model.play.MediaRef
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.AudioState
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Android 音频播放器：演示音频用系统中文语音合成（[TextToSpeech]），网络音频用 Media3 [ExoPlayer]。
 *
 * - 网络音频走 [MediaInfra] 的 CacheDataSource：播放时边播边存，已缓存的（预取 / 上次播过）直接读缓存，断网也能播；
 * - 全局只有一个播放器实例，[play] 会先打断当前播放；
 * - 倍速用 [PlaybackParameters]；音频焦点由 ExoPlayer 处理（USAGE_MEDIA + handleAudioFocus=true）；
 * - TTS 初始化与语种检查异步完成，初始化期间收到的 TTS 请求会排队等待；
 * - 初始化失败、没有中文语音、找不到文件、网络播放失败都回到 [AudioState.Failed]，不崩溃；
 * - 进程内只有一个实例（P0-1，由 EchineseApp 创建）；[release] 只在进程结束 / 测试时调用。
 */
class AndroidAudioPlayer(context: Context, private val media: MediaInfra) : AudioPlayer {
    private val appContext = context.applicationContext
    private val _state = MutableStateFlow<AudioState>(AudioState.Idle)
    override val state: StateFlow<AudioState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ttsFailure: String? = null
    private var pendingTts: PendingTts? = null
    private var utteranceId: String? = null
    private var utteranceSeq = 0

    private var player: ExoPlayer? = null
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
        } else if (activeUrl == null) {
            // 没有别的播放任务时也把初始化失败暴露给界面；之后 play() 仍可尝试网络音频。
            _state.value = AudioState.Failed(TTS_URL_PREFIX, reason)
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
        activeUrl = null
        when (val source = classifyAudioUrl(ref.url)) {
            is AudioSource.Tts -> requestTts(PendingTts(ref.url, source.text, rate))
            is AudioSource.Network -> startNetwork(ref.url, source.url, rate)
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

    /** 懒创建并复用一个 ExoPlayer（课程音频连续播放，避免每次播放都建解码器）。 */
    private fun ensurePlayer(): ExoPlayer? {
        player?.let { return it }
        if (released) return null
        return runCatching {
            val attributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                .build()
            ExoPlayer.Builder(appContext)
                .setMediaSourceFactory(DefaultMediaSourceFactory(media.dataSourceFactory))
                .setAudioAttributes(attributes, /* handleAudioFocus = */ true)
                .build()
                .also { created ->
                    created.addListener(playerListener)
                    player = created
                }
        }.getOrNull()
    }

    private fun startNetwork(displayUrl: String, url: String, speed: Float) {
        val exo = ensurePlayer()
        if (exo == null) {
            _state.value = AudioState.Failed(displayUrl, NETWORK_PLAYBACK_FAILED)
            return
        }
        activeUrl = displayUrl
        _state.value = AudioState.Loading(displayUrl)
        try {
            exo.setPlaybackParameters(PlaybackParameters(speed))
            exo.setMediaItem(MediaItem.fromUri(url))
            exo.prepare()
            exo.play()
        } catch (_: Exception) {
            activeUrl = null
            _state.value = AudioState.Failed(displayUrl, NETWORK_PLAYBACK_FAILED)
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val current = player ?: return
            val url = activeUrl ?: return
            when (playbackState) {
                Player.STATE_BUFFERING -> _state.value = AudioState.Loading(url)
                Player.STATE_READY -> _state.value = AudioState.Playing(
                    url = url,
                    positionMs = current.currentPosition.coerceAtLeast(0L),
                    durationMs = current.duration.takeIf { it != C.TIME_UNSET }?.coerceAtLeast(0L) ?: 0L,
                )
                Player.STATE_ENDED -> {
                    activeUrl = null
                    _state.value = AudioState.Idle
                }
                Player.STATE_IDLE -> Unit
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val url = activeUrl ?: return
            activeUrl = null
            _state.value = AudioState.Failed(url, NETWORK_PLAYBACK_FAILED)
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

    /** 释放 TTS 引擎和 ExoPlayer；Activity 销毁时调用，之后不再播放。 */
    fun release() {
        if (released) return
        released = true
        pendingTts = null
        utteranceId = null
        activeUrl = null
        releasePlayer()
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
        player?.let { current ->
            runCatching {
                current.stop()
                current.clearMediaItems()
            }
        }
    }

    private fun releasePlayer() {
        val current = player ?: return
        player = null
        runCatching {
            current.removeListener(playerListener)
            current.release()
        }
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
