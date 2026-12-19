package com.echinese.core.designsystem.icons

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/** D-03 验收截图：原型里的全部线性图标、实心图标、声调网格和四张食物插画。 */
@OptIn(ExperimentalTestApi::class)
class IconsShotTest {
    private val labelStyle = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.SemiBold, lineHeight = 11.sp)

    @Test
    fun iconsAll() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(tokens = Skins.porcelain, strings = Strings("id", listOf(DesignStrings))) {
                    val colors = LocalTokens.current.colors
                    Column(
                        Modifier.fillMaxSize().background(colors.bg).padding(horizontal = 12.dp, vertical = 14.dp),
                    ) {
                        EText("D-03 · Icons", style = TextStyles.H2, color = colors.ink)
                        EText(
                            "${EIcons.All.size} symbols · ${Illustrations.All.size} illustrations",
                            style = TextStyles.Small,
                            color = colors.muted,
                        )
                        Spacer(Modifier.height(8.dp))
                        EIcons.All.chunked(7).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                row.forEach { icon ->
                                    IconCell(Modifier.weight(1f), icon, tintFor(icon.name, colors))
                                }
                                repeat(7 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        EText("Illustrations", style = TextStyles.Label, color = colors.muted)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Illustrations.All.forEach { icon ->
                                IllustrationCell(Modifier.weight(1f), icon, colors.ink2)
                            }
                        }
                    }
                }
            }
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/icons_all.png")
    }

    private fun tintFor(name: String, colors: com.echinese.core.designsystem.tokens.Palette): Color = when (name) {
        "Star" -> colors.gold
        "Flame" -> colors.flame
        "Bolt" -> colors.blue
        "Trophy", "Chest" -> colors.goldDark
        else -> colors.ink
    }

    @Composable
    private fun IconCell(modifier: Modifier, icon: ImageVector, tint: Color) {
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = rememberVectorPainter(icon),
                contentDescription = null,
                modifier = Modifier.size(34.dp),
                colorFilter = ColorFilter.tint(tint),
            )
            Spacer(Modifier.height(2.dp))
            EText(icon.name, style = labelStyle, color = tint, align = TextAlign.Center, maxLines = 1)
            Spacer(Modifier.height(6.dp))
        }
    }

    @Composable
    private fun IllustrationCell(modifier: Modifier, icon: ImageVector, labelColor: Color) {
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = rememberVectorPainter(icon),
                contentDescription = null,
                modifier = Modifier.size(68.dp),
            )
            Spacer(Modifier.height(2.dp))
            EText(icon.name, style = labelStyle, color = labelColor, align = TextAlign.Center)
        }
    }
}
