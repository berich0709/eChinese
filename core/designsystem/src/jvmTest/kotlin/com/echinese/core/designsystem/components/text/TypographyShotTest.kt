package com.echinese.core.designsystem.components.text

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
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

/** M-26 截图：字号阶梯（正文 Medium + muted，标题 / 数字粗体 + ink）。 */
@OptIn(ExperimentalTestApi::class)
class TypographyShotTest {
    @Test
    fun typographyScale() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(tokens = Skins.byId("jade"), strings = Strings("id", listOf(DesignStrings))) {
                    val c = LocalTokens.current
                    Column(
                        modifier = Modifier.fillMaxSize().background(c.colors.bg).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        EText("Ujian", style = TextStyles.PageTitle)
                        EText("Pelajaran selesai!", style = TextStyles.H1)
                        EText("Simulasi lengkap", style = TextStyles.H2)
                        EText("Target HSK 4", style = TextStyles.Title)
                        EText("Pilih jawaban yang sesuai dengan rekaman.", style = TextStyles.Body, color = c.colors.ink)
                        EText("Ini teks penjelas: warna muted, bukan hitam.", style = TextStyles.Body)
                        EText("Selesai · 214 / 300 · Lulus", style = TextStyles.Small, color = c.colors.muted)
                        EText("TOTAL XP", style = TextStyles.Label, color = c.colors.muted)
                        EText("45", style = TextStyles.Question, color = c.colors.goldDark)
                    }
                }
            }
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/typography_scale.png")
    }
}
