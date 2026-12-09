package com.echinese.engine.lesson.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.lesson.LessonStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * CT-1 ⑪ 截图 lesson_section_backend：后端课程的环节 kind 是 se_ id，
 * 播放页的环节标签行与「环节 k / n」用大纲标题（学一学 / 练一练），不显示 se_ id。
 */
@OptIn(ExperimentalTestApi::class)
class LessonSectionLabelsShotTest {
    @Test
    fun lessonSectionBackend() {
        System.setProperty("skiko.data.path", "build/skiko")
        val sections = listOf("se_h1l1s1000000", "se_h1l1s2000000")
        val labels = mapOf(
            "se_h1l1s1000000" to "学一学",
            "se_h1l1s2000000" to "练一练",
        )
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        strings = Strings("id", listOf(LessonStrings, DesignStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        Column(
                            Modifier.fillMaxSize().background(LocalTokens.current.colors.bg),
                        ) {
                            CompositionLocalProvider(LocalLessonSectionLabels provides labels) {
                                LessonSectionStrip(sectionChips(sections, sections.first()))
                                SectionStartLine(SectionLine(sections.first(), SectionPosition(1, sections.size)))
                            }
                        }
                    }
                }
            }
            onNodeWithText("学一学").assertExists()
            onNodeWithText("Bagian 1 / 2 · 学一学").assertExists()
            onRoot().captureRoboImage("build/outputs/roborazzi/lesson_section_backend.png")
        }
    }
}
