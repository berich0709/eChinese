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
import androidx.media3.datasource.DefaultDataSource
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
 * - 安装包 / 本机文件（[MediaCacheRules.isLocal]，如视频 Demo 的 asset:///）走 DefaultDataSource，不进缓存；
 * - 音频焦点：USAGE_MEDIA + AUDIO_CONTENT_TYPE_MOVIE + handleAudioFocus=true；
 * - 倍速 [PlaybackParameters]；clipStart / clipEnd 用 [MediaItem.ClippingConfiguration]；
 * - 状态每 200ms 更新 position / buffered（只在真正播放时轮询；暂停 / 切后台 / 播完 / 释放即停，P2）；
 * - 首帧回调把 firstFrameRendered 置 true，共享层据此撤掉封面；
 * - 同一时间只有一个 session 出声：开始播放时通过 [onStartedPlaying] 让引擎暂停其它 session。
 */
internal class AndroidVideoSession(
    context: Context,
    media: MediaInfra,
    private val onStartedPlaying: (AndroidVideoSession) -> Unit,
    private val onReleased: (AndroidVideoSession) -> Unit,
) : VideoSession {

    /** 安装包 / 本机文件的数据源（asset:/// file://）；网络地址仍走 [MediaInfra] 的 OkHttp + 缓存。 */
    private val localSources = DefaultMediaSourceFactory(DefaultDataSource.Factory(context.applicationContext))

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
            if (!positionTickerShouldRun(player.isPlaying, released)) return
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
        val item = mediaItem(source)
        if (MediaCacheRules.isLocal(source.url)) {
            player.setMediaSource(localSources.createMediaSource(item), startMs.coerceAtLeast(0L))
        } else {
            player.setMediaItem(item, startMs.coerceAtLeast(0L))
        }
        player.playWhenReady = autoPlay
        player.prepare()
        if (autoPlay) onStartedPlaying(this)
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
        stopPositionTicker()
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
        stopPositionTicker()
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
                Player.STATE_BUFFERING -> {
                    stopPositionTicker()
                    _state.update { it.copy(phase = VideoState.Phase.Buffering) }
                }
                Player.STATE_READY -> {
                    val duration = durationMs()
                    _state.update {
                        it.copy(
                            phase = if (player.isPlaying) VideoState.Phase.Playing else VideoState.Phase.Paused,
                            durationMs = if (duration > 0L) duration else it.durationMs,
                        )
                    }
                    publishPosition()
                    syncPositionTicker()
                }
                Player.STATE_ENDED -> {
                    stopPositionTicker()
                    val duration = durationMs()
                    _state.update {
                        it.copy(
                            phase = VideoState.Phase.Ended,
                            positionMs = if (duration > 0L) duration else it.positionMs,
                            durationMs = if (duration > 0L) duration else it.durationMs,
                        )
                    }
                }
                Player.STATE_IDLE -> stopPositionTicker()
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            // P2：暂停 / 切后台（pauseAll）/ 缓冲 / 播放结束都会走到这里：不播放就不轮询。
            syncPositionTicker()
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
            stopPositionTicker()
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

    /** 200ms 位置轮询只在真正播放时跑（P2）；暂停、切后台、缓冲、结束、释放都停。 */
    private fun syncPositionTicker() {
        if (positionTickerShouldRun(player.isPlaying, released)) {
            handler.removeCallbacks(ticker)
            handler.post(ticker)
        } else {
            stopPositionTicker()
        }
    }

    private fun stopPositionTicker() {
        handler.removeCallbacks(ticker)
    }

    private companion object {
        const val TICK_MS = 200L
        const val MIN_SPEED = 0.25f
        const val MAX_SPEED = 3f
        const val PLAYBACK_FAILED = "playback_failed"
    }
}

/**
 * 播放位置轮询的开关（P2）：只有真正在播放且播放器未释放时才跑；
 * 暂停 / 切后台 / 播放结束 / 释放后都不再每 200ms 唤醒一次。
 */
internal fun positionTickerShouldRun(isPlaying: Boolean, released: Boolean): Boolean =
    isPlaying && !released
