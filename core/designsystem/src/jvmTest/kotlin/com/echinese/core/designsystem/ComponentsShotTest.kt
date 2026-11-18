package com.echinese.core.designsystem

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
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.ButtonTone
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.PrimaryButton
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

@OptIn(ExperimentalTestApi::class)
class ComponentsShotTest {
    private fun shot(name: String, skin: String = "jade") = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(tokens = Skins.byId(skin), strings = Strings("id", listOf(DesignStrings))) {
                    val c = LocalTokens.current.colors
                    Column(Modifier.fillMaxSize().background(c.bg).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        EText("Pilih kata yang Anda dengar", style = TextStyles.Question)
                        ECard(Modifier, raised = true) { EText("菜单", style = TextStyles.HanziM) }
                        ECard { EText("Kartu biasa", style = TextStyles.Body) }
                        PrimaryButton("Periksa", onClick = {}, enabled = false)
                        PrimaryButton("Lanjut", onClick = {})
                        PrimaryButton("Lanjut", onClick = {}, tone = ButtonTone.Ok)
                        PrimaryButton("Mengerti", onClick = {}, tone = ButtonTone.Bad)
                        GhostButton("Saya sudah punya akun", onClick = {})
                    }
                }
            }
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun componentsJade() = shot("components_jade")
    @Test fun componentsBatik() = shot("components_batik", "batik")
}
