package com.echinese.feature.learn.lessonpage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.course.SectionOutline
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * CT-1 ⑪ 截图 course_lesson_backend_sections：后端课程的环节 kind 是 se_ id，
 * 课页按本课实际的两个环节显示，标签用大纲里的环节标题（不显示 se_ id、不补固定五个空行）。
 */
@OptIn(ExperimentalTestApi::class)
class CourseLessonBackendShotTest {
    private fun text(value: String) = LocalizedText.of(Langs.ID to value, Langs.EN to value, Langs.ZH to value)

    private val lesson = LessonOutline(
        id = "L-3-04",
        order = 4,
        title = text("在饭馆"),
        scene = text("在饭馆点菜。"),
        estMinutes = 12,
        sections = listOf(
            SectionOutline(kind = "se_h1l1s1000000", summary = text("学一学"), itemCount = 4, estMinutes = 8),
            SectionOutline(kind = "se_h1l1s2000000", summary = text("练一练"), itemCount = 2, estMinutes = 4),
        ),
    )

    @Test
    fun courseLessonBackendSections() {
        System.setProperty("skiko.data.path", "build/skiko")
        val strings = Strings(Langs.ID, listOf(LessonPageStrings, DesignStrings))
        val state = courseLessonState(
            lesson = lesson,
            progress = LessonProgress(
                lessonId = lesson.id,
                sectionsDone = listOf("se_h1l1s1000000"),
                state = LessonStatus.IN_PROGRESS,
            ),
            states = emptyMap(),
            points = emptyList(),
        )
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            CourseLessonScreen(
                                state = state,
                                onBack = {},
                                onSection = {},
                                onPrimary = {},
                                onSecondary = {},
                                onPoint = {},
                            )
                        }
                    }
                }
            }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText("练一练", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/course_lesson_backend_sections.png")
        }
    }
}
