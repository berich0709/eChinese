package com.echinese.core.designsystem.components.button

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/** D-04 验收截图：原型里的全部按钮样式（含 S-01 已完成的 3D 主按钮和文字按钮）。 */
@OptIn(ExperimentalTestApi::class)
class ButtonsShotTest {
    @Test
    fun buttonsAll() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(tokens = Skins.porcelain, strings = Strings("id", listOf(DesignStrings))) {
                    val colors = LocalTokens.current.colors
                    Column(
                        Modifier
                            .fillMaxSize()
                            .background(colors.bg)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        EText("D-04 · Buttons", style = TextStyles.H2)
                        GroupLabel("Primary / Ghost")

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrimaryButton("Periksa", onClick = {}, enabled = false)
                                PrimaryButton("Lanjut", onClick = {})
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrimaryButton("Lanjut", onClick = {}, tone = ButtonTone.Ok)
                                PrimaryButton("Mengerti", onClick = {}, tone = ButtonTone.Bad)
                            }
                        }
                        GhostButton("Kirim lewat SMS", onClick = {})

                        GroupLabel("Line")
                        LineButton("Lanjutkan dengan Google", onClick = {})
                        LineButton("Masuk dengan email", onClick = {}, leadingIcon = EIcons.Mail)
                        LineButton("Akun dari lembaga", onClick = {}, leadingIcon = EIcons.Building)

                        GroupLabel("Icon")
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(EIcons.X, contentDescription = "Tutup", onClick = {})
                            IconButton(EIcons.ChevL, contentDescription = "Kembali", onClick = {})
                            IconButton(EIcons.ChevR, contentDescription = "Lanjut", onClick = {})
                            IconButton(EIcons.Grid, contentDescription = "Kartu jawaban", onClick = {})
                            IconButton(EIcons.Bell, contentDescription = "Notifikasi", onClick = {})
                            IconButton(EIcons.Clock, contentDescription = "Waktu", onClick = {})
                        }

                        GroupLabel("Exam")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExamButton("Sebelumnya", onClick = {}, leadingIcon = EIcons.ChevL, modifier = Modifier.weight(1f))
                            ExamButton("Berikutnya", onClick = {}, primary = true, trailingIcon = EIcons.ChevR, modifier = Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExamButton("12/100", onClick = {}, leadingIcon = EIcons.Grid, modifier = Modifier.weight(1f))
                            ExamButton("Kirim", onClick = {}, primary = true, modifier = Modifier.weight(1f))
                        }

                        GroupLabel("Small")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallButton("Selesai", onClick = {})
                            SmallButton("Premium", onClick = {}, primary = true)
                        }
                    }
                }
            }
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/buttons_all.png")
    }

    @Composable
    private fun GroupLabel(text: String) {
        EText(text, style = TextStyles.Label, color = LocalTokens.current.colors.muted)
    }
}
