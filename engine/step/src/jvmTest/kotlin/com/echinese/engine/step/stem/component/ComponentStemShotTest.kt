package com.echinese.engine.step.stem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs
import com.echinese.core.model.content.StemBlock
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/** T-05 截图：部件题干（原型 #s-l-parts 的 .part-stem）。 */
@OptIn(ExperimentalTestApi::class)
class ComponentStemShotTest {
    @Test
    fun stemComponent() {
        // 把 Skiko 的缓存放到模块 build/ 下，避免依赖用户目录（CI 沙箱可能不可写）。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme {
                        ShotPage()
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/stem_component.png")
        }
    }
}

@Composable
private fun ShotPage() {
    val t = LocalTokens.current
    val block = StemBlock(
        type = "component",
        data = ComponentStemFixtures.objectOf(ComponentStemFixtures.SAMPLE_JSON),
    )
    Box(Modifier.fillMaxSize().background(t.colors.bg)) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = t.spacing.page, vertical = 120.dp),
        ) {
            ComponentStem.Render(block, ShotHost)
        }
    }
}

private object ShotHost : StepHost {
    override val mode = StepMode.Learn
    override val explainLang = Langs.ID
    override val motion = MotionLevel.Off
    override val audio = FakeAudioPlayer()
    override val recorder = FakeRecorder()
    override fun onResponse(response: Any?) {}
    override fun requestSubmit() {}
}
