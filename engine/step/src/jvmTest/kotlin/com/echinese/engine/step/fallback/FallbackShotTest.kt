package com.echinese.engine.step.fallback

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.components.basic.LinearBar
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.content.Step
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepMode
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/** E-08 截图：fallback_step，未知步骤在学习模式下的降级卡片。 */
@OptIn(ExperimentalTestApi::class)
class FallbackShotTest {
    @Test
    fun fallbackStep() {
        // 把 Skiko 的缓存放到模块 build/ 下，避免依赖用户目录（CI 沙箱可能不可写）。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(FallbackStrings))) {
                        FallbackPreview()
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/fallback_step.png")
        }
    }
}

@Composable
private fun FallbackPreview() {
    val t = LocalTokens.current
    // 与真实链路一致：空的注册表 → 未知类型 → 学习模式下允许跳过。
    val outcome = FallbackPolicy.forStep(
        step = Step(id = "e08-unknown", type = "drag_classify"),
        catalog = StepCatalog(steps = emptyList(), stems = emptyList(), options = emptyList()),
        mode = StepMode.Learn,
    )
    Box(Modifier.fillMaxSize().background(t.colors.bg)) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(start = t.spacing.sm, end = t.spacing.lg, top = t.spacing.xs, bottom = t.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(EIcons.X, contentDescription = "Tutup", onClick = {})
                LinearBar(progress = 0.35f, modifier = Modifier.weight(1f).padding(horizontal = t.spacing.sm))
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = t.spacing.page),
                verticalArrangement = Arrangement.Center,
            ) {
                FallbackStepCard(outcome = outcome, onSkip = {})
            }
            Spacer(Modifier.height(t.spacing.xxl))
        }
    }
}
