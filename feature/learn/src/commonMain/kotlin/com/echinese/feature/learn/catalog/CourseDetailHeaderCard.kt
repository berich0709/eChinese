package com.echinese.feature.learn.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.learner.LearnerBarTone
import com.echinese.core.designsystem.components.learner.LearnerCoverBox
import com.echinese.core.designsystem.components.learner.LearnerFilterPill
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerRadiusXl
import com.echinese.core.designsystem.components.learner.LearnerSectionHead
import com.echinese.core.designsystem.components.learner.LearnerSoftCard
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTactileButton
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.learner.LearnerThinBar
import com.echinese.core.designsystem.components.learner.coverArtForCourse
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.icons.LearnerIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import kotlin.math.roundToInt

/**
 * Figma `M-C0d` 课程详情水彩封面头卡：
 * 支持置顶同步、课程版本记录查询、讲解语言与整课离线媒体预取。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CourseDetailHeaderCard(
    state: CatalogUiState,
    title: String,
    pinned: Boolean,
    resumeLessonId: String?,
    explainFollowUi: Boolean,
    explainLang: LangCode,
    offlineDownloaded: Boolean,
    includeVideos: Boolean,
    onTogglePin: () -> Unit,
    onResumeLesson: (String) -> Unit,
    onSelectExplain: (Boolean, LangCode?) -> Unit,
    onToggleOffline: () -> Unit,
    onToggleVideos: () -> Unit,
    onShowVersions: (() -> Unit)? = null,
) {
    val t = LocalTokens.current
    val c = t.colors
    val s = LocalStrings.current
    val fraction = completionFraction(state.doneLessons, state.totalLessons)
    val percent = (fraction * 100f).roundToInt().coerceIn(0, 100)
    val hasProgress = state.doneLessons > 0 || state.units.any { u -> u.lessons.any { it.status != CatalogLessonStatus.None } }
    val estSizeMb = (state.totalLessons.coerceAtLeast(1) * if (includeVideos) 8 else 2)
    val shape = RoundedCornerShape(LearnerRadiusXl)
    var moreOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.card, shape)
            .border(t.bento.cardBorderWidth, c.line, shape),
    ) {
        LearnerCoverBox(
            art = coverArtForCourse(title, state.level, ""),
            coverUrl = state.coverUrl,
            contentDescription = title,
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!state.levelLabel.isNullOrBlank()) {
                        LearnerSoftTag(text = state.levelLabel, tone = LearnerTagTone.Brand)
                    } else if (state.level > 0) {
                        LearnerSoftTag(text = s.format("learn.catalog.level", state.level), tone = LearnerTagTone.Brand)
                    }
                    LearnerSoftTag(
                        text = s.format("learn.catalog.lessons_chip", state.totalLessons),
                        tone = LearnerTagTone.Neutral,
                    )
                    state.latestVersion?.let { ver ->
                        Box(
                            modifier = if (onShowVersions != null) {
                                Modifier.clickable(role = Role.Button, onClick = onShowVersions)
                            } else {
                                Modifier
                            },
                        ) {
                            LearnerSoftTag(text = ver, tone = LearnerTagTone.Neutral)
                        }
                    }
                    if (offlineDownloaded) {
                        LearnerSoftTag(text = str("learn.catalog.offline_ready"), tone = LearnerTagTone.Green)
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PinCoursePill(pinned = pinned, onClick = onTogglePin)
                    MoreCircleButton(onClick = { moreOpen = true })
                }
            }

            EText(
                text = title,
                style = TextStyles.H1.copy(fontSize = 21.sp, fontWeight = FontWeight.Bold, lineHeight = 27.sp),
                color = c.ink,
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    EText(
                        text = s.format("learn.catalog.progress", state.doneLessons, state.totalLessons),
                        style = TextStyles.Small.copy(fontSize = 12.sp),
                        color = c.ink2,
                    )
                    EText(
                        text = "$percent%",
                        style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = c.brand,
                    )
                }
                LearnerThinBar(
                    progress = fraction.coerceAtLeast(if (hasProgress) 0.06f else 0f),
                    tone = LearnerBarTone.Brand,
                )
            }

            if (resumeLessonId != null) {
                LearnerTactileButton(
                    text = if (hasProgress) str("learn.catalog.resume") else str("learn.catalog.start"),
                    fullWidth = true,
                    trailingIcon = LearnerIcons.ArrowRight,
                    onClick = { onResumeLesson(resumeLessonId) },
                )
            }
        }
    }

    BottomSheet(
        visible = moreOpen,
        onDismiss = { moreOpen = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            LearnerSectionHead(title = str("learn.catalog.more_options"))
            LearnerSurfaceCard(gap = 10.dp) {
                EText(
                    text = str("learn.catalog.explain_label"),
                    style = TextStyles.Small.copy(fontWeight = FontWeight.Bold),
                    color = c.ink,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LearnerFilterPill(
                        text = str("learn.catalog.explain_follow_ui"),
                        active = explainFollowUi,
                        small = true,
                        onClick = { onSelectExplain(true, null) },
                    )
                    listOf(
                        Langs.ID to "learn.catalog.explain_id",
                        Langs.EN to "learn.catalog.explain_en",
                        Langs.ZH to "learn.catalog.explain_zh",
                    ).forEach { (code, key) ->
                        LearnerFilterPill(
                            text = str(key),
                            active = !explainFollowUi && explainLang == code,
                            small = true,
                            onClick = { onSelectExplain(false, code) },
                        )
                    }
                }
            }

            LearnerSoftCard(gap = 10.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    EText(
                        text = str(if (offlineDownloaded) "learn.catalog.offline_ready" else "learn.catalog.offline_download"),
                        style = TextStyles.Body.copy(fontWeight = FontWeight.Bold),
                        color = c.ink,
                    )
                    EText(
                        text = s.format("learn.catalog.offline_est_size", estSizeMb),
                        style = TextStyles.Small.copy(fontSize = 12.sp),
                        color = c.muted,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Checkbox, onClick = onToggleVideos)
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val boxShape = RoundedCornerShape(4.dp)
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(boxShape)
                            .background(if (includeVideos) c.brand else c.card, boxShape)
                            .border(1.dp, if (includeVideos) c.brand else c.line, boxShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (includeVideos) {
                            EIcon(EIcons.Check, c.onBrand, size = 12.dp)
                        }
                    }
                    EText(
                        text = str("learn.catalog.offline_include_videos"),
                        modifier = Modifier.weight(1f),
                        style = TextStyles.Small.copy(fontSize = 12.sp),
                        color = c.ink2,
                    )
                }
                LearnerPillCta(
                    text = str(if (offlineDownloaded) "learn.catalog.offline_remove" else "learn.catalog.offline_download"),
                    style = if (offlineDownloaded) LearnerPillStyle.Outline else LearnerPillStyle.Solid,
                    fullWidth = true,
                    onClick = onToggleOffline,
                )
            }

            if (onShowVersions != null && state.latestVersion != null) {
                LearnerPillCta(
                    text = s.format("learn.catalog.version_history", state.latestVersion),
                    style = LearnerPillStyle.Soft,
                    fullWidth = true,
                    onClick = {
                        moreOpen = false
                        onShowVersions()
                    },
                )
            }
        }
    }
}

@Composable
private fun PinCoursePill(pinned: Boolean, onClick: () -> Unit) {
    val t = LocalTokens.current
    val c = t.colors
    val shape = RoundedCornerShape(t.radii.pill)
    val source = remember { MutableInteractionSource() }
    val bg = if (pinned) c.goldSoft else c.sunken
    val borderColor = if (pinned) c.warningBorder else c.line
    val fg = if (pinned) c.goldDark else c.ink2
    Row(
        modifier = Modifier
            .pressable(source)
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, borderColor, shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        EIcon(LearnerIcons.Pin, fg, size = 13.dp)
        EText(
            text = if (pinned) str("learn.catalog.unpin") else str("learn.catalog.pin"),
            style = TextStyles.Small.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
private fun MoreCircleButton(onClick: () -> Unit) {
    val c = LocalTokens.current.colors
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(34.dp)
            .pressable(source)
            .clip(CircleShape)
            .background(c.sunken, CircleShape)
            .border(1.dp, c.line, CircleShape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        EIcon(
            icon = LearnerIcons.MoreHorizontal,
            tint = c.ink,
            size = 18.dp,
            contentDescription = str("learn.catalog.more_options"),
        )
    }
}
