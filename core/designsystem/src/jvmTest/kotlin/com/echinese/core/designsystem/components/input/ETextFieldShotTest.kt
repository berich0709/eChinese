package com.echinese.core.designsystem.components.input

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/** 输入框四种状态：占位 + 图标、已输入、出错、前缀（区号）。 */
@OptIn(ExperimentalTestApi::class)
class ETextFieldShotTest {
    @Test
    fun states() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(strings = Strings("id", listOf(DesignStrings))) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        ETextField("", {}, "Masukkan kode aktivasi", leadingIcon = EIcons.Key)
                        ETextField("HSK-ADV-2026", {}, "Masukkan kode aktivasi", leadingIcon = EIcons.Key)
                        ETextField("SALAH", {}, "Masukkan kode aktivasi", leadingIcon = EIcons.Key, isError = true)
                        ETextField("", {}, "812 3456 7890", prefix = "+62")
                        ETextField("rahasia123", {}, "Kata sandi", leadingIcon = EIcons.Key, password = true)
                        com.echinese.core.designsystem.components.button.PrimaryButton("Kirim kode via WhatsApp", {}, icon = EIcons.WhatsApp)
                    }
                }
            }
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/text_field.png")
    }
}
