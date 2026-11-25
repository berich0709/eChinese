package com.echinese.feature.exam.prep

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.LinearBar
import com.echinese.core.designsystem.components.basic.MiniBar
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.syllabus.Skill

/*
 * 备考首页（P20）与预计分数详情（P21）共用的卡片：分数卡、考纲覆盖、分项卡、模考列表、提分建议。
 * 颜色、圆角、字号只从 LocalTokens / TextStyles 取；文案只从 LocalStrings 取。
 */

/** 分项界面的名字（听 / 读 / 写）；内容里的题型名走数据。 */
internal fun partLabel(part: String, strings: Strings): String = strings["exam.prep.part.$part"]

/** 分项的图标：耳机 / 书 / 笔。 */
internal fun partIcon(part: String): ImageVector = when (part) {
    Skill.READING -> EIcons.Book
    Skill.WRITING -> EIcons.Pen
    else -> EIcons.Headph
}

@Composable
internal fun partTint(part: String): Color {
    val colors = LocalTokens.current.colors
    return when (part) {
        Skill.READING -> colors.blue
        Skill.WRITING -> colors.goldDark
        else -> colors.brand
    }
}

@Composable
internal fun partBackground(part: String): Color {
    val colors = LocalTokens.current.colors
    return when (part) {
        Skill.READING -> colors.blueSoft
        Skill.WRITING -> colors.goldSoft
        else -> colors.brandSoft
    }
}

/** 预计分数卡（品牌色）：估算标签、大号分数、带及格线的进度条、最弱分项、各部分小条。 */
@Composable
internal fun ScoreHeroCard(state: PrepHomeUiState, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val estimate = state.score
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        background = t.colors.brand,
        borderColor = t.colors.brand,
        radius = t.radii.xxl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                EText(
                    text = if (estimate?.isEstimate == false) s["exam.prep.score_exact"] else s["exam.prep.score_estimate"],
                    modifier = Modifier.weight(1f),
                    style = TextStyles.Small,
                    color = t.colors.onBrand.copy(alpha = ON_BRAND_SOFT),
                    maxLines = 1,
                )
                EIcon(EIcons.ChevR, t.colors.onBrand, size = 18.dp)
            }
            if (estimate == null) {
                EText(
                    text = s["exam.prep.score_empty"],
                    modifier = Modifier.padding(top = t.spacing.sm),
                    style = TextStyles.Body,
                    color = t.colors.onBrand,
                )
            } else {
                HeroScoreValue(estimate)
                ScoreGauge(estimate)
                val footer = scoreFooter(state.parts, estimate.passLine, s)
                if (footer.isNotEmpty()) {
                    EText(
                        text = footer,
                        style = TextStyles.Small,
                        color = t.colors.onBrand.copy(alpha = ON_BRAND_SOFT),
                        maxLines = 2,
                    )
                }
                if (state.parts.isNotEmpty()) PartBars(state.parts)
            }
        }
    }
}

/** 大号分数（40sp 黑体）+ 右上角「/ 300」；与学习首页的分数卡一致。 */
@Composable
private fun HeroScoreValue(estimate: ScoreEstimate) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(verticalAlignment = Alignment.Bottom) {
        EText(
            text = formatScore(estimate.total),
            style = HeroScoreStyle,
            color = t.colors.onBrand,
            maxLines = 1,
        )
        EText(
            text = s.format("exam.prep.score_max", formatScore(estimate.totalMax)),
            modifier = Modifier.padding(start = t.spacing.xs, bottom = t.spacing.xs),
            style = TextStyles.Title,
            color = t.colors.onBrand.copy(alpha = ON_BRAND_SOFT),
            maxLines = 1,
        )
    }
}

/** 分数进度条 + 金色及格线标记（原型 .gauge u）。 */
@Composable
private fun ScoreGauge(estimate: ScoreEstimate) {
    val t = LocalTokens.current
    val progress = scoreFraction(estimate)
    val pass = passFraction(estimate)
    BoxWithConstraints(Modifier.fillMaxWidth().height(GaugeHeight)) {
        LinearBar(
            progress = progress,
            modifier = Modifier.align(Alignment.CenterStart).fillMaxWidth(),
            height = GaugeBarHeight,
            color = t.colors.onBrand,
            trackColor = t.colors.onBrand.copy(alpha = GAUGE_TRACK),
        )
        if (pass != null) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = maxWidth * pass - GaugeMarkerWidth / 2)
                    .width(GaugeMarkerWidth)
                    .height(GaugeHeight)
                    .clip(RoundedCornerShape(GaugeMarkerWidth / 2))
                    .background(t.colors.gold),
            )
        }
    }
}

/** 听 / 读 / 写三条小进度，标题是界面文案、分数来自预计分数。 */
@Composable
private fun PartBars(parts: List<PartUi>) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(t.spacing.md)) {
        parts.forEach { part ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                EText(
                    text = partLabel(part.part, s),
                    style = TextStyles.Micro,
                    color = t.colors.onBrand.copy(alpha = ON_BRAND_SOFT),
                    maxLines = 1,
                )
                MiniBar(
                    progress = part.fraction,
                    height = 6.dp,
                    color = t.colors.onBrand,
                    trackColor = t.colors.onBrand.copy(alpha = GAUGE_TRACK),
                )
            }
        }
    }
}

/** 分数卡底部：「及格约 180 · 最弱：书写」；两项都没有时返回空串（不渲染这一行）。 */
internal fun scoreFooter(parts: List<PartUi>, passLine: Double?, strings: Strings): String {
    val weakest = weakestPart(parts)
    val items = buildList {
        if (passLine != null) add(strings.format("exam.prep.pass_line", formatScore(passLine)))
        if (weakest != null) {
            add(strings.format("exam.prep.weakest", partLabel(weakest.part, strings)))
        }
    }
    return items.joinToString(strings["exam.prep.separator"])
}

/** 标题小行（分项练习 / 考纲覆盖 / 模考 / 近 4 周）。 */
@Composable
internal fun SectionTitle(text: String) {
    val t = LocalTokens.current
    EText(text = text, style = TextStyles.H2, color = t.colors.ink, maxLines = 1)
}

/** 40dp 图标块（原型 .ico）：token 中圆角、22dp 单色图标。 */
@Composable
internal fun IconBlock(icon: ImageVector, tint: Color, background: Color) {
    val t = LocalTokens.current
    Box(
        Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(t.radii.md))
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        EIcon(icon, tint, size = 22.dp)
    }
}

private const val ON_BRAND_SOFT = 0.85f
private const val GAUGE_TRACK = 0.3f
private val HeroScoreStyle = TextStyles.PageTitle.copy(
    fontSize = 40.sp,
    lineHeight = 42.sp,
    fontWeight = FontWeight.Black,
)
private val GaugeHeight = 20.dp
private val GaugeBarHeight = 12.dp
private val GaugeMarkerWidth = 3.dp

