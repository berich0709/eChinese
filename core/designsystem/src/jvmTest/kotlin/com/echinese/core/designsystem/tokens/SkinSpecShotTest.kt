package com.echinese.core.designsystem.tokens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.config.SkinSpec
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * Y-02 截图：服务端下发的 Sunset 皮肤（`SkinSpec` → `Skins.fromSpec`）渲染设置页的主题面板，
 * 品牌色 / 浅底 / 文字色都来自 token，没有改内置皮肤。
 */
@OptIn(ExperimentalTestApi::class)
class SkinSpecShotTest {

    @Test
    fun skinSunset() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val config = AppConfig(
            skins = listOf("porcelain", "celadon", "paper", SUNSET_ID),
            skinThemes = listOf(SUNSET),
        )
        val tokens = requireNotNull(Skins.resolve(SUNSET_ID, config.skinThemes))

        setContent {
            PhoneFrame {
                ETheme(tokens = tokens, strings = Strings("id", listOf(DesignStrings))) {
                    val t = LocalTokens.current
                    Column(
                        Modifier.fillMaxSize().background(t.colors.bg).padding(t.spacing.page),
                        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
                    ) {
                        EText("Tema", style = TextStyles.PageTitle, color = t.colors.ink)
                        EText("Pilih warna aplikasi", style = TextStyles.Body, color = t.colors.muted)
                        Spacer(Modifier.height(t.spacing.xs))
                        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                            Skins.available(config).forEach { (id, name) ->
                                ThemeRow(
                                    label = name ?: SKIN_LABELS[id].orEmpty(),
                                    color = Skins.resolve(id, config.skinThemes).colors.brand,
                                    selected = id == SUNSET_ID,
                                )
                            }
                        }
                        Spacer(Modifier.height(t.spacing.sm))
                        ECard(
                            borderColor = t.colors.brand,
                            background = t.colors.brandSoft,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                                EText("Sunset", style = TextStyles.H2, color = t.colors.brandInk)
                                EText(
                                    "Warna hangat untuk belajar sore hari.",
                                    style = TextStyles.Body,
                                    color = t.colors.ink2,
                                )
                                PrimaryButton("Pakai tema ini", onClick = {})
                            }
                        }
                    }
                }
            }
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/skin_sunset.png")
    }

    /** 主题面板的一行：色块 + 名称 + 选中态（与服务端皮肤同样走 token）。 */
    @Composable
    private fun ThemeRow(label: String, color: androidx.compose.ui.graphics.Color, selected: Boolean) {
        val t = LocalTokens.current
        val shape = RoundedCornerShape(t.radii.lg)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(if (selected) t.colors.brandSoft else t.colors.card)
                .then(if (selected) Modifier.border(2.dp, t.colors.brand, shape) else Modifier)
                .padding(horizontal = t.spacing.md, vertical = t.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            Box(Modifier.size(SWATCH).clip(CircleShape).background(color))
            EText(
                text = label,
                modifier = Modifier.weight(1f),
                style = TextStyles.Body,
                color = if (selected) t.colors.brandInk else t.colors.ink,
                maxLines = 1,
            )
            if (selected) EIcon(EIcons.Check, t.colors.brand, size = CHECK)
        }
    }

    private companion object {
        const val SUNSET_ID = "sunset"

        val SUNSET = SkinSpec(
            id = SUNSET_ID,
            name = "Sunset",
            colors = mapOf(
                "brand" to "#E8702A",
                "brandDark" to "#C2541A",
                "brandSoft" to "#FDEBDF",
                "brandInk" to "#A3461A",
            ),
        )

        /** 内置皮肤的演示显示名；真实界面用 profile.skin.<id> 文案键。 */
        val SKIN_LABELS = mapOf(
            "porcelain" to "Porselen biru",
            "celadon" to "Seladon",
            "paper" to "Kertas & tinta",
        )

        val SWATCH = 18.dp
        val CHECK = 20.dp
    }
}
