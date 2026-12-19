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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.LinearBar
import com.echinese.core.designsystem.components.button.ButtonTone
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * 规范第 5 节：6 套皮肤（5 套亮色 + 独立深色）的组件画廊 + 一道选择题。
 * 同一份界面只换 [LocalTokens]，颜色全部来自皮肤 token；截图到 build/outputs/roborazzi/skin_<id>.png。
 */
@OptIn(ExperimentalTestApi::class)
class SkinsShotTest {

    @Test fun skinPorcelain() = shot("porcelain")
    @Test fun skinCeladon() = shot("celadon")
    @Test fun skinIndigo() = shot("indigo")
    @Test fun skinPaper() = shot("paper")
    @Test fun skinCoral() = shot("coral")
    @Test fun skinDark() = shot("dark")

    private fun shot(id: String) = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val tokens = Skins.byId(id)
        setContent {
            PhoneFrame {
                ETheme(tokens = tokens, strings = Strings("id", listOf(DesignStrings))) {
                    SkinGallery()
                }
            }
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/skin_$id.png")
    }
}

@Composable
private fun SkinGallery() {
    val t = LocalTokens.current
    val c = t.colors
    val s = LocalStrings.current
    Column(
        Modifier.fillMaxSize().background(c.bg).padding(t.spacing.page),
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(t.radii.md)).background(c.brand),
                contentAlignment = Alignment.Center,
            ) {
                EText("汉", style = TextStyles.HanziS, color = c.onBrand, maxLines = 1)
            }
            Column(Modifier.weight(1f)) {
                EText("Belajar hari ini", style = TextStyles.PageTitle, color = c.ink, maxLines = 1)
                EText("Pilih kata yang tepat", style = TextStyles.Body, color = c.muted, maxLines = 1)
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(t.radii.pill))
                    .background(c.goldSoft)
                    .padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
            ) {
                EText("12", style = TextStyles.Label, color = c.goldDark, maxLines = 1)
            }
        }
        LinearBar(progress = 0.6f)
        ECard {
            Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                EText("Pilih kata yang tepat", style = TextStyles.H2, color = c.ink, maxLines = 1)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
                ) {
                    EText("我喜欢吃", style = TextStyles.HanziS, color = c.ink, maxLines = 1)
                    Box(Modifier.size(width = 64.dp, height = 2.dp).background(c.muted))
                    EText("。", style = TextStyles.HanziS, color = c.ink, maxLines = 1)
                }
                OptionRow(letter = "A", text = "苹果", selected = true)
                OptionRow(letter = "B", text = "香蕉", selected = false)
                OptionRow(letter = "C", text = "西瓜", selected = false)
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            Chip("Benar", tone = ChipTone.Free)
            Chip("Ulangi", tone = ChipTone.Grey)
            Chip("Emas", tone = ChipTone.Prem)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            Swatch(c.seal, Modifier.weight(1f))
            Swatch(c.sealFail, Modifier.weight(1f))
            Swatch(c.gold, Modifier.weight(1f))
            Swatch(c.lip, Modifier.weight(1f))
            Swatch(c.exam, Modifier.weight(1f))
        }
        Spacer(Modifier.weight(1f))
        PrimaryButton(s["ds.check"], onClick = {})
        PrimaryButton(s["ds.continue"], onClick = {}, tone = ButtonTone.Ok)
    }
}

@Composable
private fun OptionRow(letter: String, text: String, selected: Boolean) {
    val t = LocalTokens.current
    val c = t.colors
    val shape = RoundedCornerShape(t.radii.lg)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) c.brandSoft else c.card)
            .border(if (selected) 2.dp else 1.dp, if (selected) c.brand else c.line, shape)
            .padding(horizontal = t.spacing.md, vertical = t.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(t.radii.pill))
                .background(if (selected) c.brand else c.line),
            contentAlignment = Alignment.Center,
        ) {
            EText(letter, style = TextStyles.Label, color = if (selected) c.onBrand else c.muted, maxLines = 1)
        }
        EText(text, style = TextStyles.HanziS, color = if (selected) c.brandInk else c.ink, maxLines = 1)
    }
}

@Composable
private fun Swatch(color: Color, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    Box(modifier.height(10.dp).clip(RoundedCornerShape(t.radii.pill)).background(color))
}
