package com.echinese.core.designsystem.components.hanzi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.syllabus.StrokeShape
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * Z-09 截图：字详情笔顺卡（Motion Off：点「播放」直接显示全部笔画）。
 * 笔画数据是演示数据里「口」的 3 笔（竖 → 横折 → 横），与 points-hsk3.json / L-3-04 同构。
 */
@OptIn(ExperimentalTestApi::class)
class StrokeOrderShotTest {
    @Test
    fun strokeOrder() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(
                    tokens = Skins.byId("jade"),
                    strings = Strings("id", listOf(DesignStrings)),
                    motion = MotionLevel.Off,
                ) {
                    val t = LocalTokens.current
                    Column(
                        Modifier
                            .fillMaxSize()
                            .background(t.colors.bg)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = t.spacing.page, vertical = t.spacing.lg),
                    ) {
                        EText("Z-09 · Urutan goresan", style = TextStyles.H2, color = t.colors.ink)
                        StrokeOrderView(
                            strokes = sampleStrokes(),
                            playLabel = "Putar urutan goresan",
                            modifier = Modifier
                                .padding(top = t.spacing.md)
                                .fillMaxWidth(),
                        )
                    }
                }
            }
        }
        // Motion Off：点播放立即到终态，截图里是全部 3 笔上色后的字。
        onNodeWithTag(StrokeOrderPlayTag).performClick()
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/stroke_order.png")
    }
}

/** 演示数据「口」：竖、横折、横（0–100 田字格坐标）。 */
private fun sampleStrokes(): List<StrokeShape> = listOf(
    StrokeShape(
        name = "竖",
        path = "M28 22V82",
        median = listOf(listOf(28f, 22f), listOf(28f, 52f), listOf(28f, 82f)),
    ),
    StrokeShape(
        name = "横折",
        path = "M28 22H76V82",
        median = listOf(
            listOf(28f, 22f),
            listOf(52f, 22f),
            listOf(76f, 22f),
            listOf(76f, 52f),
            listOf(76f, 82f),
        ),
    ),
    StrokeShape(
        name = "横",
        path = "M28 82H76",
        median = listOf(listOf(28f, 82f), listOf(52f, 82f), listOf(76f, 82f)),
    ),
)
