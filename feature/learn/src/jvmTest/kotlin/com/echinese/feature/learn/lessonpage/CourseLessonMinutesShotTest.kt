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
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.course.SectionOutline
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.feature.learn.catalog.catalogOutline
import com.echinese.feature.learn.catalog.catalogRepositories
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * B-6 截图 course_lesson_minutes：课页每个环节一行「N 题 · 约 M 分钟」。
 * 第 4 课《在饭馆》五个环节：课文 1 题 4 分钟、生词 7 题（内容没给 estMinutes，按题数估 7 分钟）、
 * 语法 3 题 5 分钟、练习 5 题 5 分钟、小测 4 题 4 分钟。
 */
@OptIn(ExperimentalTestApi::class)
class CourseLessonMinutesShotTest {
    private object SilentNavigator : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    private fun minutesOutline() = catalogOutline.copy(
        units = catalogOutline.units.map { unit ->
            unit.copy(
                lessons = unit.lessons.map { lesson ->
                    if (lesson.id != "L-3-04") {
                        lesson
                    } else {
                        lesson.copy(
                            sections = listOf(
                                SectionOutline(SectionKind.DIALOGUE, itemCount = 1, estMinutes = 4),
                                // 故意不给 estMinutes：课页按题数估成 7 分钟。
                                SectionOutline(SectionKind.WORDS, itemCount = 7, estMinutes = 0),
                                SectionOutline(SectionKind.GRAMMAR, itemCount = 3, estMinutes = 5),
                                SectionOutline(SectionKind.PRACTICE, itemCount = 5, estMinutes = 5),
                                SectionOutline(SectionKind.QUIZ, itemCount = 4, estMinutes = 4),
                            ),
                        )
                    }
                },
            )
        },
    )

    @Test
    fun courseLessonMinutes() {
        System.setProperty("skiko.data.path", "build/skiko")
        val repos = catalogRepositories(outline = minutesOutline())
        val strings = Strings(Langs.ID, listOf(LessonPageStrings, DesignStrings))
        val estimated = strings.format("learn.lessonpage.items_minutes", 7, 7)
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
                onAllNodesWithText(estimated).fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue(
                onAllNodesWithText(strings.format("learn.lessonpage.items_minutes", 1, 4))
                    .fetchSemanticsNodes().isNotEmpty(),
                "内容给了 estMinutes 的环节用内容里的分钟",
            )
            onRoot().captureRoboImage("build/outputs/roborazzi/course_lesson_minutes.png")
        }
    }
}
