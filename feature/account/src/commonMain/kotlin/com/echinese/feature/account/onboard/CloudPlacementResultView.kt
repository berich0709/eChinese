package com.echinese.feature.account.onboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.ai.pickCloudLocalizedText
import com.echinese.core.data.placement.CloudPlacementConstants
import com.echinese.core.data.placement.CloudPlacementDimensionScoreDto
import com.echinese.core.data.placement.CloudPlacementScoreResponseDto
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerRadiusLg
import com.echinese.core.designsystem.components.learner.LearnerRadiusXl
import com.echinese.core.designsystem.components.learner.LearnerSectionHead
import com.echinese.core.designsystem.components.learner.LearnerSoftCard
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTactileButton
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.icons.LearnerIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlin.math.roundToInt

@Composable
internal fun CloudPlacementResultView(
    score: CloudPlacementScoreResponseDto,
    signedIn: Boolean,
    aiDiagnosis: PlacementAiDiagnosisUiState = PlacementAiDiagnosisUiState.Hidden,
    onGenerateDiagnosis: () -> Unit = {},
    onOpenCourse: (String) -> Unit,
    onOpenLesson: (String, String) -> Unit,
    onRequireLogin: () -> Unit,
    onRetake: () -> Unit,
    onFinishHome: () -> Unit,
) {
    val c = LocalTokens.current.colors
    val b = LocalTokens.current.bento
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current

    val profileKey = when (score.profileKind) {
        CloudPlacementConstants.PROFILE_ORAL_AHEAD -> "learner.placement.profile_oral_ahead"
        CloudPlacementConstants.PROFILE_LITERACY_AHEAD -> "learner.placement.profile_literacy_ahead"
        else -> "learner.placement.profile_balanced"
    }

    Column(Modifier.fillMaxSize().background(c.bg)) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 双维画像 Hero 卡
            val heroShape = RoundedCornerShape(LearnerRadiusXl)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(heroShape)
                    .background(b.heroBg, heroShape)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LearnerSoftTag(text = s[profileKey], tone = LearnerTagTone.Gold)
                EText(
                    text = s["learner.placement.res_title"],
                    style = TextStyles.H1.copy(fontSize = 21.sp, fontWeight = FontWeight.Bold, lineHeight = 27.sp),
                    color = b.heroText,
                )
                EText(
                    text = s["learner.placement.res_sub"],
                    style = TextStyles.Small.copy(lineHeight = 18.sp),
                    color = b.heroMuted,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DimensionBandCard(
                        label = s["learner.placement.dim_oral"],
                        dim = score.oral,
                        goldTone = true,
                        modifier = Modifier.weight(1f),
                    )
                    DimensionBandCard(
                        label = s["learner.placement.dim_literacy"],
                        dim = score.literacy,
                        goldTone = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 推荐起步课程
            if (score.recommendedCourses.isNotEmpty()) {
                LearnerSurfaceCard(gap = 12.dp) {
                    LearnerSectionHead(title = s["learner.placement.rec_courses"])
                    score.recommendedCourses.forEach { rec ->
                        val title = pickCloudLocalizedText(rec.title, explainLang)
                            .ifBlank { pickCloudLocalizedText(rec.title, s.lang) }
                            .ifBlank { rec.courseId }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(LearnerRadiusLg))
                                .background(c.sunken, RoundedCornerShape(LearnerRadiusLg))
                                .clickable(role = Role.Button) { onOpenCourse(rec.courseId) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f).padding(end = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                LearnerSoftTag(
                                    text = s["learner.placement.reason_start"],
                                    tone = LearnerTagTone.Green,
                                )
                                EText(
                                    text = title,
                                    style = TextStyles.Body.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                                    color = c.ink,
                                )
                            }
                            LearnerPillCta(
                                text = s["learner.placement.open_course"],
                                style = LearnerPillStyle.Solid,
                                onClick = { onOpenCourse(rec.courseId) },
                            )
                        }
                    }
                }
            }

            // 针对薄弱点补强课次
            if (score.remedialLessons.isNotEmpty()) {
                LearnerSurfaceCard(gap = 10.dp) {
                    LearnerSectionHead(title = s["learner.placement.remedial_title"])
                    score.remedialLessons.take(4).forEach { lesson ->
                        val lessonTitle = pickCloudLocalizedText(lesson.lessonTitle, explainLang)
                            .ifBlank { pickCloudLocalizedText(lesson.lessonTitle, s.lang) }
                            .ifBlank { lesson.lessonId }
                        val courseTitle = pickCloudLocalizedText(lesson.courseTitle, explainLang)
                            .ifBlank { pickCloudLocalizedText(lesson.courseTitle, s.lang) }
                            .ifBlank { lesson.courseId }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(LearnerRadiusLg))
                                .background(c.sunken, RoundedCornerShape(LearnerRadiusLg))
                                .clickable(role = Role.Button) { onOpenLesson(lesson.courseId, lesson.lessonId) }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f).padding(end = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                EText(
                                    text = s.format("learner.placement.remedial_item", lesson.lessonOrder, lessonTitle),
                                    style = TextStyles.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                                    color = c.ink,
                                )
                                EText(
                                    text = courseTitle,
                                    style = TextStyles.Small.copy(fontSize = 12.sp),
                                    color = c.muted,
                                    maxLines = 1,
                                )
                            }
                            EIcon(EIcons.ChevR, c.muted, size = 18.dp)
                        }
                    }
                }
            }

            // AI 母语诊断报告 或 游客注册认领引导卡
            if (!signedIn || score.attemptId == null) {
                LearnerSoftCard(gap = 10.dp) {
                    EText(
                        text = s["learner.placement.guest_claim_title"],
                        style = TextStyles.Body.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                        color = c.ink,
                    )
                    EText(
                        text = s["learner.placement.guest_claim_desc"],
                        style = TextStyles.Small.copy(lineHeight = 18.sp),
                        color = c.ink2,
                    )
                    LearnerPillCta(
                        text = s["learner.placement.guest_claim_cta"],
                        style = LearnerPillStyle.Solid,
                        trailingIcon = LearnerIcons.ArrowRight,
                        onClick = onRequireLogin,
                    )
                }
            } else if (aiDiagnosis !is PlacementAiDiagnosisUiState.Hidden) {
                PlacementAiDiagnosisCard(
                    state = aiDiagnosis,
                    onGenerate = onGenerateDiagnosis,
                    onOpenRemedialLesson = onOpenLesson,
                )
            }
        }

        // 底部固定操作栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.card)
                .drawBehind {
                    drawLine(c.line, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
                }
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LearnerPillCta(
                text = s["learner.placement.retake"],
                style = LearnerPillStyle.Outline,
                onClick = onRetake,
            )
            Box(Modifier.weight(1f)) {
                LearnerTactileButton(
                    text = s["learner.placement.finish_home"],
                    trailingIcon = LearnerIcons.ArrowRight,
                    fullWidth = true,
                    onClick = onFinishHome,
                )
            }
        }
    }
}

@Composable
private fun DimensionBandCard(
    label: String,
    dim: CloudPlacementDimensionScoreDto,
    goldTone: Boolean,
    modifier: Modifier = Modifier,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val pct = (dim.accuracy * 100.0).roundToInt().coerceIn(0, 100)
    val shape = RoundedCornerShape(LearnerRadiusLg)
    val barShape = RoundedCornerShape(999.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(c.card, shape)
            .padding(PaddingValues(horizontal = 12.dp, vertical = 12.dp)),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            LearnerSoftTag(
                text = label,
                tone = if (goldTone) LearnerTagTone.Gold else LearnerTagTone.Brand,
            )
            EText(
                text = dim.band.ifBlank { "L0" },
                style = TextStyles.H2.copy(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold),
                color = c.ink,
            )
        }
        Box(
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(barShape).background(c.sunken, barShape),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((pct / 100f).coerceIn(0.08f, 1f))
                    .clip(barShape)
                    .background(if (goldTone) c.gold else c.brand, barShape),
            )
        }
        EText(
            text = s.format("learner.placement.band_stats", pct, dim.correctCount, dim.totalCount.coerceAtLeast(1)),
            style = TextStyles.Small.copy(fontSize = 11.sp),
            color = c.muted,
            maxLines = 1,
        )
    }
}
