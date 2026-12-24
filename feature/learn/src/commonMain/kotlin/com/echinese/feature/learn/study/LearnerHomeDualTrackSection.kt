package com.echinese.feature.learn.study

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.learner.FigmaCompactFeedCard
import com.echinese.core.designsystem.components.learner.FigmaDiscoveryCard
import com.echinese.core.designsystem.components.learner.LearnerCoverArt
import com.echinese.core.designsystem.components.learner.LearnerSectionHead
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.coverArtForCourse
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

/**
 * Figma `M-H1` 学考双轨精选（`FigmaDiscoveryCard` 干净水彩插画 + 模考 4dp 鎏金书脊）+
 * 2 列瀑布探索小卡（`FigmaCompactFeedCard` 唯一推荐信号 + `<50` 热度保护）。
 */
@Composable
internal fun HomeDualTrackSection(
    state: LearnerHomeUiState,
    nav: Navigator,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        LearnerSectionHead(
            title = str("learner.home.dual_section_title"),
            actionLabel = str("learner.home.view_all"),
            onAction = { nav.switchTab("courses") },
        )

        val featuredCourse = state.featuredCourse
        if (featuredCourse != null) {
            val total = state.featuredCourseTotal.coerceAtLeast(1)
            val progress = (state.featuredCourseCompleted.toFloat() / total.toFloat()).coerceAtLeast(0.08f)
            FigmaDiscoveryCard(
                title = featuredCourse.title[explainLang].ifBlank { featuredCourse.id },
                signalLabel = str("learner.home.signal_next"),
                metaLabel = s.format("learner.home.lessons_count", total),
                subtitle = s.format("learner.home.progress_summary", state.featuredCourseCompleted, total),
                ctaLabel = str("learner.home.open_course_arrow"),
                coverArt = coverArtForCourse(featuredCourse.id, featuredCourse.level, featuredCourse.track),
                progress = progress,
                isExam = false,
                onClick = { nav.go(Route.CourseRoute(featuredCourse.id)) },
            )
        } else {
            LearnerSurfaceCard {
                EText(text = str("learner.home.empty_courses"), style = TextStyles.Small, color = c.muted)
            }
        }

        val featuredExam = state.featuredExam
        if (featuredExam != null) {
            val passRatio = (featuredExam.passLine.toFloat() / featuredExam.totalScore.coerceAtLeast(1).toFloat())
                .coerceIn(0.1f, 1f)
            FigmaDiscoveryCard(
                title = featuredExam.title[s.lang].ifBlank { featuredExam.id },
                signalLabel = str("learner.home.signal_sprint"),
                metaLabel = s.format("learner.home.exam_part_summary", featuredExam.questionCount, featuredExam.durationMinutes),
                subtitle = s.format(
                    "learner.home.exam_summary_meta",
                    featuredExam.questionCount,
                    featuredExam.durationMinutes,
                    featuredExam.totalScore,
                ),
                ctaLabel = str("learner.home.exam_view_detail"),
                coverArt = LearnerCoverArt.ExamStudio,
                progress = passRatio,
                isExam = true,
                onClick = {
                    if (featuredExam.isOnline && state.signedIn) {
                        nav.go(Route.OnlineExamRoute(featuredExam.id, featuredExam.attemptId))
                    } else {
                        nav.go(Route.ExamDetailRoute(featuredExam.id))
                    }
                },
            )
        } else {
            LearnerSurfaceCard {
                EText(text = str("learner.home.empty_exams"), style = TextStyles.Small, color = c.muted)
            }
        }

        LearnerSectionHead(title = str("learner.home.feed_title"))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val second = state.secondaryCourse
            if (second != null) {
                FigmaCompactFeedCard(
                    title = second.title[explainLang].ifBlank { second.id },
                    signalLabel = str("learner.home.signal_new"),
                    footerMeta = str("learner.home.meta_protected"),
                    coverArt = coverArtForCourse(second.id, second.level, second.track),
                    onClick = { nav.go(Route.CourseRoute(second.id)) },
                    modifier = Modifier.weight(1f),
                )
            } else {
                FigmaCompactFeedCard(
                    title = str("learner.home.speaking_title"),
                    signalLabel = str("learner.home.speaking_badge"),
                    footerMeta = str("learner.home.meta_protected"),
                    coverArt = LearnerCoverArt.MarketWarm,
                    onClick = { nav.go(Route.SpeakingHubRoute("coffee")) },
                    modifier = Modifier.weight(1f),
                )
            }
            FigmaCompactFeedCard(
                title = str("learner.home.demo_title"),
                signalLabel = str("learner.home.demo_badge"),
                footerMeta = str("learner.home.demo_open"),
                coverArt = LearnerCoverArt.CourtyardStudy,
                onClick = { nav.go(Route.DemoLessonRoute) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
