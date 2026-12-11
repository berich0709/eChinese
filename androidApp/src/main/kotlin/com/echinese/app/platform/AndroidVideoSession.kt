package com.echinese.app.platform

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.echinese.core.designsystem.slot.VideoSession
import com.echinese.core.designsystem.slot.VideoSource
import com.echinese.core.designsystem.slot.VideoState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Android 播放器内核（MD-2 ①）：一个 [ExoPlayer] = 一个 [VideoSession]。
 *
 * - 数据源用 MD-1 的 [MediaInfra]（共享 OkHttp + SimpleCache），mp4 边播边存，HLS 由
 *   DefaultMediaSourceFactory 按扩展名 / MIME 选 HlsMediaSource；
 * - 音频焦点：USAGE_MEDIA + AUDIO_CONTENT_TYPE_MOVIE + handleAudioFocus=true；
 * - 倍速 [PlaybackParameters]；clipStart / clipEnd 用 [MediaItem.ClippingConfiguration]；
 * - 状态每 200ms 更新 position / buffered（seek 与播放时进度条要连续）；
 * - 首帧回调把 firstFrameRendered 置 true，共享层据此撤掉封面；
 * - 同一时间只有一个 session 出声：开始播放时通过 [onStartedPlaying] 让引擎暂停其它 session。
 */
internal class AndroidVideoSession(
    context: Context,
    media: MediaInfra,
    private val onStartedPlaying: (AndroidVideoSession) -> Unit,
    private val onReleased: (AndroidVideoSession) -> Unit,
) : VideoSession {

    /** 平台画面用：PlayerSurface(player …)。 */
    val player: ExoPlayer = ExoPlayer.Builder(context.applicationContext)
        .setMediaSourceFactory(DefaultMediaSourceFactory(media.dataSourceFactory))
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            /* handleAudioFocus = */ true,
        )
        .build()

    private val _state = MutableStateFlow(VideoState())
    override val state: StateFlow<VideoState> = _state.asStateFlow()

    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            if (released) return
            publishPosition()
            handler.postDelayed(this, TICK_MS)
        }
    }
    private var released = false
    private var currentSource: VideoSource? = null

    override fun load(source: VideoSource, startMs: Long, autoPlay: Boolean) {
        if (released) return
        currentSource = source
        _state.value = VideoState(phase = VideoState.Phase.Loading, speed = _state.value.speed)
        player.setMediaItem(mediaItem(source), startMs.coerceAtLeast(0L))
        player.playWhenReady = autoPlay
        player.prepare()
        if (autoPlay) onStartedPlaying(this)
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    override fun play() {
        if (released) return
        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
        onStartedPlaying(this)
        player.play()
    }

    override fun pause() {
        if (released) return
        player.pause()
        _state.update {
            if (it.phase == VideoState.Phase.Playing || it.phase == VideoState.Phase.Buffering) {
                it.copy(phase = VideoState.Phase.Paused)
            } else {
                it
            }
        }
    }

    /** 引擎在「别的 session 开始播」或 Activity 切后台时调用；没在播就什么都不做。 */
    fun pauseIfNeeded() {
        if (released) return
        if (player.isPlaying || player.playWhenReady) pause()
    }

    override fun seekTo(positionMs: Long) {
        if (released) return
        player.seekTo(positionMs.coerceAtLeast(0L))
        publishPosition()
    }

    override fun setSpeed(speed: Float) {
        if (released) return
        val clamped = speed.coerceIn(MIN_SPEED, MAX_SPEED)
        player.setPlaybackParameters(PlaybackParameters(clamped))
        _state.update { it.copy(speed = clamped) }
    }

    override fun release() {
        if (released) return
        released = true
        handler.removeCallbacks(ticker)
        runCatching {
            player.removeListener(listener)
            player.release()
        }
        _state.value = VideoState()
        onReleased(this)
    }

    private fun mediaItem(source: VideoSource): MediaItem {
        val builder = MediaItem.Builder().setUri(source.url)
        // 显式声明 HLS：后端媒体代理地址没有扩展名时 DefaultMediaSourceFactory 也能选对。
        if (MediaCacheRules.isHls(source.url)) builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        if (source.clipStartMs > 0L || source.clipEndMs != null) {
            val clip = MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(source.clipStartMs.coerceAtLeast(0L))
            source.clipEndMs?.let { clip.setEndPositionMs(it) }
            builder.setClippingConfiguration(clip.build())
        }
        return builder.build()
    }

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> _state.update { it.copy(phase = VideoState.Phase.Buffering) }
                Player.STATE_READY -> {
                    val duration = durationMs()
                    _state.update {
                        it.copy(
                            phase = if (player.isPlaying) VideoState.Phase.Playing else VideoState.Phase.Paused,
                            durationMs = if (duration > 0L) duration else it.durationMs,
                        )
                    }
                    publishPosition()
                }
                Player.STATE_ENDED -> {
                    val duration = durationMs()
                    _state.update {
                        it.copy(
                            phase = VideoState.Phase.Ended,
                            positionMs = if (duration > 0L) duration else it.positionMs,
                            durationMs = if (duration > 0L) duration else it.durationMs,
                        )
                    }
                }
                Player.STATE_IDLE -> Unit
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (player.playbackState != Player.STATE_READY) return
            _state.update { it.copy(phase = if (isPlaying) VideoState.Phase.Playing else VideoState.Phase.Paused) }
        }

        override fun onRenderedFirstFrame() {
            _state.update { it.copy(firstFrameRendered = true) }
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            _state.update { it.copy(speed = playbackParameters.speed) }
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update {
                it.copy(
                    phase = VideoState.Phase.Failed,
                    error = error.errorCodeName.ifBlank { error.message ?: PLAYBACK_FAILED },
                )
            }
        }
    }

    init {
        player.addListener(listener)
    }

    /** 每 200ms 推一次播放位置；拖进度条时也立即调用。 */
    private fun publishPosition() {
        if (released) return
        val position = player.currentPosition.coerceAtLeast(0L)
        val buffered = player.bufferedPosition.coerceAtLeast(position)
        val duration = durationMs()
        _state.update {
            it.copy(
                positionMs = position,
                bufferedMs = buffered,
                durationMs = if (duration > 0L) duration else it.durationMs,
            )
        }
    }

    private fun durationMs(): Long {
        val duration = player.duration
        if (duration != C.TIME_UNSET && duration > 0L) return duration
        val source = currentSource ?: return 0L
        return source.clipEndMs?.let { (it - source.clipStartMs).coerceAtLeast(0L) } ?: 0L
    }

    private companion object {
        const val TICK_MS = 200L
        const val MIN_SPEED = 0.25f
        const val MAX_SPEED = 3f
        const val PLAYBACK_FAILED = "playback_failed"
    }
}
