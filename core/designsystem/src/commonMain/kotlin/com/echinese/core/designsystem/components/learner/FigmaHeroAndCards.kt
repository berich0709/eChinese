package com.echinese.core.designsystem.components.learner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.LearnerIcons
import com.echinese.core.designsystem.tokens.LearnerThemeFamily
import com.echinese.core.designsystem.tokens.LocalTokens

data class FigmaHeroSlide(
    val id: String,
    val tabLabel: String,
    val eyebrow: String,
    val title: String,
    val subtitle: String,
    val primaryLabel: String,
    val onPrimary: () -> Unit,
    val secondaryLabel: String? = null,
    val onSecondary: (() -> Unit)? = null,
    val coverArt: LearnerCoverArt = LearnerCoverArt.CourtyardStudy,
    val metaLine: String? = null,
)

/**
 * Figma `M-H1-Editorial` / `M-H1-Pop` 4 态动态策略舞台：
 * - 画报策展风（Editorial）：全出血水彩插画 + 左侧深色舞台渐变羽化遮罩 + 无厚描边；
 * - 潮流色块风（Pop-Bento）：糖果色块舞台 + 2dp 清晰描边 + 4dp 立体底边 + 右上角拍立得贴纸画框。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FigmaDynamicStrategyHero(
    slides: List<FigmaHeroSlide>,
    modifier: Modifier = Modifier,
    footerContent: (@Composable () -> Unit)? = null,
) {
    if (slides.isEmpty()) return
    val t = LocalTokens.current
    val b = t.bento
    val isPop = t.family == LearnerThemeFamily.PopBento
    var selectedId by remember(slides.first().id) { mutableStateOf(slides.first().id) }
    val active = slides.firstOrNull { it.id == selectedId } ?: slides.first()
    val outerShape = RoundedCornerShape(LearnerRadiusXl)

    val outerMod = if (isPop) {
        modifier
            .fillMaxWidth()
            .clip(outerShape)
            .background(b.heroLip, outerShape)
            .padding(bottom = b.heroLipHeight)
            .background(Brush.linearGradient(listOf(b.heroBg, b.heroEndBg)), outerShape)
            .border(b.heroBorderWidth, b.heroBorder, outerShape)
    } else {
        modifier.fillMaxWidth().clip(outerShape).background(b.heroBg, outerShape)
    }

    Box(modifier = outerMod) {
        if (!isPop) {
            LearnerCoverArtwork(art = active.coverArt, modifier = Modifier.matchParentSize())
            Box(
                modifier = Modifier.matchParentSize().background(
                    Brush.horizontalGradient(
                        listOf(b.heroBg.copy(alpha = 0.95f), b.heroBg.copy(alpha = 0.84f), b.heroEndBg.copy(alpha = 0.56f)),
                    ),
                ),
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (slides.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    slides.forEach { slide ->
                        val activeTab = slide.id == active.id
                        val pillShape = RoundedCornerShape(t.radii.pill)
                        val tabBg = when {
                            activeTab && isPop -> b.heroCtaBg
                            activeTab -> Color.White.copy(alpha = 0.24f)
                            isPop -> Color.White.copy(alpha = 0.55f)
                            else -> Color.White.copy(alpha = 0.10f)
                        }
                        val tabFg = when {
                            activeTab && isPop -> b.heroCtaFg
                            activeTab -> b.heroText
                            else -> b.heroMuted
                        }
                        Box(
                            modifier = Modifier
                                .clip(pillShape)
                                .background(tabBg, pillShape)
                                .then(if (isPop) Modifier.border(1.dp, if (activeTab) b.heroCtaLip else b.heroBorder, pillShape) else Modifier)
                                .clickable(role = Role.Tab) { selectedId = slide.id }
                                .padding(horizontal = 11.dp, vertical = 5.dp),
                        ) {
                            EText(
                                text = slide.tabLabel,
                                style = TextStyles.Small.copy(fontSize = 11.sp, fontWeight = if (activeTab) FontWeight.Bold else FontWeight.Medium),
                                color = tabFg,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val chipShape = RoundedCornerShape(t.radii.pill)
                    Box(Modifier.clip(chipShape).background(b.heroChipBg, chipShape).padding(horizontal = 10.dp, vertical = 3.dp)) {
                        EText(
                            text = active.eyebrow,
                            style = TextStyles.Small.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = b.heroChipFg,
                            maxLines = 1,
                        )
                    }
                    EText(
                        text = active.title,
                        style = TextStyles.H1.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp),
                        color = b.heroText,
                        maxLines = 2,
                    )
                    if (active.subtitle.isNotBlank()) {
                        EText(
                            text = active.subtitle,
                            style = TextStyles.Small.copy(fontSize = 13.sp, lineHeight = 18.sp),
                            color = b.heroMuted,
                            maxLines = 2,
                        )
                    }
                }

                if (isPop) {
                    val frameShape = RoundedCornerShape(LearnerRadiusLg)
                    Box(
                        modifier = Modifier
                            .size(width = 74.dp, height = 80.dp)
                            .clip(frameShape)
                            .background(t.colors.card, frameShape)
                            .border(2.dp, b.heroBorder, frameShape)
                            .padding(3.dp),
                    ) {
                        LearnerCoverArtwork(
                            art = active.coverArt,
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(LearnerRadiusMd)),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HeroPrimaryButton(
                    text = active.primaryLabel,
                    bg = b.heroCtaBg,
                    lip = b.heroCtaLip,
                    fg = b.heroCtaFg,
                    tactile = isPop,
                    onClick = active.onPrimary,
                    modifier = Modifier.weight(1f),
                )
                if (!active.secondaryLabel.isNullOrBlank() && active.onSecondary != null) {
                    val secShape = RoundedCornerShape(LearnerRadiusLg)
                    val secSource = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .pressable(secSource)
                            .clip(secShape)
                            .background(if (isPop) t.colors.card.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.14f), secShape)
                            .border(1.dp, if (isPop) b.heroBorder else Color.White.copy(alpha = 0.28f), secShape)
                            .defaultMinSize(minHeight = 44.dp)
                            .clickable(interactionSource = secSource, indication = null, role = Role.Button, onClick = active.onSecondary)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        EText(
                            text = active.secondaryLabel,
                            style = TextStyles.Small.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            color = b.heroText,
                            maxLines = 1,
                        )
                    }
                }
            }

            if (!active.metaLine.isNullOrBlank()) {
                EText(text = active.metaLine, style = TextStyles.Small.copy(fontSize = 12.sp), color = b.heroMuted, maxLines = 1)
            }

            footerContent?.invoke()
        }
    }
}

@Composable
private fun HeroPrimaryButton(
    text: String,
    bg: Color,
    lip: Color,
    fg: Color,
    tactile: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(LearnerRadiusLg)
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .pressable(source)
            .clip(shape)
            .then(if (tactile) Modifier.background(lip, shape).padding(bottom = 3.dp) else Modifier)
            .background(bg, shape)
            .defaultMinSize(minHeight = 44.dp)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            EText(text = text, style = TextStyles.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = fg, maxLines = 1)
            EIcon(LearnerIcons.ArrowRight, fg, size = 15.dp)
        }
    }
}
