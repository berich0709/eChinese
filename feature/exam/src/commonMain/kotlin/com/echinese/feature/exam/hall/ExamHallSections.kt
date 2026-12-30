package com.echinese.feature.exam.hall

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.cms.CmsPlacement
import com.echinese.core.data.cms.CmsPlacementAction
import com.echinese.core.designsystem.components.learner.FigmaDiscoveryCard
import com.echinese.core.designsystem.components.learner.LearnerCoverArt
import com.echinese.core.designsystem.components.learner.LearnerFilterPill
import com.echinese.core.designsystem.components.learner.LearnerRadiusMd
import com.echinese.core.designsystem.components.learner.LearnerSectionHead
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTactileButton
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.formatShortDate
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

@Composable
internal fun ExamsCmsHeroBanner(
    hero: CmsPlacement,
    signedIn: Boolean,
    nav: Navigator,
) {
    val s = LocalStrings.current
    FigmaDiscoveryCard(
        title = hero.title,
        signalLabel = hero.badge?.takeIf { it.isNotBlank() } ?: s["learner.exam.tag"],
        metaLabel = "",
        subtitle = hero.subtitle.orEmpty(),
        ctaLabel = hero.ctaLabel?.takeIf { it.isNotBlank() } ?: s["learner.exam.view_detail"],
        showCtaArrow = true,
        coverUrl = hero.imageUrl,
        coverArt = LearnerCoverArt.ExamStudio,
        isExam = true,
        onClick = {
            val action = hero.action
            when (action?.type) {
                CmsPlacementAction.TYPE_PLACEMENT -> nav.go(Route.QuickCheckRoute())
                CmsPlacementAction.TYPE_EXAM -> action.examId?.takeIf { it.isNotBlank() }?.let { eid ->
                    if (signedIn) nav.go(Route.OnlineExamRoute(eid)) else nav.go(Route.ExamDetailRoute(eid))
                }
                CmsPlacementAction.TYPE_COURSE -> action.courseId?.takeIf { it.isNotBlank() }?.let { cid ->
                    nav.go(Route.CourseRoute(cid))
                }
                CmsPlacementAction.TYPE_PATH -> action.targetSlug?.takeIf { it.isNotBlank() }?.let { slug ->
                    nav.go(Route.LearningPathRoute(slug))
                }
                CmsPlacementAction.TYPE_PAGE -> action.slug?.takeIf { it.isNotBlank() }?.let { slug ->
                    nav.go(Route.StaticPageRoute(slug))
                }
                else -> nav.go(Route.QuickCheckRoute())
            }
        },
    )
}

@Composable
internal fun ExamPurposeFilterRow(
    selectedPurpose: String,
    onSelect: (String) -> Unit,
) {
    val s = LocalStrings.current
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(
            "all" to "learner.exam.purpose_all",
            "mock" to "learner.exam.purpose_mock",
            "drill" to "learner.exam.purpose_drill",
            "quiz" to "learner.exam.purpose_quiz",
        ).forEach { (key, labelKey) ->
            LearnerFilterPill(
                text = s[labelKey],
                active = selectedPurpose == key,
                small = true,
                onClick = { onSelect(key) },
            )
        }
    }
}

@Composable
internal fun GuestExamHistoryCard(onSignIn: () -> Unit) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    LearnerSurfaceCard(padding = PaddingValues(22.dp), gap = 12.dp) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EText(
                text = s["learner.exam.guest_history_title"],
                style = TextStyles.H2.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = c.ink,
                align = TextAlign.Center,
            )
            EText(text = s["learner.exam.guest_history_hint"], style = TextStyles.Small, color = c.ink2, align = TextAlign.Center)
            LearnerTactileButton(text = s["learner.exam.signin_to_exam"], onClick = onSignIn)
        }
    }
}

@Composable
internal fun SignedInResultsSection(
    attempts: List<LearnerExamAttemptUi>,
    onOpenAttempt: (LearnerExamAttemptUi) -> Unit,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LearnerSectionHead(title = s["learner.exam.my_results"])
        LearnerSurfaceCard(padding = PaddingValues(horizontal = 18.dp, vertical = 14.dp), gap = 0.dp) {
            if (attempts.isEmpty()) {
                EText(
                    text = s["learner.exam.my_results_empty"],
                    modifier = Modifier.padding(vertical = 6.dp),
                    style = TextStyles.Small,
                    color = c.muted,
                )
            } else {
                attempts.forEachIndexed { idx, attempt ->
                    if (idx > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.lineSubtle))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(LearnerRadiusMd))
                            .clickable(role = Role.Button) { onOpenAttempt(attempt) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            EText(
                                text = resolveExamTitle(attempt.title, attempt.level, s),
                                style = TextStyles.Body.copy(fontWeight = FontWeight.SemiBold),
                                color = c.ink,
                            )
                            if (attempt.startedOrFinishedAtMs > 0L) {
                                EText(
                                    text = s.formatShortDate(attempt.startedOrFinishedAtMs),
                                    style = TextStyles.Small.copy(fontSize = 12.sp),
                                    color = c.muted,
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (attempt.inProgress) {
                                LearnerSoftTag(text = s["learner.exam.in_progress_tag"], tone = LearnerTagTone.Gold)
                            } else if (attempt.awaitingGrading) {
                                LearnerSoftTag(text = s["learner.exam.grading_tag"], tone = LearnerTagTone.Gold)
                            } else if (attempt.totalScore != null && attempt.maxScore != null) {
                                EText(
                                    text = s.format("learner.exam.score_pair", attempt.totalScore, attempt.maxScore),
                                    style = TextStyles.Body.copy(fontWeight = FontWeight.Bold),
                                    color = c.ink,
                                )
                                attempt.passed?.let { pass ->
                                    LearnerSoftTag(
                                        text = s[if (pass) "learner.exam.passed_tag" else "learner.exam.failed_tag"],
                                        tone = if (pass) LearnerTagTone.Green else LearnerTagTone.Danger,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
