package com.echinese.feature.learn.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.Course
import com.echinese.core.model.learning.ProgressSnapshot
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/** L-01 截图：learn_hud（有数据）、learn_hud_loading（course / progress 为 null 的骨架态）。 */
@OptIn(ExperimentalTestApi::class)
class LearnHudShotTest {
    private val course = Course(
        id = "hsk2",
        subjectId = "hsk",
        kind = "main",
        layout = "path",
        title = LocalizedText.of(Langs.ID to "HSK 2", Langs.EN to "HSK 2", Langs.ZH to "HSK 2"),
        level = "HSK 2",
    )

    private val progress = ProgressSnapshot(
        courseId = "hsk2",
        xpTotal = 1280,
        xpToday = 340,
        streakDays = 12,
        dailyGoalMinutes = 10,
        minutesToday = 6,
        reviewDue = 14,
    )

    private fun shot(name: String, course: Course?, progress: ProgressSnapshot?) =
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(tokens = Skins.byId("jade"), strings = Strings(Langs.ID, listOf(DesignStrings, HudStrings))) {
                        Column(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            LearnHud(course, progress, onCourseClick = {})
                        }
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }

    @Test
    fun learnHud() = shot("learn_hud", course, progress)

    @Test
    fun learnHudLoading() = shot("learn_hud_loading", null, null)
}
