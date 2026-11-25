package com.echinese.core.designsystem.components.overlay

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.KindBadge
import com.echinese.core.designsystem.components.basic.LinearBar
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.PrimaryButton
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
 * D-06 截图：sheet_open / confirm_sheet / toast。
 * 课程列表、课时页等只是截图用的 Mock 内容，真实页面由 feature:learn 组装。
 * 截图统一用 MotionLevel.Off 取终态（M-23 起面板有上滑 / 遮罩淡入，截图不应停在动画中间）。
 */
@OptIn(ExperimentalTestApi::class)
class OverlayShotTest {
    private fun shot(name: String, content: @Composable () -> Unit) =
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(tokens = Skins.byId("jade"), strings = Strings("id", listOf(DesignStrings)), motion = MotionLevel.Off) {
                        content()
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }

    @Test
    fun sheetOpen() = shot("sheet_open") { CourseSheetPreview() }

    @Test
    fun confirmSheet() = shot("confirm_sheet") { ConfirmSheetPreview() }

    @Test
    fun toast() = shot("toast") { ToastPreview() }

    @Test
    fun toastClickable() = shot("toast_clickable") {
        ToastPreview(message = "Waktunya review · 5 kata", onClick = {})
    }
}

@Composable
private fun CourseSheetPreview() {
    val t = LocalTokens.current
    val c = t.colors
    Box(Modifier.fillMaxSize().background(c.bg)) {
        // 底下的学习页只露出顶部 HUD，用来验证遮罩与面板的层级。
        Column(Modifier.fillMaxSize().padding(horizontal = t.spacing.lg)) {
            Row(
                Modifier.padding(top = t.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(t.radii.md))
                        .background(c.card)
                        .border(2.dp, c.line, RoundedCornerShape(t.radii.md))
                        .padding(start = 6.dp, top = 6.dp, end = 10.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(t.radii.sm))
                            .background(c.brand)
                            .padding(horizontal = 5.dp, vertical = 4.dp),
                    ) {
                        EText("HSK", style = TextStyles.Micro, color = c.onBrand)
                    }
                    EText("HSK 2", style = TextStyles.Title, color = c.ink)
                }
            }
            Spacer(Modifier.height(t.spacing.lg))
            ECard(Modifier.fillMaxWidth(), raised = true) {
                Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                    EText("Unit 3 · 在饭馆", style = TextStyles.Title)
                    EText("Pelajaran 1–3", style = TextStyles.Small, color = c.muted)
                }
            }
        }
        BottomSheet(onDismiss = {}) {
            EText("Pilih kursus", style = SheetTitleStyle, color = c.ink)
            SheetLabel("KURSUS UTAMA")
            CourseRow(level = "1", title = "HSK 1", subtitle = "Selesai · 100%", trailing = CourseTrailing.Done)
            CourseRow(level = "2", title = "HSK 2", subtitle = "Sedang dipelajari · 45%", current = true)
            CourseRow(level = "3", title = "HSK 3", subtitle = "12 unit · 60 pelajaran")
            CourseRow(level = "4", title = "HSK 4", subtitle = "15 unit · 75 pelajaran")
            CourseRow(level = "5", title = "HSK 5", subtitle = "18 unit · 90 pelajaran", trailing = CourseTrailing.Premium)
            SheetLabel("KURSUS KHUSUS")
            CourseRow(icon = EIcons.Tone, title = "Nada & pelafalan", subtitle = "Kursus singkat · 2 minggu")
            CourseRow(icon = EIcons.Pen, title = "Menulis Hanzi", subtitle = "Kursus singkat · 2 minggu")
        }
    }
}

private enum class CourseTrailing { None, Done, Premium }

@Composable
private fun SheetLabel(text: String) {
    val t = LocalTokens.current
    EText(
        text = text,
        modifier = Modifier.padding(top = t.spacing.md, bottom = t.spacing.sm),
        style = TextStyles.Label,
        color = t.colors.muted,
    )
}

@Composable
private fun CourseRow(
    title: String,
    subtitle: String,
    level: String? = null,
    icon: ImageVector? = null,
    current: Boolean = false,
    trailing: CourseTrailing = CourseTrailing.None,
) {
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
                .size(46.dp)
                .clip(RoundedCornerShape(t.radii.md))
                .background(if (current) c.brand else c.brandSoft),
            contentAlignment = Alignment.Center,
        ) {
            if (level != null) {
                EText(level, style = TextStyles.Title, color = if (current) c.onBrand else c.brandInk)
            } else if (icon != null) {
                Image(
                    painter = rememberVectorPainter(icon),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    colorFilter = ColorFilter.tint(if (current) c.onBrand else c.brandInk),
                )
            }
        }
        Column(Modifier.weight(1f)) {
            EText(title, style = TextStyles.Title, color = c.ink)
            EText(subtitle, style = TextStyles.Small, color = c.muted)
        }
        when (trailing) {
            CourseTrailing.Done -> Box(
                Modifier.size(26.dp).clip(RoundedCornerShape(t.radii.pill)).background(c.ok),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = rememberVectorPainter(EIcons.Check),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    colorFilter = ColorFilter.tint(c.onBrand),
                )
            }
            CourseTrailing.Premium -> Chip("Premium", tone = ChipTone.Prem)
            CourseTrailing.None -> Image(
                painter = rememberVectorPainter(EIcons.ChevR),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                colorFilter = ColorFilter.tint(c.muted),
            )
        }
    }
}

@Composable
private fun ConfirmSheetPreview() {
    val t = LocalTokens.current
    val c = t.colors
    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(Modifier.fillMaxSize().padding(horizontal = t.spacing.lg)) {
            Row(
                Modifier.padding(top = t.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            ) {
                IconButton(EIcons.X, contentDescription = "Tutup", onClick = {})
                LinearBar(progress = 0.12f)
            }
            Spacer(Modifier.height(t.spacing.xl))
            KindBadge(text = "Kosakata baru", icon = EIcons.Cards)
            Spacer(Modifier.height(t.spacing.lg))
            ECard(Modifier.fillMaxWidth(), raised = true, padding = PaddingValues(22.dp)) {
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
                ) {
                    EText("菜单", style = TextStyles.HanziL, color = c.ink)
                    EText("càidān", style = TextStyles.Pinyin.copy(fontWeight = FontWeight.ExtraBold), color = c.brandInk)
                    Spacer(Modifier.height(t.spacing.sm))
                    EText("menu · kata benda", style = TextStyles.Body, color = c.ink2)
                }
            }
        }
        ConfirmSheet(
            title = "Keluar dari pelajaran?",
            message = "Progres disimpan. Lanjutkan dari soal ini kapan saja.",
            primaryText = "Lanjut belajar",
            onPrimary = {},
            onDismiss = {},
            dangerText = "Simpan & keluar",
            onDanger = {},
        )
    }
}

@Composable
private fun ToastPreview(
    message: String = "Memutar audio…",
    onClick: (() -> Unit)? = null,
) {
    val t = LocalTokens.current
    val c = t.colors
    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(Modifier.fillMaxSize().padding(horizontal = t.spacing.lg)) {
            Row(
                Modifier.padding(top = t.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            ) {
                IconButton(EIcons.X, contentDescription = "Tutup", onClick = {})
                LinearBar(progress = 0.35f)
            }
            Spacer(Modifier.height(t.spacing.lg))
            KindBadge(text = "Mendengar", icon = EIcons.Headph)
            Spacer(Modifier.height(t.spacing.md))
            EText("Pilih kata yang Anda dengar", style = TextStyles.Question, color = c.ink)
            Spacer(Modifier.height(t.spacing.lg))
            Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                AnswerOption("A", "菜单")
                AnswerOption("B", "服务员")
                AnswerOption("C", "米饭")
            }
            Spacer(Modifier.weight(1f))
            PrimaryButton("Periksa", onClick = {}, enabled = false)
            Spacer(Modifier.height(t.spacing.md))
        }
        Toast(message = message, visible = true, onDismiss = {}, onClick = onClick)
    }
}

@Composable
private fun AnswerOption(letter: String, text: String) {
    val t = LocalTokens.current
    ECard(
        Modifier.fillMaxWidth(),
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(t.spacing.md)) {
            Box(
                Modifier.size(30.dp).clip(RoundedCornerShape(t.radii.pill)).background(t.colors.bg),
                contentAlignment = Alignment.Center,
            ) {
                EText(letter, style = TextStyles.Micro, color = t.colors.muted)
            }
            EText(text, style = TextStyles.Body, color = t.colors.ink)
        }
    }
}
