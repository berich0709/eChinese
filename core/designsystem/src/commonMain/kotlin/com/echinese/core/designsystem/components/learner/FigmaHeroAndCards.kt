package com.echinese.core.designsystem.components.learner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
    val subtitle: String = "",
    val primaryLabel: String,
    val onPrimary: () -> Unit,
    val secondaryLabel: String? = null,
    val onSecondary: (() -> Unit)? = null,
    val topActionLabel: String? = null,
    val onTopAction: (() -> Unit)? = null,
    val coverUrl: String? = null,
    val coverArt: LearnerCoverArt = LearnerCoverArt.CourtyardStudy,
    val metaLine: String? = null,
)

/**
 * Web `StageCarousel` / `StageCard`（对齐最新 Web 390×844 紧凑动态策略舞台）：
 * - 画报策展风（Editorial）：紧凑 ~192dp 舞台，右侧课程封面水彩出血 + 左侧深靛蓝渐变遮罩；
 * - 潮流色块风（Pop-Bento）：糖果色块舞台 + 2dp 清晰描边 + 4dp 立体底边 + 右侧拍立得贴纸画框；
 * - 底部内嵌半透明深色胶囊切换栏（激活项白底横杠，未激活项圆点，至多 4 帧）。
 */
@Composable
fun FigmaDynamicStrategyHero(
    slides: List<FigmaHeroSlide>,
    modifier: Modifier = Modifier,
    footerContent: (@Composable () -> Unit)? = null,
) {
    if (slides.isEmpty()) return
    val visibleSlides = remember(slides) { slides.take(4) }
    val t = LocalTokens.current
    val b = t.bento
    val isPop = t.family == LearnerThemeFamily.PopBento
    var selectedId by remember(visibleSlides.first().id) { mutableStateOf(visibleSlides.first().id) }
    val active = visibleSlides.firstOrNull { it.id == selectedId } ?: visibleSlides.first()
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

    Box(modifier = outerMod.defaultMinSize(minHeight = 186.dp)) {
        if (!isPop) {
            Row(modifier = Modifier.matchParentSize()) {
                Box(modifier = Modifier.weight(0.36f))
                LearnerCoverBox(
                    art = active.coverArt,
                    coverUrl = active.coverUrl,
                    modifier = Modifier.weight(0.64f).fillMaxHeight(),
                )
            }
            Box(
                modifier = Modifier.matchParentSize().background(
                    Brush.horizontalGradient(
                        0.0f to b.heroBg,
                        0.39f to b.heroBg,
                        0.72f to b.heroBg.copy(alpha = 0.66f),
                        1.0f to b.heroEndBg.copy(alpha = 0.34f),
                    ),
                ),
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 顶部行：左眉标 + 右「换课 →」半透胶囊
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                EText(
                    text = active.eyebrow,
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                    style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    color = b.heroMuted,
                    maxLines = 1,
                )
                val topAction = active.topActionLabel
                val onTop = active.onTopAction
                if (!topAction.isNullOrBlank() && onTop != null) {
                    val pillShape = RoundedCornerShape(t.radii.pill)
                    val topSource = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .pressable(topSource)
                            .clip(pillShape)
                            .background(
                                if (isPop) t.colors.card.copy(alpha = 0.72f) else Color.Black.copy(alpha = 0.32f),
                                pillShape,
                            )
                            .then(
                                if (isPop) {
                                    Modifier.border(1.dp, b.heroBorder, pillShape)
                                } else {
                                    Modifier.border(1.dp, Color.White.copy(alpha = 0.16f), pillShape)
                                },
                            )
                            .clickable(interactionSource = topSource, indication = null, role = Role.Button, onClick = onTop)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        EText(
                            text = topAction,
                            style = TextStyles.Small.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                            color = b.heroText,
                            maxLines = 1,
                        )
                    }
                }
            }

            // 中部标题区（Pop 主题右侧展示拍立得封面贴纸）
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    EText(
                        text = active.title,
                        style = TextStyles.H1.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 25.sp),
                        color = b.heroText,
                        maxLines = 2,
                    )
                    if (active.subtitle.isNotBlank() && active.metaLine.isNullOrBlank()) {
                        EText(
                            text = active.subtitle,
                            style = TextStyles.Small.copy(fontSize = 12.sp, lineHeight = 17.sp),
                            color = b.heroMuted,
                            maxLines = 1,
                        )
                    }
                }

                if (isPop) {
                    val frameShape = RoundedCornerShape(LearnerRadiusLg)
                    Box(
                        modifier = Modifier
                            .size(width = 64.dp, height = 64.dp)
                            .clip(frameShape)
                            .background(t.colors.card, frameShape)
                            .border(2.dp, b.heroBorder, frameShape)
                            .padding(3.dp),
                    ) {
                        LearnerCoverBox(
                            art = active.coverArt,
                            coverUrl = active.coverUrl,
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(LearnerRadiusMd)),
                        )
                    }
                }
            }

            // 行动行：左侧进度摘要 / 次要信息 + 右侧胶囊主按钮「继续当前课 →」（subtitle 已在标题下方展示，不再重复）
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val leftMeta = active.metaLine?.takeIf { it.isNotBlank() }.orEmpty()
                if (leftMeta.isNotBlank()) {
                    EText(
                        text = leftMeta,
                        modifier = Modifier.weight(1f).padding(end = 10.dp),
                        style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                        color = b.heroMuted,
                        maxLines = 1,
                    )
                } else {
                    Box(Modifier.weight(1f))
                }
                HeroPrimaryPillButton(
                    text = active.primaryLabel,
                    bg = b.heroCtaBg,
                    lip = b.heroCtaLip,
                    fg = b.heroCtaFg,
                    tactile = isPop,
                    onClick = active.onPrimary,
                )
            }

            // 底部内嵌策略胶囊切换条（对齐 Web StageCarousel 底部深色圆角槽）
            if (visibleSlides.size > 1) {
                val barShape = RoundedCornerShape(t.radii.pill)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(barShape)
                        .background(
                            if (isPop) t.colors.card.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.34f),
                            barShape,
                        )
                        .horizontalScroll(rememberScrollState())
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    visibleSlides.forEach { slide ->
                        val activeTab = slide.id == active.id
                        val pillShape = RoundedCornerShape(t.radii.pill)
                        val tabBg = when {
                            activeTab && isPop -> b.heroCtaBg
                            activeTab -> Color.White
                            else -> Color.Transparent
                        }
                        val tabFg = when {
                            activeTab && isPop -> b.heroCtaFg
                            activeTab -> Color(0xFF1B2A41)
                            else -> b.heroMuted
                        }
                        val indicatorColor = when {
                            activeTab && isPop -> b.heroCtaFg
                            activeTab -> t.colors.brand
                            else -> t.colors.brand.copy(alpha = 0.85f)
                        }
                        Row(
                            modifier = Modifier
                                .clip(pillShape)
                                .background(tabBg, pillShape)
                                .clickable(role = Role.Tab) { selectedId = slide.id }
                                .padding(horizontal = 11.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            if (activeTab) {
                                Box(
                                    Modifier
                                        .width(10.dp)
                                        .height(2.5.dp)
                                        .clip(CircleShape)
                                        .background(indicatorColor, CircleShape),
                                )
                            } else {
                                Box(
                                    Modifier
                                        .size(4.5.dp)
                                        .clip(CircleShape)
                                        .background(indicatorColor, CircleShape),
                                )
                            }
                            EText(
                                text = slide.tabLabel,
                                style = TextStyles.Small.copy(
                                    fontSize = 11.sp,
                                    fontWeight = if (activeTab) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = tabFg,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            footerContent?.invoke()
        }
    }
}

@Composable
private fun HeroPrimaryPillButton(
    text: String,
    bg: Color,
    lip: Color,
    fg: Color,
    tactile: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillShape = RoundedCornerShape(LocalTokens.current.radii.pill)
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .pressable(source)
            .clip(pillShape)
            .then(if (tactile) Modifier.background(lip, pillShape).padding(bottom = 2.dp) else Modifier)
            .background(bg, pillShape)
            .defaultMinSize(minHeight = 36.dp)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            EText(text = text, style = TextStyles.Small.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold), color = fg, maxLines = 1)
            EIcon(LearnerIcons.ArrowRight, fg, size = 14.dp)
        }
    }
}
