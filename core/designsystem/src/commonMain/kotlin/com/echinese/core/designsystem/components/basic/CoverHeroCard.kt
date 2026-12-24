package com.echinese.core.designsystem.components.basic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Palette

/** Hero 封面基调（对应 Figma v6 场景：日常青花 / 备考深蓝 / 职场暖墨 / 晨曦青绿 / AI 探索靛紫）。 */
enum class CoverHeroTone { Brand, Exam, Warm, Teal, Ai }

private data class HeroPalette(val scrim: Color, val accent: Color, val glow: Color)

private fun heroPalette(tone: CoverHeroTone, c: Palette): HeroPalette = when (tone) {
    CoverHeroTone.Brand -> HeroPalette(c.exam, c.brand, c.gold)
    CoverHeroTone.Exam -> HeroPalette(c.exam, c.exam2, c.gold)
    CoverHeroTone.Warm -> HeroPalette(c.brandDark, c.flame, c.gold)
    CoverHeroTone.Teal -> HeroPalette(c.exam2, c.okDark, c.goldSoft)
    CoverHeroTone.Ai -> HeroPalette(c.exam, c.ai, c.goldSoft)
}

/**
 * Figma v6 方案 1 封面 Hero 卡（DS · 01 D区）：
 * 底层手绘水粉风格矢量山水插画（或外部自定义 [artwork]）+ 92% → 80% → 58% 渐变遮罩，
 * 保障白色标题/副标题在全部 6 套皮肤与弱网离线状态下稳定可读，单卡聚焦一个主动作按钮。
 */
@Composable
fun CoverHeroCard(
    badge: String,
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    tone: CoverHeroTone = CoverHeroTone.Brand,
    badgeAccent: String? = null,
    trailingLabel: String? = null,
    onTrailingClick: (() -> Unit)? = null,
    artwork: (@Composable BoxScope.() -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
) {
    val t = LocalTokens.current
    val c = t.colors
    val hp = heroPalette(tone, c)
    val shape = RoundedCornerShape(t.radii.xxl)
    val ctaSource = remember { MutableInteractionSource() }

    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(hp.scrim, shape),
    ) {
        if (artwork != null) {
            Box(Modifier.matchParentSize(), content = artwork)
        } else {
            StyleAGouacheArtwork(
                scrim = hp.scrim,
                accent = hp.accent,
                glow = hp.glow,
                modifier = Modifier.matchParentSize(),
            )
        }
        // 方案 1 渐变遮罩：左深 92% → 中 80% → 右透 58%，右侧透出手绘氛围插画
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        0f to hp.scrim.copy(alpha = 0.92f),
                        0.55f to hp.scrim.copy(alpha = 0.80f),
                        1f to hp.scrim.copy(alpha = 0.58f),
                    ),
                ),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!badgeAccent.isNullOrBlank()) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(t.radii.pill))
                                .background(c.gold)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            EText(badgeAccent, style = TextStyles.Micro, color = hp.scrim, maxLines = 1)
                        }
                    }
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(t.radii.pill))
                            .background(c.onBrand.copy(alpha = 0.16f))
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    ) {
                        EText(badge, style = TextStyles.Micro, color = c.onBrand, maxLines = 1)
                    }
                }
                if (!trailingLabel.isNullOrBlank() && onTrailingClick != null) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(t.radii.pill))
                            .clickable(role = Role.Button, onClick = onTrailingClick)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        EText(trailingLabel, style = TextStyles.Micro, color = c.onBrand.copy(alpha = 0.85f), maxLines = 1)
                    }
                }
            }

            EText(title, style = TextStyles.H2, color = c.onBrand, maxLines = 2)
            if (subtitle.isNotBlank()) {
                EText(subtitle, style = TextStyles.Small, color = c.onBrand.copy(alpha = 0.86f), maxLines = 2)
            }
            Spacer(Modifier.height(2.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    if (footer != null) footer()
                }
                Box(
                    Modifier
                        .pressable(ctaSource, enabled = true)
                        .clip(RoundedCornerShape(t.radii.pill))
                        .background(c.card)
                        .clickable(interactionSource = ctaSource, indication = null, role = Role.Button, onClick = onAction)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    EText(actionLabel, style = TextStyles.Label, color = hp.scrim, maxLines = 1)
                }
            }
        }
    }
}

/** 轻量矢量 Style A 手绘水粉氛围底画（零位图包体开销，全平台 / 离线 / 截图稳定呈现）。 */
@Composable
internal fun StyleAGouacheArtwork(
    scrim: Color,
    accent: Color,
    glow: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(scrim, accent),
                start = Offset.Zero,
                end = Offset(w, h),
            ),
        )
        // 右上角暖光晕（呼应手绘水粉日晕）
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glow.copy(alpha = 0.48f), Color.Transparent),
                center = Offset(w * 0.82f, h * 0.25f),
                radius = h * 0.85f,
            ),
            radius = h * 0.85f,
            center = Offset(w * 0.82f, h * 0.25f),
        )
        // 远山层
        val farHill = Path().apply {
            moveTo(w * 0.35f, h)
            cubicTo(w * 0.52f, h * 0.42f, w * 0.72f, h * 0.35f, w, h * 0.58f)
            lineTo(w, h)
            close()
        }
        drawPath(farHill, color = accent.copy(alpha = 0.52f))
        // 近山层
        val nearHill = Path().apply {
            moveTo(w * 0.55f, h)
            cubicTo(w * 0.68f, h * 0.58f, w * 0.84f, h * 0.48f, w, h * 0.72f)
            lineTo(w, h)
            close()
        }
        drawPath(nearHill, color = glow.copy(alpha = 0.28f))
    }
}
