package com.echinese.core.designsystem.icons

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.button.LineButton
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

/** Z-14 验收截图 icon_line：LINE 单色图标（24dp 视框、2dp 圆头描边）的大图、各尺寸、同类图标对比与按钮用法。 */
@OptIn(ExperimentalTestApi::class)
class LineIconShotTest {
    @Test
    fun lineIcon() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(tokens = Skins.porcelain, strings = Strings("id", listOf(DesignStrings))) {
                    val t = LocalTokens.current
                    Column(
                        Modifier
                            .fillMaxSize()
                            .background(t.colors.bg)
                            .padding(horizontal = t.spacing.xxl, vertical = t.spacing.xl),
                        verticalArrangement = Arrangement.spacedBy(t.spacing.lg),
                    ) {
                        EText("Z-14 · LINE icon", style = TextStyles.H2, color = t.colors.ink)
                        EText("24dp · stroke 2 · round caps", style = TextStyles.Small, color = t.colors.muted)
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .background(t.colors.brandSoft, RoundedCornerShape(t.radii.xxl)),
                            contentAlignment = Alignment.Center,
                        ) {
                            EIcon(EIcons.Line, t.colors.brandInk, size = 128.dp)
                        }
                        EText("Sizes", style = TextStyles.Label, color = t.colors.muted)
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
                        ) {
                            SizeCell(24.dp)
                            SizeCell(32.dp)
                            SizeCell(48.dp)
                        }
                        EText("Siblings", style = TextStyles.Label, color = t.colors.muted)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(t.spacing.xl),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            EIcon(EIcons.Wa, t.colors.ink, size = 32.dp)
                            EIcon(EIcons.Line, t.colors.ink, size = 32.dp)
                            EIcon(EIcons.Mail, t.colors.ink, size = 32.dp)
                        }
                        EText("In a LINE button", style = TextStyles.Label, color = t.colors.muted)
                        LineButton(text = "LINE", onClick = {}, leadingIcon = EIcons.Line)
                    }
                }
            }
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/icon_line.png")
    }

    @Composable
    private fun SizeCell(size: Dp) {
        val t = LocalTokens.current
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
        ) {
            Box(
                Modifier
                    .size(72.dp)
                    .background(t.colors.card, RoundedCornerShape(t.radii.lg)),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(EIcons.Line, t.colors.ink, size = size)
            }
            EText("${size.value.toInt()}dp", style = TextStyles.Small, color = t.colors.muted)
        }
    }
}
