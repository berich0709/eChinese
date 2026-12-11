package com.echinese.feature.learn.lesson

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs
import kotlin.test.Test

/**
 * PF-3 ⑤⑥：课程页骨架上的写字动画只在「等到 400ms 还没到」时出现。
 * 用 Compose 测试的虚拟时钟推进加载时间。
 */
@OptIn(ExperimentalTestApi::class)
class CourseLoadingRevealTest {
    @Test
    fun `四百毫秒内到达时不显示写字`() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        var loaded by mutableStateOf(false)
        mainClock.autoAdvance = false
        setContent {
            ETheme(
                strings = Strings(Langs.ID, listOf(DesignStrings)),
                motion = MotionLevel.Full,
            ) {
                PhoneFrame {
                    CourseLoadingReveal(
                        loaded = loaded,
                        skeleton = { Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) },
                        content = { Box(Modifier.fillMaxSize()) },
                    )
                }
            }
        }

        mainClock.advanceTimeBy(350)
        loaded = true
        mainClock.advanceTimeBy(1_000)
        onNodeWithTag(LessonLoadingInkTag).assertDoesNotExist()
    }

    @Test
    fun `超过四百毫秒还没到达才显示写字`() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        mainClock.autoAdvance = false
        setContent {
            ETheme(
                strings = Strings(Langs.ID, listOf(DesignStrings)),
                motion = MotionLevel.Full,
            ) {
                PhoneFrame {
                    CourseLoadingReveal(
                        loaded = false,
                        skeleton = { Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) },
                        content = { Box(Modifier.fillMaxSize()) },
                    )
                }
            }
        }

        mainClock.advanceTimeBy(500)
        onNodeWithTag(LessonLoadingInkTag).assertExists()
    }
}
