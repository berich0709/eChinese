package com.echinese.feature.learn.study

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import com.echinese.core.data.cms.CmsPlacement
import com.echinese.core.data.cms.CmsPlacementAction
import com.echinese.core.designsystem.components.learner.FigmaDynamicStrategyHero
import com.echinese.core.designsystem.components.learner.FigmaHeroSlide
import com.echinese.core.designsystem.components.learner.LearnerCoverArt
import com.echinese.core.designsystem.components.learner.LearnerRadiusSm
import com.echinese.core.designsystem.components.learner.coverArtForCourse
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LearnerThemeFamily
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

/**
 * Figma `M-H1-Editorial` / `M-H1-Pop` 动态策略舞台：
 * 集成「继续课 / 微复习 / 错题 / AI 开口」与后端 CMS `home_notice` 运营专题帧。
 */
@Composable
internal fun HomeHeroSpotlight(
    hero: PrimaryCourseHeroUi?,
    reviewDueCount: Int = 0,
    activeMistakeCount: Int = 0,
    signedIn: Boolean = false,
    primaryGoal: String = "self",
    daysUntilExam: Int? = null,
    dailyGoalMet: Boolean = false,
    latestExamFailed: Boolean = false,
    cmsNotices: List<CmsPlacement> = emptyList(),
    nav: Navigator,
) {
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current

    val primarySlide = if (hero != null) {
        val courseTitle = hero.course.title[explainLang].ifBlank { hero.course.id }
        val lessonTitle = hero.targetLessonTitle[explainLang].ifBlank { courseTitle }
        val unitTitle = hero.targetUnitTitle[explainLang]
        val ctaLabel = when {
            hero.returningAfter7Days -> str("learner.home.warm_up_action")
            hero.completedCount > 0 || hero.inProgressLesson -> str("learner.home.continue_lesson")
            else -> str("learner.home.start_lesson")
        }
        FigmaHeroSlide(
            id = "resume_lesson",
            tabLabel = str("learner.home.slide_lesson"),
            eyebrow = if (hero.returningAfter7Days) str("learner.home.warm_up_badge") else courseTitle,
            title = if (hero.returningAfter7Days) str("learner.home.warm_up_title") else lessonTitle,
            subtitle = if (hero.returningAfter7Days) str("learner.home.warm_up_subtitle") else unitTitle,
            primaryLabel = ctaLabel,
            onPrimary = {
                val targetId = hero.targetLessonId
                if (!targetId.isNullOrBlank()) {
                    nav.go(Route.LessonRoute(hero.course.id, PlayIds.NODE, PlayIds.lesson(targetId)))
                } else {
                    nav.go(Route.CourseRoute(hero.course.id))
                }
            },
            secondaryLabel = str("learner.home.open_course"),
            onSecondary = { nav.go(Route.CourseRoute(hero.course.id)) },
            coverArt = coverArtForCourse(hero.course.id, hero.course.level, hero.course.track),
            metaLine = s.format("learner.home.progress_summary", hero.completedCount, hero.totalLessons),
        )
    } else {
        FigmaHeroSlide(
            id = "guest_demo",
            tabLabel = str("learner.home.slide_lesson"),
            eyebrow = str("learner.home.guest_demo_badge"),
            title = str("learner.home.guest_demo_title"),
            subtitle = str("learner.home.guest_demo_subtitle"),
            primaryLabel = str("learner.home.guest_demo_action"),
            onPrimary = { nav.go(Route.DemoLessonRoute) },
            secondaryLabel = str("learner.home.choose_goal_action"),
            onSecondary = { nav.go(Route.OnboardingRoute) },
            coverArt = LearnerCoverArt.CourtyardStudy,
        )
    }

    val dueDisplay = if (signedIn || reviewDueCount > 0) reviewDueCount else 6
    val cmsSlide = cmsNotices.firstOrNull { it.title.isNotBlank() }?.let { notice ->
        FigmaHeroSlide(
            id = "cms:${notice.id}",
            tabLabel = notice.badge?.takeIf { it.isNotBlank() } ?: str("learner.home.slide_cms"),
            eyebrow = notice.badge?.takeIf { it.isNotBlank() } ?: str("learner.home.slide_cms"),
            title = notice.title,
            subtitle = notice.subtitle.orEmpty(),
            primaryLabel = notice.ctaLabel?.takeIf { it.isNotBlank() } ?: str("learner.home.cms_cta"),
            onPrimary = { handleCmsPlacementNav(notice.action, signedIn, nav) },
            coverArt = LearnerCoverArt.MarketWarm,
        )
    }

    val reviewSlide = if (!signedIn || reviewDueCount > 0) {
        FigmaHeroSlide(
            id = "micro_review",
            tabLabel = str("learner.home.slide_review"),
            eyebrow = str("learner.home.review_badge"),
            title = s.format("learner.home.review_title", dueDisplay),
            subtitle = str("learner.home.review_subtitle"),
            primaryLabel = str("learner.home.review_action"),
            onPrimary = { nav.go(Route.MicroReviewRoute) },
            secondaryLabel = str("learner.vocab.title"),
            onSecondary = { nav.go(Route.VocabBookRoute) },
            coverArt = LearnerCoverArt.CourtyardStudy,
        )
    } else {
        null
    }

    val mistakesSlide = if (!signedIn || activeMistakeCount > 0 || latestExamFailed) {
        val eyebrow = if (daysUntilExam != null && daysUntilExam in 0..14) {
            s.format("learner.home.exam_countdown_pill", daysUntilExam) + " · " + str("learner.home.mistakes_badge")
        } else {
            str("learner.home.mistakes_badge")
        }
        FigmaHeroSlide(
            id = "mistakes",
            tabLabel = str("learner.home.slide_mistakes"),
            eyebrow = eyebrow,
            title = str("learner.home.mistakes_title").trim(),
            subtitle = str("learner.home.mistakes_subtitle"),
            primaryLabel = str("learner.home.mistakes_cta"),
            onPrimary = { nav.go(Route.MistakesRoute()) },
            coverArt = LearnerCoverArt.ExamStudio,
        )
    } else {
        null
    }

    val speakingSlide = FigmaHeroSlide(
        id = "ai_speaking",
        tabLabel = str("learner.home.slide_speaking"),
        eyebrow = str("learner.home.speaking_badge"),
        title = str("learner.home.speaking_title"),
        subtitle = str("learner.home.speaking_subtitle"),
        primaryLabel = str("learner.home.speaking_cta"),
        onPrimary = { nav.go(Route.SpeakingHubRoute("coffee")) },
        coverArt = LearnerCoverArt.MarketWarm,
    )

    // 100% 对齐 Staging Web HomePage 首屏策略提升优先级：
    // 1) 停学 ≥7 天回归热身优先（andi）；
    // 2) 备考目标 ≤14 天且有错题/模考未过（budi）→ 优先推错题突击；
    // 3) 到期复习 ≥10 词（maya）或今日目标已完成且有到期词（rizky）→ 优先推微复习；
    // 4) 其余按主修续课/起步（sari / dewi / linh / nina / kevin / putri）。
    val promotedFirst: FigmaHeroSlide? = when {
        hero?.returningAfter7Days == true -> primarySlide
        primaryGoal == "exam" && signedIn && mistakesSlide != null && daysUntilExam != null && daysUntilExam in 0..14 ->
            mistakesSlide
        signedIn && reviewSlide != null && reviewDueCount > 0 && (reviewDueCount >= 10 || dailyGoalMet) ->
            reviewSlide
        else -> null
    }

    val slides = buildList {
        val seen = HashSet<String>()
        fun push(slide: FigmaHeroSlide?) {
            if (slide != null && seen.add(slide.id)) add(slide)
        }
        push(promotedFirst)
        push(primarySlide)
        push(cmsSlide)
        if (primaryGoal == "exam") {
            push(mistakesSlide)
            push(reviewSlide)
        } else {
            push(reviewSlide)
            push(mistakesSlide)
        }
        push(speakingSlide)
    }

    FigmaDynamicStrategyHero(
        slides = slides,
        footerContent = if (hero != null) {
            {
                val b = LocalTokens.current.bento
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (hero.lessonPills.isNotEmpty()) {
                        EText(
                            text = str("learner.home.lesson_strip"),
                            style = TextStyles.Small.copy(fontSize = 11.sp),
                            color = b.heroMuted,
                            maxLines = 1,
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            hero.lessonPills.forEach { pill ->
                                HeroLessonPillButton(
                                    pill = pill,
                                    onClick = {
                                        nav.go(
                                            Route.LessonRoute(
                                                hero.course.id,
                                                PlayIds.NODE,
                                                PlayIds.lesson(pill.lessonId),
                                            ),
                                        )
                                    },
                                )
                            }
                        }
                    } else {
                        Box(Modifier.weight(1f))
                    }
                    EText(
                        text = str("learner.home.switch_course"),
                        modifier = Modifier
                            .clickable(role = Role.Button) { nav.switchTab("courses") }
                            .padding(vertical = 4.dp),
                        style = TextStyles.Small.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                        color = b.heroText,
                        maxLines = 1,
                    )
                }
            }
        } else {
            null
        },
    )
}

internal fun handleCmsPlacementNav(action: CmsPlacementAction?, signedIn: Boolean, nav: Navigator) {
    when (action?.type) {
        CmsPlacementAction.TYPE_COURSE -> action.courseId?.takeIf { it.isNotBlank() }?.let {
            nav.go(Route.CourseRoute(it))
        } ?: nav.switchTab("courses")
        CmsPlacementAction.TYPE_EXAM -> action.examId?.takeIf { it.isNotBlank() }?.let { examId ->
            if (signedIn) nav.go(Route.OnlineExamRoute(examId)) else nav.go(Route.ExamDetailRoute(examId))
        } ?: nav.switchTab("exam")
        CmsPlacementAction.TYPE_PAGE -> action.slug?.takeIf { it.isNotBlank() }?.let {
            nav.go(Route.StaticPageRoute(it))
        }
        else -> nav.switchTab("courses")
    }
}

@Composable
private fun HeroLessonPillButton(pill: HeroLessonPillUi, onClick: () -> Unit) {
    val t = LocalTokens.current
    val c = t.colors
    val b = t.bento
    val isPop = t.family == LearnerThemeFamily.PopBento
    val shape = RoundedCornerShape(LearnerRadiusSm)
    val source = remember { MutableInteractionSource() }
    val (bg, borderColor, fg) = when (pill.state) {
        HeroPillState.Current -> Triple(b.heroCtaBg, b.heroCtaLip, b.heroCtaFg)
        HeroPillState.Completed -> if (isPop) {
            Triple(c.card.copy(alpha = 0.85f), b.heroBorder, b.heroText)
        } else {
            Triple(c.onBrand.copy(alpha = 0.22f), c.onBrand.copy(alpha = 0.30f), b.heroText)
        }
        HeroPillState.Todo -> if (isPop) {
            Triple(c.card.copy(alpha = 0.55f), b.heroBorder.copy(alpha = 0.6f), b.heroMuted)
        } else {
            Triple(c.onBrand.copy(alpha = 0.10f), c.onBrand.copy(alpha = 0.18f), b.heroMuted)
        }
    }
    val label = if (pill.state == HeroPillState.Completed) {
        pill.index.toString() + str("learner.home.check_mark")
    } else {
        pill.index.toString()
    }
    Box(
        modifier = Modifier
            .pressable(source)
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, borderColor, shape)
            .defaultMinSize(minWidth = 36.dp, minHeight = 28.dp)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        EText(
            text = label,
            style = TextStyles.Small.copy(
                fontSize = 11.sp,
                fontWeight = if (pill.state == HeroPillState.Current) FontWeight.Bold else FontWeight.SemiBold,
            ),
            color = fg,
            maxLines = 1,
        )
    }
}
