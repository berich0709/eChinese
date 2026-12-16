package com.echinese.core.designsystem.components.video

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.button.SmallButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.VideoSource
import com.echinese.core.designsystem.slot.VideoState
import com.echinese.core.designsystem.tokens.LocalTokens

/** 交互测试 / 截图用的语义标记。 */
/**
 * 叠加层拿到的信息：播放状态、是否全屏、控制条是否显示。
 * 叠加层画在控制条之下，贴底的内容（如字幕）用 [bottomInset] 让出控制条的位置。
 */
data class VideoOverlayInfo(
    val state: VideoState,
    val fullscreen: Boolean,
    val controlsVisible: Boolean,
) {
    val bottomInset: Dp
        get() = when {
            !controlsVisible -> 0.dp
            fullscreen -> 96.dp
            else -> VideoInlineCaptionBottom
        }
}

internal object VideoPlayerTags {
    const val Stage = "video.stage"
    const val Placeholder = "video.placeholder"
    const val PlayPause = "video.play_pause"
    const val PlayPauseCenter = "video.play_pause_center"
    const val Progress = "video.progress"
    const val Captions = "video.captions"
    const val Speed = "video.speed"
    const val Fullscreen = "video.fullscreen"
    const val Retry = "video.retry"
    const val Overlay = "video.overlay"
}

/**
 * 视频画面 + 覆盖层（封面、加载圈、失败重试、控制条）。共享层画，平台只提供 [surface]。
 * 画面在首帧之前一直盖着封面，避免黑屏；控制条 3 秒无操作自动隐藏（由 [VideoPlayer] 计时）。
 */
@Composable
internal fun VideoStage(
    modifier: Modifier,
    rounded: Boolean = true,
    state: VideoState,
    source: VideoSource,
    surface: @Composable () -> Unit,
    spinnerVisible: Boolean,
    controlsVisible: Boolean,
    speed: Float,
    captionLangs: List<String>,
    selectedCaption: String?,
    fullscreen: Boolean,
    showSpeed: Boolean,
    showFullscreen: Boolean,
    onInteraction: () -> Unit,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSpeed: (Float) -> Unit,
    onCaption: (String?) -> Unit,
    onToggleFullscreen: () -> Unit,
    onRetry: () -> Unit,
    overlay: (@Composable BoxScope.(VideoOverlayInfo) -> Unit)? = null,
) {
    val t = LocalTokens.current
    val failed = state.phase == VideoState.Phase.Failed
    Box(
        modifier
            .then(if (rounded) Modifier.clip(RoundedCornerShape(t.radii.lg)) else Modifier)
            .background(t.colors.ink),
    ) {
        surface()
        if (!state.firstFrameRendered || failed) VideoCover(showPlay = !spinnerVisible)
        if (spinnerVisible && !failed) VideoLoadingRing(Modifier.align(Alignment.Center))
        // 点画面：没出首帧时点一下开始播；播放中显示控制条。双击左 / 右半屏前后 10 秒。
        Box(
            Modifier
                .matchParentSize()
                .testTag(VideoPlayerTags.Stage)
                .pointerInput(state.durationMs, state.firstFrameRendered, failed) {
                    detectTapGestures(
                        onTap = {
                            if (!state.firstFrameRendered && !failed) onPlayPause() else onInteraction()
                        },
                        onDoubleTap = { offset ->
                            val back = offset.x < size.width / 2f
                            onSeekBy(if (back) -VIDEO_SEEK_STEP_MS else VIDEO_SEEK_STEP_MS)
                            onInteraction()
                        },
                    )
                },
        )
        // 调用方的叠加层（如可点字幕）：在点击层之上、控制条之下。叠加层里可点的元素自己消费点击，
        // 空白处的点击落到下面的点击层，照常显示 / 隐藏控制条。
        if (overlay != null && !failed) {
            Box(Modifier.matchParentSize().testTag(VideoPlayerTags.Overlay)) {
                overlay(VideoOverlayInfo(state, fullscreen, controlsVisible && !failed))
            }
        }
        if (failed) VideoError(onRetry)
        VideoOverlay(
            state = state,
            speed = speed,
            captionLangs = captionLangs,
            selectedCaption = selectedCaption,
            captionText = videoCaptionText(
                source.captions.firstOrNull { it.lang == selectedCaption },
                state.positionMs,
            ),
            fullscreen = fullscreen,
            controlsVisible = controlsVisible && !failed,
            showSpeed = showSpeed,
            showFullscreen = showFullscreen,
            onInteraction = onInteraction,
            onPlayPause = onPlayPause,
            onSeek = onSeek,
            onSpeed = onSpeed,
            onCaption = onCaption,
            onToggleFullscreen = onToggleFullscreen,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** 播放前 / 首帧前的封面：纯 token 色 + 装饰几何 + 播放标记，不允许出现黑屏。 */
@Composable
internal fun VideoCover(showPlay: Boolean = true, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val c = t.colors
    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(c.brandDark, c.ink))),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val circle = size.minDimension * 0.62f
            drawCircle(c.onBrand.copy(alpha = 0.06f), radius = circle / 2f, center = Offset(size.width * 0.18f, size.height * 0.22f))
            drawCircle(c.onBrand.copy(alpha = 0.05f), radius = circle / 2f, center = Offset(size.width * 0.86f, size.height * 0.82f))
        }
        if (showPlay) {
            Box(
                Modifier
                    .size(62.dp)
                    .clip(CircleShape)
                    .background(c.onBrand.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(EIcons.Play, tint = c.onBrand, size = 30.dp)
            }
        }
    }
}

/** 加载圈：缓冲超过 300ms 才出现；静态圆弧（低端机不做持续动画，与 SkeletonBlock 一致）。 */
@Composable
internal fun VideoLoadingRing(modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val description = str("ds.video.loading")
    Box(
        modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(t.colors.scrim.copy(alpha = 0.55f))
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(40.dp)) {
            val stroke = 3.dp.toPx()
            drawArc(
                color = t.colors.onBrand.copy(alpha = 0.25f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = t.colors.onBrand,
                startAngle = -90f,
                sweepAngle = 280f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
    }
}

/** 失败态：封面不消失，压一层深色遮罩 + 文案 + 重试。 */
@Composable
private fun VideoError(onRetry: () -> Unit) {
    val t = LocalTokens.current
    Column(
        Modifier
            .fillMaxSize()
            .background(t.colors.scrim.copy(alpha = 0.88f))
            .padding(t.spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        EIcon(EIcons.Sync, tint = t.colors.onBrand, size = 28.dp)
        Spacer(Modifier.height(t.spacing.sm))
        EText(str("ds.video.failed"), style = TextStyles.Title, color = t.colors.onBrand)
        Spacer(Modifier.height(t.spacing.md))
        SmallButton(
            str("ds.video.retry"),
            onClick = onRetry,
            modifier = Modifier.testTag(VideoPlayerTags.Retry),
            primary = true,
        )
    }
}
