package com.echinese.core.designsystem.components.video

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.VideoState
import com.echinese.core.designsystem.tokens.LocalTokens

/** 单行控制条的高度：按钮触控区保持 ≥ 44dp。 */
private val InlineControlHeight = 44.dp

/** 内嵌控制条的图标比全屏小一档（24dp → 20dp）。 */
private val InlineIconSize = 20.dp

/** 单行控制条的文字比全屏的 Micro 小一档，给进度条让出宽度。 */
private val InlineControlTextStyle = TextStyles.Micro.copy(fontSize = 10.sp, lineHeight = 12.sp, letterSpacing = 0.4.sp)

/** 字幕气泡在内嵌控制条上方的留白（44dp 控制条 + 上下内边距）。 */
internal val VideoInlineCaptionBottom = 56.dp

/**
 * 内嵌（竖屏、非全屏）控制条：底部渐变遮罩 + 单行按钮。
 * 渐变只占画面下方约 35%，不再用整块实色；全屏仍走 VideoControls.kt 里的两行布局。
 *
 * 顺序按主流播放器：播放 / 暂停、当前时间、进度（占剩余宽度）、总时长、字幕、倍速、全屏。
 * 拖动进度时当前时间显示目标时间（[VideoProgressBar.onScrub]），保持原来的拖动反馈。
 */
@Composable
internal fun VideoInlineControls(
    state: VideoState,
    speed: Float,
    uiLang: String,
    captionLangs: List<String>,
    selectedCaption: String?,
    menu: VideoMenu,
    showSpeed: Boolean,
    showFullscreen: Boolean,
    onInteraction: () -> Unit,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onSpeed: (Float) -> Unit,
    onCaption: (String?) -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleMenu: (VideoMenu) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val c = t.colors
    var scrubPosition by remember { mutableStateOf<Long?>(null) }
    Box(
        modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to c.ink.copy(alpha = 0f),
                    0.65f to c.ink.copy(alpha = 0f),
                    1f to c.ink.copy(alpha = 0.6f),
                ),
            ),
    ) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = t.spacing.xs, vertical = t.spacing.xs),
        ) {
            if (menu != VideoMenu.None) {
                VideoMenuRow(
                    menu = menu,
                    speed = speed,
                    uiLang = uiLang,
                    captionLangs = captionLangs,
                    selectedCaption = selectedCaption,
                    onInteraction = onInteraction,
                    onSpeed = onSpeed,
                    onCaption = onCaption,
                )
            }
            Row(
                Modifier.fillMaxWidth().height(InlineControlHeight),
                horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VideoInlineIconControl(
                    icon = if (state.phase == VideoState.Phase.Playing) EIcons.Pause else EIcons.Play,
                    contentDescription = when (state.phase) {
                        VideoState.Phase.Playing -> str("ds.video.pause")
                        VideoState.Phase.Ended -> str("ds.video.replay")
                        else -> str("ds.video.play")
                    },
                    onClick = { onInteraction(); onPlayPause() },
                    modifier = Modifier.testTag(VideoPlayerTags.PlayPause),
                )
                VideoInlineTime(scrubPosition ?: state.positionMs)
                VideoProgressBar(
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    bufferedMs = state.bufferedMs,
                    onSeek = { onInteraction(); onSeek(it) },
                    showTimeLabels = false,
                    onScrub = { scrubPosition = it },
                    modifier = Modifier.weight(1f).padding(horizontal = 2.dp),
                )
                VideoInlineTime(state.durationMs)
                if (captionLangs.isNotEmpty()) {
                    VideoInlineTextControl(
                        text = CAPTION_MARK,
                        description = str("ds.video.captions"),
                        tag = VideoPlayerTags.Captions,
                        active = selectedCaption != null,
                        onClick = {
                            onInteraction()
                            onToggleMenu(VideoMenu.Captions)
                        },
                    )
                }
                if (showSpeed) {
                    VideoInlineTextControl(
                        text = videoSpeedLabel(speed),
                        description = str("ds.video.speed"),
                        tag = VideoPlayerTags.Speed,
                        active = speed != 1f,
                        onClick = {
                            onInteraction()
                            onToggleMenu(VideoMenu.Speed)
                        },
                    )
                }
                if (showFullscreen) {
                    VideoInlineIconControl(
                        icon = EIcons.Fullscreen,
                        contentDescription = str("ds.video.fullscreen"),
                        onClick = { onInteraction(); onToggleFullscreen() },
                        modifier = Modifier.testTag(VideoPlayerTags.Fullscreen),
                    )
                }
            }
        }
    }
}

/** 画面正中的大播放 / 暂停按钮：与封面播放圆按钮同款（62dp 圆、18% onBrand 底、30dp 图标）。 */
@Composable
internal fun VideoCenterPlayButton(
    playing: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .testTag(VideoPlayerTags.PlayPauseCenter)
            .size(62.dp)
            .pressable(source)
            .clip(CircleShape)
            .background(t.colors.onBrand.copy(alpha = 0.18f))
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .semantics {
                this.contentDescription = contentDescription
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        EIcon(if (playing) EIcons.Pause else EIcons.Play, tint = t.colors.onBrand, size = 30.dp)
    }
}

@Composable
private fun VideoInlineTime(positionMs: Long) {
    EText(
        videoTimeLabel(positionMs),
        style = InlineControlTextStyle,
        color = LocalTokens.current.colors.onBrand,
        maxLines = 1,
    )
}

/** 44dp 触控区的文字按钮（CC / 倍速）：文字比全屏小一档，选中时品牌色。 */
@Composable
private fun VideoInlineTextControl(
    text: String,
    description: String,
    tag: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val t = LocalTokens.current
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier
            .semantics {
                contentDescription = description
                role = Role.Button
            }
            .testTag(tag)
            .height(InlineControlHeight)
            .widthIn(min = InlineControlHeight)
            .pressable(source)
            .clip(RoundedCornerShape(t.radii.sm))
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = t.spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        EText(
            text,
            style = InlineControlTextStyle,
            color = if (active) t.colors.brand else t.colors.onBrand,
            maxLines = 1,
        )
    }
}

/** 44dp 触控区的图标按钮，图标 20dp；按下反馈与全屏的 IconButton 一致。 */
@Composable
private fun VideoInlineIconControl(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(InlineControlHeight)
            .pressable(source)
            .clip(RoundedCornerShape(t.radii.sm))
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        EIcon(icon, tint = t.colors.onBrand, size = InlineIconSize, contentDescription = contentDescription)
    }
}
