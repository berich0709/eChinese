package com.echinese.feature.learn.study

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.data.discovery.DiscoveryItemDto
import com.echinese.core.designsystem.components.learner.FigmaCompactFeedCard
import com.echinese.core.designsystem.components.learner.FigmaDiscoveryCard
import com.echinese.core.designsystem.components.learner.LearnerCoverArt
import com.echinese.core.designsystem.components.learner.LearnerFilterPill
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
 * Web `HomePage` 学考双轨精选 + 底部统一发现流（`发现更多好课与模考`：`全部 / 课程 / 模考` 筛选 + 真实水彩封面 + 供给徽标 + 已学完自动沉底）。
 */
@Composable
internal fun HomeDualTrackSection(
    state: LearnerHomeUiState,
    nav: Navigator,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current
    var feedFilter by rememberSaveable { mutableStateOf("all") }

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
            val levelText = featuredCourse.levelLabel
                ?: featuredCourse.level.takeIf { it > 0 }?.let { "HSK $it" }
            FigmaDiscoveryCard(
                title = featuredCourse.title[s.lang].ifBlank { featuredCourse.title[explainLang] }.ifBlank { featuredCourse.id },
                signalLabel = str("learner.home.tag_course"),
                metaLabel = s.format("learner.home.lessons_count", total),
                subtitle = state.featuredCourseSummary?.let { it[s.lang].ifBlank { it[explainLang] } }?.takeIf { it.isNotBlank() },
                bottomMeta = s.format("learner.home.progress_summary", state.featuredCourseCompleted, total),
                ctaLabel = str("learner.home.open_course"),
                showCtaArrow = true,
                coverUrl = featuredCourse.coverUrl,
                levelBadge = levelText,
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
                signalLabel = str("learner.home.tag_exam"),
                metaLabel = s.format("learner.home.exam_pass_line", featuredExam.passLine),
                subtitle = s.format(
                    "learner.home.exam_summary_meta",
                    featuredExam.questionCount,
                    featuredExam.durationMinutes,
                    featuredExam.totalScore,
                ),
                bottomMeta = "",
                ctaLabel = str("learner.home.exam_view_detail"),
                coverUrl = state.featuredExamCoverUrl,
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

        if (state.discoveryFeed.isNotEmpty()) {
            LearnerSectionHead(title = str("learner.disc.more_title"))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "all" to "learner.disc.filter_all",
                    "course" to "learner.disc.filter_course",
                    "exam" to "learner.disc.filter_exam",
                ).forEach { (key, labelKey) ->
                    LearnerFilterPill(
                        text = str(labelKey),
                        active = feedFilter == key,
                        small = true,
                        onClick = { feedFilter = key },
                    )
                }
            }
            val visibleFeed = remember(state.discoveryFeed, feedFilter) {
                if (feedFilter == "all") state.discoveryFeed else state.discoveryFeed.filter { it.kind == feedFilter }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                visibleFeed.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { item ->
                            DiscoveryFeedGridCard(
                                item = item,
                                signedIn = state.signedIn,
                                nav = nav,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) Box(Modifier.weight(1f))
                    }
                }
            }
        } else {
            LearnerSectionHead(title = str("learner.home.feed_title"))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val second = state.secondaryCourse
                if (second != null) {
                    FigmaCompactFeedCard(
                        title = second.title[s.lang].ifBlank { second.title[explainLang] }.ifBlank { second.id },
                        signalLabel = str("learner.home.signal_new"),
                        footerMeta = str("learner.home.meta_protected"),
                        coverUrl = second.coverUrl,
                        badgeLabel = second.levelLabel ?: second.level.takeIf { it > 0 }?.let { "HSK $it" },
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
                        onClick = { nav.go(Route.SpeakingHubRoute("market-fruits")) },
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
}

@Composable
private fun DiscoveryFeedGridCard(
    item: DiscoveryItemDto,
    signedIn: Boolean,
    nav: Navigator,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    val isExam = item.kind == "exam"
    val completed = item.band >= 2 || item.userState.status == "completed"
    val signal = when {
        completed -> str("learner.disc.badge_done")
        item.highlight == "new_release" -> str("learner.disc.badge_new")
        item.highlight == "hot" || item.metadata.heatTier != null -> str("learner.disc.badge_hot")
        isExam -> str("learner.home.tag_exam")
        else -> str("learner.home.tag_course")
    }
    val footer = if (isExam) {
        val qCount = item.metadata.questionCount ?: 20
        val mins = ((item.metadata.totalDurationSeconds ?: 1800) + 59) / 60
        s.format("learner.disc.exam_meta", qCount, mins)
    } else {
        val count = item.metadata.lessonCount ?: item.userState.totalLessons ?: 2
        s.format("learner.home.lessons_count", count)
    }
    FigmaCompactFeedCard(
        title = item.title,
        signalLabel = signal,
        footerMeta = footer,
        coverUrl = item.coverUrl,
        badgeLabel = formatDiscoveryLevelBadge(item.metadata.level),
        coverArt = if (isExam) LearnerCoverArt.ExamStudio else coverArtForCourse(item.id, 1, ""),
        isExam = isExam,
        onClick = {
            if (isExam) {
                if (signedIn) nav.go(Route.OnlineExamRoute(item.id)) else nav.go(Route.ExamDetailRoute(item.id))
            } else {
                nav.go(Route.CourseRoute(item.id))
            }
        },
        modifier = modifier,
    )
}

private fun formatDiscoveryLevelBadge(raw: String?): String? {
    val clean = raw?.trim()?.removePrefix("level:")?.uppercase()?.takeIf { it.isNotEmpty() } ?: return null
    if (clean == "L0") return "L0"
    if (clean.startsWith("HSK30-")) return "HSK ${clean.removePrefix("HSK30-")}"
    if (clean.length == 2 && clean[0] == 'L' && clean[1].isDigit()) return "HSK ${clean[1]}"
    return clean
}
