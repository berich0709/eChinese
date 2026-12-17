package com.echinese.feature.learn.lessonpage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.api.LessonResume
import com.echinese.core.data.api.LessonResumeStore
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.feature.learn.catalog.catalogRepositories
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * 12-18 真机回归 ③ 截图 course_lesson_resume：已学完的第 4 课《在饭馆》留有一个整课断点（第 5 题），
 * 详情页主按钮「从第 5 题继续」、次按钮「从头再上一遍」，不再只有「从头再上一遍」。
 */
@OptIn(ExperimentalTestApi::class)
class CourseLessonResumeShotTest {
    private object SilentNavigator : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    private class FixedResume(private val lessonId: String, private val stepIndex: Int) : LessonResumeStore {
        override suspend fun save(lessonId: String, stepIndex: Int, statsJson: String) = Unit
        override suspend fun load(lessonId: String): LessonResume? =
            LessonResume(lessonId, stepIndex, "{}").takeIf { lessonId == this.lessonId }

        override suspend fun clear(lessonId: String) = Unit
    }

    @Test
    fun courseLessonResume() {
        System.setProperty("skiko.data.path", "build/skiko")
        val repos = catalogRepositories(
            progress = listOf(
                LessonProgress(
                    lessonId = "L-3-04",
                    sectionsDone = SectionKind.ALL,
                    stars = 3,
                    state = LessonStatus.DONE,
                ),
            ),
        ).copy(resume = FixedResume(PlayIds.lesson("L-3-04"), stepIndex = 4))
        val strings = Strings(Langs.ID, listOf(LessonPageStrings, DesignStrings))
        val resumeLabel = strings.format("learn.lessonpage.resume", 5).uppercase()
        val replayLabel = strings["learn.lessonpage.replay"]
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            val entry = remember(repos) { CourseLessonEntry(repos) }
                            entry.Content(Route.CourseLessonRoute("hsk3", "L-3-04"), SilentNavigator)
                        }
                    }
                }
            }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText(replayLabel, substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue(
                onAllNodesWithText(resumeLabel, substring = true).fetchSemanticsNodes().isNotEmpty(),
                "有断点时主按钮显示从第 5 题继续",
            )
            onRoot().captureRoboImage("build/outputs/roborazzi/course_lesson_resume.png")
        }
    }
}
