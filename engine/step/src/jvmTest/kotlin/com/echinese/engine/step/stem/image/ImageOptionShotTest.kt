package com.echinese.engine.step.stem.image

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.kit.OptionCard
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test

/**
 * T-03 截图：4 个图片选项的 2×2 网格（与原型 #s-l-image 的 .opts / .img-opt 一致）。
 * 引擎:step 不依赖 interactions:objective，所以直接按 single_choice 的网格参数排 [ImageOption]。
 */
@OptIn(ExperimentalTestApi::class)
class ImageOptionShotTest {
    @Test
    fun option_image_grid() {
        // 把 Skiko 的缓存放到模块 build/ 下，避免依赖用户目录（CI 沙箱可能不可写）。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings(Langs.ID, listOf(ImageStrings))) {
                        ShotPage()
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/option_image_grid.png")
        }
    }
}

@Composable
private fun ShotPage() {
    val t = LocalTokens.current
    val host = remember { ShotHost() }
    val options = remember { imageOptions() }
    Box(Modifier.fillMaxSize().background(t.colors.bg)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 120.dp),
            verticalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            options.chunked(2).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
                ) {
                    row.forEach { option ->
                        OptionCard(OptionVisual.Normal, Modifier.weight(1f), onClick = {}) {
                            Box(
                                modifier = Modifier.fillMaxWidth()
                                    .padding(vertical = t.spacing.lg, horizontal = t.spacing.sm),
                                contentAlignment = Alignment.Center,
                            ) {
                                ImageOption.Render(option, OptionVisual.Normal, host)
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** 与 core/model/src/commonTest/resources/steps/single_choice_image.json 的选项同构。 */
private fun imageOptions(): List<JsonObject> = listOf(
    "a" to "rice",
    "b" to "tea",
    "c" to "noodle",
    "d" to "coffee",
).map { (id, name) ->
    buildJsonObject {
        put("id", id)
        put("render", "image")
        put(
            "image",
            buildJsonObject { put("url", "media/img/$name.webp") },
        )
    }
}

private class ShotHost : StepHost {
    override val mode = StepMode.Learn
    override val explainLang = Langs.ID
    override val motion = MotionLevel.Off
    override val audio = FakeAudioPlayer()
    override val recorder = FakeRecorder()

    override fun onResponse(response: Any?) {}
    override fun requestSubmit() {}
}
