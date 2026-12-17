package com.echinese.core.designsystem.components.video

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.slot.LocalVideoEngine
import com.echinese.core.designsystem.slot.LocalVideoPositions
import com.echinese.core.designsystem.slot.VideoEvent
import com.echinese.core.designsystem.slot.VideoOptions
import com.echinese.core.designsystem.slot.VideoSession
import com.echinese.core.designsystem.slot.VideoSource
import com.echinese.core.designsystem.slot.VideoState
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect

/**
 * 视频播放器（docs/sop/26）：控制条、封面、加载圈、字幕、全屏、续播全部在共享层；
 * 平台只通过 [LocalVideoEngine] 提供播放器内核与画面，iOS 以后实现同一个接口即可复用本组件。
 *
 * - 没有引擎（截图 / 桌面预览）时只画 16:9 封面占位；
 * - 首帧之前一直盖着封面，不出现黑屏；
 * - 缓冲超过 [VIDEO_SPINNER_DELAY_MS] 才显示加载圈；
 * - 自动隐藏控制条，点画面显示，双击左右半屏前后 10 秒；
 * - 续播按 [VideoSource.id] 读写 [LocalVideoPositions]，看到 ≥ 95% 下次从头；
 * - 失败显示「视频加载失败」+ 重试。
 */
@Composable
fun VideoPlayer(
    source: VideoSource,
    modifier: Modifier = Modifier,
    options: VideoOptions = VideoOptions(),
    onEvent: (VideoEvent) -> Unit = {},
    /** 画在画面之上、控制条之下的叠加层（小窗和全屏都画），参数是当前播放状态和是否全屏。 */
    overlay: (@Composable BoxScope.(VideoOverlayInfo) -> Unit)? = null,
    /** 让调用方暂停 / 继续 / 跳转（例如点字幕里的词先暂停），见 [VideoController]。 */
    controller: VideoController? = null,
) {
    val engine = LocalVideoEngine.current
    if (engine == null) {
        VideoPlaceholder(modifier)
        return
    }
    val positions = LocalVideoPositions.current
    val fullscreenController = LocalVideoFullscreenController.current
    val fullscreenHost = LocalVideoFullscreenHost.current
    val session = remember(engine, source.id, source.url) { engine.create() }
    DisposableEffect(session, controller) {
        controller?.session = session
        onDispose { if (controller?.session === session) controller.session = null }
    }
    val state by session.state.collectAsState()
    val currentEvent by rememberUpdatedState(onEvent)
    val currentState by rememberUpdatedState(state)
    var fullscreen by remember { mutableStateOf(false) }
    val currentFullscreen by rememberUpdatedState(fullscreen)
    var speed by remember { mutableFloatStateOf(1f) }
    var selectedCaption by remember(source.id) { mutableStateOf<String?>(null) }
    var spinnerVisible by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var loadAttempt by remember { mutableIntStateOf(0) }
    val uiLang = LocalStrings.current.lang
    val captionLangs = remember(source.captions, uiLang) { videoCaptionLangs(source.captions, uiLang) }

    fun interact() {
        interactionTick++
        controlsVisible = true
    }

    DisposableEffect(session) {
        onDispose {
            val last = currentState
            if (last.durationMs > 0L) {
                positions?.put(source.id, savedVideoPosition(last.positionMs, last.durationMs))
            }
            if (currentFullscreen) fullscreenController?.onFullscreenChanged(false)
            fullscreenHost?.hide()
            session.release()
        }
    }

    // 加载：续播位置按 source.id 取；重试时从中断的位置继续并自动播放。
    // 开头几秒的预取由调用方（讲解卡的视频块）在步骤出现时调用 engine.preload。
    LaunchedEffect(session, source, loadAttempt) {
        val saved = positions?.let { p ->
            if (p is SuspendVideoPositions) p.getSuspending(source.id) else p.get(source.id)
        }?.coerceAtLeast(0L) ?: 0L
        session.load(source, saved, options.autoPlay || loadAttempt > 0)
    }

    // 播放器状态 → 对外事件 + 续播位置。Progress 每 5 秒最多一次；Completed 只发一次。
    // P1-13：续播位置播放中每 15 秒写一次，暂停 / 结束时各写一次（离开组合时由 DisposableEffect 再写一次）。
    LaunchedEffect(session, source.id) {
        var started = false
        var completed = false
        var lastBucket = Long.MIN_VALUE
        var lastError: String? = null
        var lastSaved = -1L
        session.state.collect { current ->
            if (!started && (current.firstFrameRendered || current.phase == VideoState.Phase.Playing)) {
                started = true
                currentEvent(VideoEvent.Started)
            }
            if (current.phase == VideoState.Phase.Failed) {
                val reason = current.error.orEmpty()
                if (reason != lastError) {
                    lastError = reason
                    currentEvent(VideoEvent.Failed(reason))
                }
            } else {
                lastError = null
            }
            if (!completed && (current.phase == VideoState.Phase.Ended || videoCompleted(current.positionMs, current.durationMs))) {
                completed = true
                currentEvent(VideoEvent.Completed)
            }
            if (current.phase == VideoState.Phase.Playing) {
                val bucket = current.positionMs / VIDEO_PROGRESS_STEP_MS
                if (bucket != lastBucket) {
                    lastBucket = bucket
                    currentEvent(VideoEvent.Progress(current.positionMs, current.durationMs))
                }
            }
            // 播放开始先把锚点放在当前位置，之后每 15 秒才落一次库。
            if (current.phase == VideoState.Phase.Playing && lastSaved < 0L) lastSaved = current.positionMs
            if (current.durationMs > 0L && current.positionMs != lastSaved) {
                val due = current.phase == VideoState.Phase.Paused ||
                    current.phase == VideoState.Phase.Ended ||
                    (current.phase == VideoState.Phase.Playing &&
                        abs(current.positionMs - lastSaved) >= VIDEO_POSITION_SAVE_INTERVAL_MS)
                if (due) {
                    lastSaved = current.positionMs
                    positions?.put(source.id, savedVideoPosition(current.positionMs, current.durationMs))
                }
            }
        }
    }

    // 缓冲超过 300ms 才出现加载圈：短暂卡顿不闪。
    LaunchedEffect(state.phase) {
        val buffering = state.phase == VideoState.Phase.Loading || state.phase == VideoState.Phase.Buffering
        if (buffering) {
            delay(VIDEO_SPINNER_DELAY_MS)
            spinnerVisible = true
        } else {
            spinnerVisible = false
        }
    }

    // 控制条：播放中 3 秒无操作自动隐藏；暂停时保留（方便继续播）。
    // 没出首帧（还没点过播放）时不显示控制条：画面上只有封面和播放按钮。
    val controlsAvailable = state.firstFrameRendered ||
        state.phase == VideoState.Phase.Playing ||
        state.phase == VideoState.Phase.Ended
    val effectiveControlsVisible = controlsVisible && controlsAvailable
    LaunchedEffect(effectiveControlsVisible, interactionTick, state.phase) {
        if (effectiveControlsVisible && state.phase == VideoState.Phase.Playing) {
            delay(VIDEO_CONTROLS_HIDE_MS)
            controlsVisible = false
        }
    }

    LaunchedEffect(captionLangs) {
        if (selectedCaption != null && selectedCaption !in captionLangs) selectedCaption = null
    }

    fun playPause() {
        when (currentState.phase) {
            VideoState.Phase.Playing -> session.pause()
            VideoState.Phase.Ended -> {
                session.seekTo(0L)
                session.play()
            }
            else -> session.play()
        }
    }

    fun seekTo(targetMs: Long) {
        val duration = currentState.durationMs
        if (duration <= 0L) return
        session.seekTo(targetMs.coerceIn(0L, duration))
    }

    fun seekBy(deltaMs: Long) {
        if (currentState.durationMs <= 0L) return
        seekTo(currentState.positionMs + deltaMs)
    }

    fun enterFullscreen() {
        if (!options.fullscreen || fullscreen) return
        fullscreen = true
        fullscreenController?.onFullscreenChanged(true)
        currentEvent(VideoEvent.Fullscreen(true))
    }

    fun exitFullscreen() {
        if (!fullscreen) return
        fullscreen = false
        // 同一帧撤掉根部全屏层，避免退出瞬间内联 Surface 与全屏 Surface 同时挂在 player 上。
        fullscreenHost?.hide()
        fullscreenController?.onFullscreenChanged(false)
        currentEvent(VideoEvent.Fullscreen(false))
        interact()
    }

    // 全屏层内容在根部宿主里画；lambda 以当前状态为 key，状态变了才更新，避免根部反复重组。
    @Composable
    fun FullscreenContent() {
        VideoFullscreenContent(
            engine = engine,
            session = session,
            state = state,
            source = source,
            speed = speed,
            captionLangs = captionLangs,
            selectedCaption = selectedCaption,
            spinnerVisible = spinnerVisible,
            controlsVisible = effectiveControlsVisible,
            showSpeed = options.speedControl,
            onInteraction = { interact() },
            onPlayPause = {
                interact()
                playPause()
            },
            onSeek = { target -> interact(); seekTo(target) },
            onSeekBy = { delta -> interact(); seekBy(delta) },
            onSpeed = { value ->
                interact()
                speed = value
                session.setSpeed(value)
            },
            onCaption = { lang -> interact(); selectedCaption = lang },
            onRetry = {
                interact()
                loadAttempt++
            },
            onExit = { exitFullscreen() },
            overlay = overlay,
        )
    }

    // 宿主用同一个内容实例，避免「根部重组 → 新 lambda → 再重组」的循环；
    // 播放状态每 200ms 变一次，key 里带上 state，全屏层的进度 / 字幕才会跟着走。
    val fullscreenContent: @Composable () -> Unit = remember(
        session,
        state,
        speed,
        captionLangs,
        selectedCaption,
        spinnerVisible,
        effectiveControlsVisible,
        overlay,
    ) {
        { FullscreenContent() }
    }
    LaunchedEffect(fullscreen, fullscreenHost) {
        if (!fullscreen) fullscreenHost?.hide()
    }

    Box(modifier) {
        VideoStage(
            modifier = Modifier.fillMaxWidth().aspectRatio(VIDEO_ASPECT_RATIO),
            state = state,
            source = source,
            surface = {
                // 全屏时只保留全屏层的 Surface：同一个 session 换画面，不重新加载。
                if (!fullscreen) engine.Surface(session, Modifier.fillMaxSize())
            },
            spinnerVisible = spinnerVisible,
            controlsVisible = effectiveControlsVisible,
            speed = speed,
            captionLangs = captionLangs,
            selectedCaption = selectedCaption,
            fullscreen = false,
            showSpeed = options.speedControl,
            showFullscreen = options.fullscreen,
            onInteraction = ::interact,
            onPlayPause = {
                interact()
                playPause()
            },
            onSeek = { target -> interact(); seekTo(target) },
            onSeekBy = { delta -> interact(); seekBy(delta) },
            onSpeed = { value ->
                interact()
                speed = value
                session.setSpeed(value)
            },
            onCaption = { lang -> interact(); selectedCaption = lang },
            onToggleFullscreen = { interact(); enterFullscreen() },
            onRetry = {
                interact()
                loadAttempt++
            },
            // 全屏时叠加层只画在全屏层里，小窗不重复画（否则可点元素有两份）。
            overlay = if (fullscreen) null else overlay,
        )
    }
    if (fullscreen) {
        val host = fullscreenHost
        if (host != null) {
            host.Show(fullscreenContent)
        } else {
            // 没有 shell 宿主（桌面预览 / 单组件预览）时用 Dialog 兜底。
            VideoFullscreenDialog(onExit = { exitFullscreen() }, content = fullscreenContent)
        }
    }
}

/**
 * 没有引擎时（截图、桌面预览、iOS 未接前）只画 16:9 封面占位，着色全部来自 Tokens。
 * 封面不使用 posterUrl：designsystem 不带图片加载依赖，按任务卡「posterUrl 或纯色」用纯色兜底。
 */
@Composable
private fun VideoPlaceholder(modifier: Modifier) {
    val t = LocalTokens.current
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(VIDEO_ASPECT_RATIO)
            .clip(RoundedCornerShape(t.radii.lg))
            .background(t.colors.ink)
            .testTag(VideoPlayerTags.Placeholder),
    ) {
        VideoCover()
    }
}

/**
 * 调用方控制播放器：[VideoPlayer] 组合期间绑定到它的 session，离开组合自动解绑（解绑后调用无效）。
 * 只开放暂停 / 继续 / 跳转；倍速、全屏仍由播放器自己的控制条负责，状态不会分成两份。
 */
class VideoController {
    internal var session: VideoSession? = null

    fun play() { session?.play() }
    fun pause() { session?.pause() }
    fun seekTo(positionMs: Long) { session?.seekTo(positionMs.coerceAtLeast(0L)) }
}

@Composable
fun rememberVideoController(): VideoController = remember { VideoController() }
