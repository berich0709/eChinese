package com.echinese.core.designsystem.components.seal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.Langs
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * XLG-CS-2 印章截图：课成（Pass 方章）、通过（Pass 圆章）、未通过（Fail 圆章），
 * 每种在 porcelain（鎏金翠玉）与 paper（金石拓印）两套皮肤各一张（共 6 张）。
 * 印章文案只是截图用的 Mock 内容，真实业务页由各板块传入本地化文案。
 */
@OptIn(ExperimentalTestApi::class)
class SealShotTest {

    @Test fun lessonDonePorcelain() = shot("seal_lesson_done_porcelain", "porcelain", "课成", SealShape.Square, SealTone.Pass)
    @Test fun lessonDonePaper() = shot("seal_lesson_done_paper", "paper", "课成", SealShape.Square, SealTone.Pass)
    @Test fun passPorcelain() = shot("seal_pass_porcelain", "porcelain", "通过", SealShape.Round, SealTone.Pass)
    @Test fun passPaper() = shot("seal_pass_paper", "paper", "通过", SealShape.Round, SealTone.Pass)
    @Test fun failPorcelain() = shot("seal_fail_porcelain", "porcelain", "未通过", SealShape.Round, SealTone.Fail)
    @Test fun failPaper() = shot("seal_fail_paper", "paper", "未通过", SealShape.Round, SealTone.Fail)

    private fun shot(name: String, skin: String, text: String, shape: SealShape, tone: SealTone) =
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        tokens = Skins.byId(skin),
                        strings = Strings(Langs.ID, listOf(DesignStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        SealShotPage(text = text, shape = shape, tone = tone)
                    }
                }
            }
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
}

@Composable
private fun SealShotPage(text: String, shape: SealShape, tone: SealTone) {
    val t = LocalTokens.current
    Box(
        Modifier.fillMaxSize().background(t.colors.bg),
        contentAlignment = Alignment.Center,
    ) {
        Seal(text = text, shape = shape, tone = tone, size = 96.dp)
    }
}
