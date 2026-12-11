package com.echinese.core.designsystem.components.hanzi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * PF-3 ⑥ 截图：写字动画的四个时刻中的三个（第 4 笔、写完整字、Reduced 静态）。
 * 用测试时钟推进到指定虚拟时间后截图；页面文案只是截图用的提示语，真实页面由业务模块传入。
 */
@OptIn(ExperimentalTestApi::class)
class InkWritingShotTest {
    private fun shot(name: String, motion: MotionLevel, atMillis: Long) =
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            // 写字动画随组合立即开始，必须在 setContent 前关掉自动推进，否则截图时已经写完。
            mainClock.autoAdvance = false
            setContent {
                PhoneFrame {
                    ETheme(
                        strings = Strings(Langs.ID, listOf(DesignStrings)),
                        motion = motion,
                    ) {
                        val t = LocalTokens.current
                        Box(
                            Modifier.fillMaxSize().background(t.colors.bg),
                            contentAlignment = Alignment.Center,
                        ) {
                            InkWritingLoader(caption = LocalStrings.current["ds.loading.preparing"])
                        }
                    }
                }
            }
            mainClock.advanceTimeBy(atMillis)
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }

    @Test
    fun fourthStroke() = shot("ink_writing_stroke4", MotionLevel.Full, 650)

    @Test
    fun completeCharacter() = shot("ink_writing_complete", MotionLevel.Full, 1_500)

    @Test
    fun reducedStatic() = shot("ink_writing_reduced", MotionLevel.Reduced, 150)
}
