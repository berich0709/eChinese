package com.echinese.core.designsystem.components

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.ExamButton
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.LineButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.button.SmallButton
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * M-23 截图：按压 / 缩放（按住不放取按下终态）与底部面板的终态。
 * 页面文案只是截图用的 Mock 内容；真实业务页由各板块组装。
 */
@OptIn(ExperimentalTestApi::class)
class MotionShotTest {
    private fun galleryShot(name: String, tag: String) = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(tokens = Skins.byId("jade"), strings = Strings("id", listOf(DesignStrings)), motion = MotionLevel.Full) {
                    MotionGallery()
                }
            }
        }
        // 按住不放：按下即时到位，截图里的组件停在「按下」终态。
        onNodeWithTag(tag).performTouchInput { down(center) }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private fun sheetShot(name: String, motion: MotionLevel) = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(tokens = Skins.byId("jade"), strings = Strings("id", listOf(DesignStrings)), motion = motion) {
                    SheetScene()
                }
            }
        }
        // 让上滑 / 遮罩动画走完，截图取终态。
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test
    fun primaryPressed() = galleryShot("m23_press_button", "primary")

    @Test
    fun cardPressed() = galleryShot("m23_press_card", "card")

    @Test
    fun chipPressed() = galleryShot("m23_press_chip", "chip")

    @Test
    fun sheetFull() = sheetShot("m23_sheet_full", MotionLevel.Full)

    @Test
    fun sheetOff() = sheetShot("m23_sheet_off", MotionLevel.Off)
}

/** 一页覆盖所有可点组件：按住其中任意一个时，整块一起下沉 + 缩放。 */
@Composable
private fun MotionGallery() {
    val t = LocalTokens.current
    val c = t.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .padding(horizontal = t.spacing.lg, vertical = t.spacing.md),
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        EText("M-23 · Tekan", style = TextStyles.H2, color = c.ink)
        ECard(Modifier.fillMaxWidth().testTag("card"), onClick = {}, raised = true) {
            Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                EText("Kartu yang bisa ditekan", style = TextStyles.Title, color = c.ink)
                EText("Tekan untuk melihat kartu ikut turun", style = TextStyles.Small, color = c.muted)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            Chip("Gratis", tone = ChipTone.Free)
            Chip("Premium", tone = ChipTone.Prem)
            Chip("Filter", tone = ChipTone.Brand, modifier = Modifier.testTag("chip"), onClick = {})
        }
        PrimaryButton("Periksa", onClick = {}, modifier = Modifier.testTag("primary"))
        LineButton("Lanjutkan dengan Google", onClick = {})
        Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            SmallButton("Selesai", onClick = {})
            IconButton(EIcons.X, contentDescription = null, onClick = {})
        }
        ExamButton("Berikutnya", onClick = {}, primary = true, trailingIcon = EIcons.ChevR)
    }
}

/** 面板底下的课时页只露出标题和一张卡，用来验证遮罩与面板的层级。 */
@Composable
private fun SheetScene() {
    val t = LocalTokens.current
    val c = t.colors
    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(Modifier.fillMaxSize().padding(horizontal = t.spacing.lg)) {
            Spacer(Modifier.height(t.spacing.lg))
            EText("Pilih kursus", style = TextStyles.H1, color = c.ink)
            EText("Lanjutkan dari tempat Anda berhenti", style = TextStyles.Small, color = c.muted)
            Spacer(Modifier.height(t.spacing.lg))
            ECard(Modifier.fillMaxWidth(), raised = true) {
                Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                    EText("Unit 3 · Di restoran", style = TextStyles.Title, color = c.ink)
                    EText("Pelajaran 1–3", style = TextStyles.Small, color = c.muted)
                }
            }
        }
        BottomSheet(onDismiss = {}) {
            EText("Pilih kursus", style = TextStyles.H2, color = c.ink)
            Spacer(Modifier.height(t.spacing.md))
            SheetRow("HSK 1", "Selesai · 100%")
            SheetRow("HSK 2", "Sedang dipelajari · 45%", current = true)
            SheetRow("HSK 3", "12 unit · 60 pelajaran")
            SheetRow("HSK 5", "18 unit · 90 pelajaran", premium = true)
        }
    }
}

@Composable
private fun SheetRow(title: String, subtitle: String, current: Boolean = false, premium: Boolean = false) {
    val t = LocalTokens.current
    val c = t.colors
    val shape = RoundedCornerShape(t.radii.lg)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (current) Modifier.background(c.brandSoft, shape) else Modifier)
            .then(if (current) Modifier.border(2.dp, c.brand, shape) else Modifier)
            .padding(t.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(t.radii.md))
                .background(if (current) c.brand else c.brandSoft),
            contentAlignment = Alignment.Center,
        ) {
            EText(title.takeLast(1), style = TextStyles.Title, color = if (current) c.onBrand else c.brandInk)
        }
        Column(Modifier.weight(1f)) {
            EText(title, style = TextStyles.Title, color = c.ink)
            EText(subtitle, style = TextStyles.Small, color = c.muted)
        }
        if (premium) Chip("Premium", tone = ChipTone.Prem)
    }
}
