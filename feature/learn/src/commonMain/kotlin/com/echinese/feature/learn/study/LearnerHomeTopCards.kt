package com.echinese.feature.learn.study

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.learner.FigmaQuickPracticePosterCard
import com.echinese.core.designsystem.components.learner.LearnerCoverArt
import com.echinese.core.designsystem.components.learner.LearnerMiniCard
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerSectionHead
import com.echinese.core.designsystem.components.learner.LearnerSoftCard
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.mascot.ChimeMascot
import com.echinese.core.designsystem.components.mascot.ChimeMood
import com.echinese.core.designsystem.components.mascot.ChimePose
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.LearnerIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeGreetingSection(
    state: LearnerHomeUiState,
    nav: Navigator,
    onOpenWorkbench: () -> Unit = {},
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current
    val greeting = s[state.greetingKey]
    val heading = if (state.userName != null) {
        s.format("learner.home.greeting_named", greeting, state.userName)
    } else {
        s.format("learner.home.greeting_guest", greeting)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                EText(
                    text = heading,
                    style = TextStyles.H1.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp),
                    color = c.ink,
                    maxLines = 2,
                )
                val primaryTitle = state.hero?.course?.title?.let {
                    it[s.lang].ifBlank { it[explainLang] }
                }.orEmpty()
                if (primaryTitle.isNotBlank()) {
                    EText(
                        text = primaryTitle,
                        style = TextStyles.Small,
                        color = c.muted,
                        maxLines = 1,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.card, RoundedCornerShape(16.dp))
                    .border(1.dp, c.line, RoundedCornerShape(16.dp))
                    .clickable(role = Role.Button) { nav.go(Route.SpeakingHubRoute("coffee-tea")) }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                ChimeMascot(
                    mood = if (state.signedIn && state.dailyGoalMet) ChimeMood.Celebrate else ChimeMood.Happy,
                    pose = ChimePose.Peek,
                    size = 48.dp,
                    contentDescription = s["learner.home.slide_speaking"],
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LearnerPillCta(
                text = if (state.signedIn && state.dailyGoalMet) {
                    s["learner.home.goal_done_pill"]
                } else {
                    s.format("learner.home.workbench_pill", state.todayLessons, state.dailyGoalTarget)
                },
                style = LearnerPillStyle.Soft,
                onClick = onOpenWorkbench,
            )
            if (state.activeExam == null && !state.onboardingCompleted) {
                LearnerPillCta(
                    text = str("learner.home.choose_goal_action"),
                    style = LearnerPillStyle.Solid,
                    onClick = { nav.go(Route.OnboardingRoute) },
                )
            }
            if (state.activeExam == null) {
                state.daysUntilExam?.let { daysLeft ->
                    LearnerPillCta(
                        text = s.format("learner.home.exam_countdown_pill", daysLeft),
                        style = if (daysLeft <= 14) LearnerPillStyle.Soft else LearnerPillStyle.Outline,
                        onClick = { nav.switchTab("exam") },
                    )
                }
            }
        }

        state.activeExam?.let { exam ->
            ActiveExamSafetyPill(
                title = exam.title[s.lang].ifBlank { exam.paperId },
                onClick = {
                    if (exam.isOnline) {
                        nav.go(Route.OnlineExamRoute(exam.paperId, exam.attemptId))
                    } else {
                        nav.go(Route.PaperRoute(exam.paperId))
                    }
                },
            )
        }
    }
}

@Composable
private fun ActiveExamSafetyPill(title: String, onClick: () -> Unit) {
    val t = LocalTokens.current
    val c = t.colors
    val s = LocalStrings.current
    val shape = RoundedCornerShape(t.radii.pill)
    val source = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(source)
            .clip(shape)
            .background(c.goldSoft, shape)
            .border(1.dp, c.warningBorder, shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(c.gold, CircleShape))
        EText(
            text = s.format("learner.home.active_exam_alert", title) + " " + s["learner.home.resume_exam"],
            modifier = Modifier.weight(1f),
            style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = c.goldDark,
        )
    }
}

/**
 * Figma `M-H1`「5 分钟速练 · 微课与 AI 开口」横向海报轨道。
 */
@Composable
internal fun HomeQuickPracticeRail(
    reviewDueCount: Int,
    signedIn: Boolean = false,
    nav: Navigator,
) {
    val s = LocalStrings.current
    val dueDisplay = if (signedIn || reviewDueCount > 0) reviewDueCount else 6
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LearnerSectionHead(title = str("learner.home.quick_rail_title"))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FigmaQuickPracticePosterCard(
                badge = str("learner.home.speaking_badge"),
                title = str("learner.home.quick_coffee_title"),
                subtitle = str("learner.home.speaking_subtitle"),
                ctaLabel = str("learner.home.speaking_cta"),
                coverArt = LearnerCoverArt.MarketWarm,
                tileIndex = 0,
                onClick = { nav.go(Route.SpeakingHubRoute("coffee")) },
            )
            FigmaQuickPracticePosterCard(
                badge = str("learner.home.review_badge"),
                title = s.format("learner.home.review_title", dueDisplay),
                subtitle = str("learner.home.review_subtitle"),
                ctaLabel = str("learner.home.review_action"),
                coverArt = LearnerCoverArt.CourtyardStudy,
                tileIndex = 1,
                onClick = { nav.go(Route.MicroReviewRoute) },
            )
            FigmaQuickPracticePosterCard(
                badge = str("learner.home.speaking_badge"),
                title = str("learner.home.quick_work_title"),
                subtitle = str("learner.home.guest_demo_subtitle"),
                ctaLabel = str("learner.home.speaking_cta"),
                coverArt = LearnerCoverArt.ExamStudio,
                tileIndex = 2,
                onClick = { nav.go(Route.SpeakingHubRoute("work")) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeConditionalCards(
    reviewDueCount: Int,
    placement: PlacementSummaryUi?,
    latestOnlineExam: LatestOnlineExamUi? = null,
    nav: Navigator,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current

    latestOnlineExam?.let { exam ->
        LearnerMiniCard(onClick = { nav.go(Route.OnlineExamRoute(exam.examId, exam.attemptId)) }) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    LearnerSoftTag(text = str("learner.home.tag_exam"), tone = LearnerTagTone.Brand)
                    if (exam.passed == false) {
                        LearnerSoftTag(text = str("learner.home.exam_failed_badge"), tone = LearnerTagTone.Danger)
                    } else if (exam.awaitingTeacherGrading) {
                        LearnerSoftTag(text = str("learner.exam.part_writing"), tone = LearnerTagTone.Gold)
                    }
                }
                EText(
                    text = if (exam.awaitingTeacherGrading) {
                        s.format("learner.home.exam_grading_alert", exam.title[s.lang].ifBlank { exam.examId })
                    } else {
                        s.format(
                            "learner.home.latest_exam_alert",
                            exam.title[s.lang].ifBlank { exam.examId },
                            exam.score,
                            exam.maxScore,
                        )
                    },
                    style = TextStyles.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                    color = c.ink,
                )
            }
            EText(
                text = str("learner.home.view_exam_report"),
                style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
                color = c.brand,
            )
        }
    }

    if (reviewDueCount > 0) {
        LearnerMiniCard(onClick = { nav.go(Route.MicroReviewRoute) }) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    LearnerSoftTag(text = str("learner.home.review_badge"), tone = LearnerTagTone.Gold)
                    EText(
                        text = s.format("learner.home.review_title", reviewDueCount),
                        style = TextStyles.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                        color = c.ink,
                    )
                }
                EText(
                    text = str("learner.home.review_subtitle"),
                    style = TextStyles.Small.copy(fontSize = 12.sp),
                    color = c.muted,
                )
            }
            LearnerPillCta(
                text = str("learner.home.review_action"),
                style = LearnerPillStyle.Soft,
                trailingIcon = LearnerIcons.ArrowRight,
                onClick = { nav.go(Route.MicroReviewRoute) },
            )
        }
    }

    if (placement == null) {
        LearnerSoftCard {
            Row(Modifier.fillMaxWidth()) {
                LearnerSoftTag(text = str("learner.home.placement_badge"), tone = LearnerTagTone.Gold)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                EText(
                    text = str("learner.home.placement_title"),
                    style = TextStyles.H2.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    color = c.ink,
                )
                EText(
                    text = str("learner.home.placement_subtitle"),
                    style = TextStyles.Small.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    color = c.ink2,
                )
            }
            Row {
                LearnerPillCta(
                    text = str("learner.home.placement_action"),
                    style = LearnerPillStyle.Solid,
                    trailingIcon = LearnerIcons.ArrowRight,
                    onClick = { nav.go(Route.QuickCheckRoute()) },
                )
            }
        }
    } else {
        LearnerMiniCard(onClick = { nav.go(Route.PlanResultRoute) }) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    LearnerSoftTag(text = str("learner.home.placement_summary_title"), tone = LearnerTagTone.Green)
                    EText(
                        text = s.format("learner.home.placement_summary_bands", placement.oralBand, placement.literacyBand),
                        style = TextStyles.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                        color = c.ink,
                    )
                }
                EText(
                    text = str(placement.profileKey),
                    style = TextStyles.Small.copy(fontSize = 12.sp),
                    color = c.muted,
                )
            }
            EText(
                text = str("learner.home.placement_view_diagnosis"),
                style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
                color = c.brand,
            )
        }
    }
}
