package com.echinese.core.designsystem.components.video

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.SmallButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.VideoState
import com.echinese.core.designsystem.tokens.LocalTokens

internal enum class VideoMenu { None, Captions, Speed }

/**
 * 控制条（共享层，iOS 复用）：播放 / 暂停、进度（缓冲段 + 可拖 + 拖动显示目标时间）、
 * 已播 / 总时长、倍速、字幕（中文 / 拼音 / 界面语言）、全屏。
 * 颜色只取 Tokens，文案只取 LocalStrings；不使用 Material。
 */
@Composable
internal fun VideoOverlay(
    state: VideoState,
    speed: Float,
    captionLangs: List<String>,
    selectedCaption: String?,
    captionText: String?,
    fullscreen: Boolean,
    controlsVisible: Boolean,
    showSpeed: Boolean,
    showFullscreen: Boolean,
    onInteraction: () -> Unit,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onSpeed: (Float) -> Unit,
    onCaption: (String?) -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val c = t.colors
    val uiLang = LocalStrings.current.lang
    var menu by remember { mutableStateOf(VideoMenu.None) }
    // 控制条自动隐藏时一起收起倍速 / 字幕菜单。
    LaunchedEffect(controlsVisible) {
        if (!controlsVisible) menu = VideoMenu.None
    }
    Box(modifier.fillMaxSize()) {
        if (captionText != null) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        start = t.spacing.xxl,
                        end = t.spacing.xxl,
                        bottom = if (controlsVisible) {
                            if (fullscreen) 96.dp else VideoInlineCaptionBottom
                        } else {
                            t.spacing.xl
                        },
                    )
                    .clip(RoundedCornerShape(t.radii.xs))
                    .background(c.scrim.copy(alpha = 0.82f))
                    .padding(horizontal = t.spacing.md, vertical = t.spacing.xs),
            ) {
                EText(captionText, style = TextStyles.Body, color = c.onBrand, align = TextAlign.Center)
            }
        }
        if (!controlsVisible) return@Box
        if (fullscreen) {
            // 全屏保持原来的两行：进度（含已播 / 总时长）+ 按钮行，实色 scrim 不变。
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(c.scrim.copy(alpha = 0.72f))
                    .padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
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
                VideoProgressBar(
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    bufferedMs = state.bufferedMs,
                    onSeek = { onInteraction(); onSeek(it) },
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        icon = if (state.phase == VideoState.Phase.Playing) EIcons.Pause else EIcons.Play,
                        contentDescription = when (state.phase) {
                            VideoState.Phase.Playing -> str("ds.video.pause")
                            VideoState.Phase.Ended -> str("ds.video.replay")
                            else -> str("ds.video.play")
                        },
                        onClick = { onInteraction(); onPlayPause() },
                        modifier = Modifier.testTag(VideoPlayerTags.PlayPause),
                        tint = c.onBrand,
                    )
                    Spacer(Modifier.weight(1f))
                    if (captionLangs.isNotEmpty()) {
                        VideoTextControl(
                            text = CAPTION_MARK,
                            description = str("ds.video.captions"),
                            tag = VideoPlayerTags.Captions,
                            active = selectedCaption != null,
                            onClick = {
                                onInteraction()
                                menu = if (menu == VideoMenu.Captions) VideoMenu.None else VideoMenu.Captions
                            },
                        )
                    }
                    if (showSpeed) {
                        VideoTextControl(
                            text = videoSpeedLabel(speed),
                            description = str("ds.video.speed"),
                            tag = VideoPlayerTags.Speed,
                            active = speed != 1f,
                            onClick = {
                                onInteraction()
                                menu = if (menu == VideoMenu.Speed) VideoMenu.None else VideoMenu.Speed
                            },
                        )
                    }
                    if (showFullscreen) {
                        IconButton(
                            icon = if (fullscreen) EIcons.FullscreenExit else EIcons.Fullscreen,
                            contentDescription = if (fullscreen) str("ds.video.exit_fullscreen") else str("ds.video.fullscreen"),
                            onClick = { onInteraction(); onToggleFullscreen() },
                            modifier = Modifier.testTag(VideoPlayerTags.Fullscreen),
                            tint = c.onBrand,
                        )
                    }
                }
            }
        } else {
            // 内嵌：底部渐变 + 单行控制条；大播放 / 暂停按钮压在画面正中，随控制条一起显隐。
            VideoInlineControls(
                state = state,
                speed = speed,
                uiLang = uiLang,
                captionLangs = captionLangs,
                selectedCaption = selectedCaption,
                menu = menu,
                showSpeed = showSpeed,
                showFullscreen = showFullscreen,
                onInteraction = onInteraction,
                onPlayPause = onPlayPause,
                onSeek = onSeek,
                onSpeed = onSpeed,
                onCaption = onCaption,
                onToggleFullscreen = onToggleFullscreen,
                onToggleMenu = { target ->
                    onInteraction()
                    menu = if (menu == target) VideoMenu.None else target
                },
            )
            VideoCenterPlayButton(
                playing = state.phase == VideoState.Phase.Playing,
                contentDescription = when (state.phase) {
                    VideoState.Phase.Playing -> str("ds.video.pause")
                    VideoState.Phase.Ended -> str("ds.video.replay")
                    else -> str("ds.video.play")
                },
                onClick = { onInteraction(); onPlayPause() },
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

/** 字幕按钮的记号：CC 是通用符号，不随语言变化，不是界面文案。 */
internal const val CAPTION_MARK = "CC"

/** 倍速 / 字幕选择：卡片底的小按钮，横向可滚动，窄屏也放得下。 */
@Composable
internal fun VideoMenuRow(
    menu: VideoMenu,
    speed: Float,
    uiLang: String,
    captionLangs: List<String>,
    selectedCaption: String?,
    onInteraction: () -> Unit,
    onSpeed: (Float) -> Unit,
    onCaption: (String?) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (menu) {
            VideoMenu.Captions -> {
                SmallButton(
                    text = str("ds.video.caption.off"),
                    onClick = { onInteraction(); onCaption(null) },
                    primary = selectedCaption == null,
                )
                captionLangs.forEach { lang ->
                    val key = videoCaptionLabelKey(lang, uiLang) ?: return@forEach
                    SmallButton(
                        text = str(key),
                        onClick = { onInteraction(); onCaption(lang) },
                        primary = selectedCaption == lang,
                    )
                }
            }
            VideoMenu.Speed -> VIDEO_SPEEDS.forEach { value ->
                SmallButton(
                    text = videoSpeedLabel(value),
                    onClick = { onInteraction(); onSpeed(value) },
                    primary = speed == value,
                )
            }
            VideoMenu.None -> Unit
        }
    }
}

/** 带文字的图标按钮（CC / 倍速）：40dp 热区，选中时品牌色。 */
@Composable
private fun VideoTextControl(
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
            .height(40.dp)
            .clip(RoundedCornerShape(t.radii.sm))
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = t.spacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        EText(
            text,
            style = TextStyles.Micro,
            color = if (active) t.colors.brand else t.colors.onBrand,
            maxLines = 1,
        )
    }
}

