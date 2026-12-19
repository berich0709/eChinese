package com.echinese.feature.learn.study

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.api.LessonResume
import com.echinese.core.data.api.LessonResumeStore
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.designsystem.tokens.Tokens
import com.echinese.core.model.Langs
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.FakeClock
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * XLG-CS-6 ⑦ 截图（五张）：
 * - 正在学 / 单元学完 / 整门学完（porcelain 皮肤）
 * - paper 皮肤正在学
 * - 职场目的无课程（回退考级路线 + 换学习目的）
 */
@OptIn(ExperimentalTestApi::class)
class StudyRouteShotTest {
    private object SilentNavigator : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    private val strings = Strings(Langs.ID, listOf(StudyStrings, DesignStrings))

    private fun continuedResume(): LessonResumeStore = object : LessonResumeStore {
        override suspend fun save(lessonId: String, stepIndex: Int, statsJson: String) = Unit
        override suspend fun load(lessonId: String): LessonResume? =
            LessonResume(lessonId, 1, "{}").takeIf { lessonId == PlayIds.lesson("ls_h1l4") }
        override suspend fun clear(lessonId: String) = Unit
    }

    private fun shot(
        name: String,
        expected: String,
        repositories: Repositories,
        tokens: Tokens = Skins.default,
        scrollTo: String? = null,
    ) {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(tokens = tokens, strings = strings) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            val tab = remember(repositories) {
                                StudyTab(repositories, FakeClock())
                            }
                            tab.Root(SilentNavigator)
                        }
                    }
                }
            }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText(expected).fetchSemanticsNodes().isNotEmpty()
            }
            if (scrollTo != null) {
                onAllNodes(hasScrollAction())[0].performScrollToNode(hasText(scrollTo))
                waitForIdle()
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun studyRouteLearning() {
        shot(
            name = "study_route_learning",
            expected = strings["learn.study.bubble.continue"].uppercase(),
            repositories = studyRepositories(goal = testExamGoal, resume = continuedResume()),
            scrollTo = strings["learn.study.bubble.continue"].uppercase(),
        )
    }

    @Test
    fun studyRouteUnitDone() {
        shot(
            name = "study_route_unit_done",
            expected = strings["learn.study.bubble.start"].uppercase(),
            repositories = studyRepositories(goal = testExamGoal, progress = unitDoneProgress),
            scrollTo = strings["learn.study.bubble.start"].uppercase(),
        )
    }

    @Test
    fun studyRouteCourseDone() {
        shot(
            name = "study_route_course_done",
            expected = strings["learn.study.done.seal"],
            repositories = studyRepositories(goal = testExamGoal, progress = allDoneProgress),
        )
    }

    @Test
    fun studyRouteLearningPaper() {
        shot(
            name = "study_route_learning_paper",
            expected = strings["learn.study.bubble.continue"].uppercase(),
            repositories = studyRepositories(goal = testExamGoal, resume = continuedResume()),
            tokens = Skins.paper,
            scrollTo = strings["learn.study.bubble.continue"].uppercase(),
        )
    }

    @Test
    fun studyRouteNoCourseWork() {
        shot(
            name = "study_route_no_course_work",
            expected = strings.format(
                "learn.study.purpose.fallback",
                strings["learn.study.purpose.work"],
            ),
            repositories = studyRepositories(goal = testWorkGoal),
        )
    }
}
