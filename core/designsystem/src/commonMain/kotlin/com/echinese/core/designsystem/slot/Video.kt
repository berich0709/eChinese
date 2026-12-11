package com.echinese.core.designsystem.slot

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.StateFlow

/*
 * 视频（docs/sop/26-音视频方案.md）。分两层，方便以后做 iOS：
 *
 * - 平台只实现 [VideoEngine]：播放器内核（播放 / 暂停 / 跳转 / 倍速 / 状态）+ 画面 [VideoEngine.Surface]。
 *   Android = Media3 ExoPlayer + 共享缓存；iOS = AVPlayer。经 [LocalVideoEngine] 注入。
 * - 控制条、封面、加载圈、字幕、全屏、续播都在共享层：designsystem 的 components/video/VideoPlayer.kt
 *   （`@Composable fun VideoPlayer(source, modifier, options, onEvent)`），两个平台共用一套界面。
 *   续播位置经 [LocalVideoPositions] 读写（shell 用本机 kv 实现）。
 *
 * 没有引擎（截图测试 / 桌面预览）时，VideoPlayer 只画封面占位。
 */

/** 一段视频。[id] 用于记住播放位置（同一个 id 下次从上次的位置继续）。 */
data class VideoSource(
    val id: String,
    /** mp4 或 HLS（.m3u8）地址；本地文件也可以。 */
    val url: String,
    /** 封面图地址；没有时等首帧。 */
    val posterUrl: String? = null,
    /** 只播一段：起止时间（毫秒）。 */
    val clipStartMs: Long = 0,
    val clipEndMs: Long? = null,
    val captions: List<VideoCaption> = emptyList(),
)

/** 字幕。[lang] 用 LangCode（zh / id / en；拼音用 "zh-pinyin"）；[cues] 为空时按 [url]（WebVTT）加载。 */
data class VideoCaption(
    val lang: String,
    val url: String? = null,
    val cues: List<VideoCue> = emptyList(),
)

data class VideoCue(val startMs: Long, val endMs: Long, val text: String)

/** 播放器内核的状态（引擎每 ~200ms 更新一次位置）。 */
data class VideoState(
    val phase: Phase = Phase.Idle,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    /** 已缓冲到的位置，用于进度条上的缓冲段。 */
    val bufferedMs: Long = 0,
    /** 首帧已经画出：之前要盖着封面，避免黑屏。 */
    val firstFrameRendered: Boolean = false,
    val speed: Float = 1f,
    val error: String? = null,
) {
    enum class Phase { Idle, Loading, Ready, Playing, Paused, Buffering, Ended, Failed }
}

/** 一个播放器实例。由 [VideoEngine.create] 创建，用完必须 [release]。 */
interface VideoSession {
    val state: StateFlow<VideoState>
    fun load(source: VideoSource, startMs: Long = 0, autoPlay: Boolean = false)
    fun play()
    fun pause()
    fun seekTo(positionMs: Long)
    fun setSpeed(speed: Float)
    fun release()
}

/** 平台播放器内核。同一时间只让一个 session 出声：新的开始播放时，引擎暂停其它 session。 */
interface VideoEngine {
    fun create(): VideoSession

    /** 画面。全屏切换、转屏时同一个 session 可以换一个 Surface 继续播，不重新加载。 */
    @Composable
    fun Surface(session: VideoSession, modifier: Modifier)

    /** 提前把开头几秒下进缓存（下一步就是视频时调用），不阻塞。 */
    fun preload(source: VideoSource) {}
}

/** 续播位置（按 [VideoSource.id]）。 */
interface VideoPositions {
    fun get(id: String): Long?
    fun put(id: String, positionMs: Long)
}

/** 播放器向外报的事件：课时引擎据此判断这一步看完没有、上报学习时长。 */
sealed interface VideoEvent {
    data object Started : VideoEvent
    /** 每秒最多一次。 */
    data class Progress(val positionMs: Long, val durationMs: Long) : VideoEvent
    data object Completed : VideoEvent
    data class Failed(val reason: String) : VideoEvent
    data class Fullscreen(val on: Boolean) : VideoEvent
}

data class VideoOptions(
    /** 进入画面时自动播放（学习场景默认 false，点一下再播）。 */
    val autoPlay: Boolean = false,
    /** 显示倍速按钮（0.75 / 1 / 1.25 / 1.5）。 */
    val speedControl: Boolean = true,
    /** 允许全屏。 */
    val fullscreen: Boolean = true,
)

val LocalVideoEngine = staticCompositionLocalOf<VideoEngine?> { null }
val LocalVideoPositions = staticCompositionLocalOf<VideoPositions?> { null }
