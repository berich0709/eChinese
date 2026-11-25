package com.echinese.feature.learn.study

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.LinearBar
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.study.TodayKind
import com.echinese.core.model.study.TodayReason

/** 预计分数卡（品牌色）：大号 total / totalMax、带及格线标记的进度条、本周增量；点卡片去分数详情。 */
@Composable
internal fun ScoreCard(estimate: ScoreEstimate?, weekGain: Int?, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        background = t.colors.brand,
        borderColor = t.colors.brand,
        radius = t.radii.xxl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                EText(
                    text = if (estimate?.isEstimate == false) s["learn.study.score.exact"] else s["learn.study.score.estimate"],
                    modifier = Modifier.weight(1f),
                    style = TextStyles.Small,
                    color = t.colors.onBrand.copy(alpha = ON_BRAND_SOFT_ALPHA),
                    maxLines = 1,
                )
                if (weekGain != null) WeekChip(weekGain)
            }
            if (estimate == null) {
                EText(
                    text = s["learn.study.score.empty"],
                    modifier = Modifier.padding(top = t.spacing.sm),
                    style = TextStyles.Body,
                    color = t.colors.onBrand,
                )
            } else {
                ScoreValue(estimate)
                ScoreGauge(progress = scoreFraction(estimate), pass = passFraction(estimate))
                PassLineText(estimate)
            }
        }
    }
}

/** 大号分数：40sp 黑色字重，右上角「/ 300」略小、略透明（原型 .score）。 */
@Composable
private fun ScoreValue(estimate: ScoreEstimate) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(verticalAlignment = Alignment.Bottom) {
        EText(
            text = formatScore(estimate.total),
            style = ScoreValueStyle,
            color = t.colors.onBrand,
            maxLines = 1,
        )
        EText(
            text = s.format("learn.study.score.max", formatScore(estimate.totalMax)),
            modifier = Modifier.padding(start = t.spacing.xs, bottom = t.spacing.xs),
            style = TextStyles.Title,
            color = t.colors.onBrand.copy(alpha = ON_BRAND_SOFT_ALPHA),
            maxLines = 1,
        )
    }
}

/** 分数进度条 + 金色及格线标记（原型 .gauge u）；没有及格线时只画进度。 */
@Composable
private fun ScoreGauge(progress: Float, pass: Float?) {
    val t = LocalTokens.current
    BoxWithConstraints(Modifier.fillMaxWidth().height(GaugeHeight)) {
        LinearBar(
            progress = progress,
            modifier = Modifier.align(Alignment.CenterStart).fillMaxWidth(),
            height = GaugeBarHeight,
            color = t.colors.onBrand,
            trackColor = t.colors.onBrand.copy(alpha = GAUGE_TRACK_ALPHA),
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

/** 及格线说明：没及格显示「及格约 X · 还差 Y 分」，已过线显示「已超过及格线」。 */
@Composable
private fun PassLineText(estimate: ScoreEstimate) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val passLine = estimate.passLine ?: return
    val gap = scoreGap(estimate) ?: return
    val text = if (gap > 0) {
        s.format("learn.study.score.pass", formatScore(passLine), gap)
    } else {
        s["learn.study.score.passed"]
    }
    EText(
        text = text,
        style = TextStyles.Small,
        color = t.colors.onBrand.copy(alpha = ON_BRAND_SOFT_ALPHA),
    )
}

/** 本周增量标签：白色半透明底，负增长也显示（本周 -3）。 */
@Composable
private fun WeekChip(gain: Int) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Box(
        Modifier
            .clip(CircleShape)
            .background(t.colors.onBrand.copy(alpha = WEEK_CHIP_ALPHA))
            .padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
    ) {
        EText(
            text = s.format("learn.study.score.week", signedGain(gain)),
            style = TextStyles.Micro,
            color = t.colors.onBrand,
            maxLines = 1,
        )
    }
}

/** 今天卡：分钟数、预计提分、各段清单和主按钮；计划为空时显示「今天的任务完成了」。 */
@Composable
internal fun TodayCard(today: TodayCardUi, onStart: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val lang = s.lang
    val rows = remember(today.parts, lang) { today.parts.mapNotNull { part -> todayPartText(part, lang, s) } }
    ECard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = t.colors.brand,
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                EText(
                    text = if (today.done) {
                        s["learn.study.today.title_done"]
                    } else {
                        s.format("learn.study.today.title", today.minutes)
                    },
                    modifier = Modifier.weight(1f),
                    style = TextStyles.Title,
                    color = t.colors.ink,
                    maxLines = 1,
                )
                if (!today.done) {
                    Chip(
                        text = s.format("learn.study.today.gain", formatGain(today.expectedGain)),
                        tone = ChipTone.Brand,
                    )
                }
            }
            if (today.done) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
                ) {
                    EIcon(EIcons.Check, t.colors.ok, size = 18.dp)
                    EText(text = s["learn.study.today.done"], style = TextStyles.Body, color = t.colors.okDark)
                }
            } else {
                rows.forEachIndexed { index, text ->
                    Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                        NumberBadge(index + 1)
                        EText(text = text, style = TextStyles.Body, color = t.colors.ink2)
                    }
                }
                PrimaryButton(
                    text = s["learn.study.today.start"],
                    onClick = onStart,
                    modifier = Modifier.padding(top = t.spacing.xs),
                )
            }
        }
    }
}

/** 段序号：品牌浅色圆底 + 数字，代替原型里的 ①②③（不写死字符）。 */
@Composable
private fun NumberBadge(number: Int) {
    val t = LocalTokens.current
    Box(
        Modifier.size(NumberBadgeSize).clip(CircleShape).background(t.colors.brandSoft),
        contentAlignment = Alignment.Center,
    ) {
        EText(text = number.toString(), style = TextStyles.Micro, color = t.colors.brandInk, maxLines = 1)
    }
}

/**
 * 一段今日计划的文案：复习（题数 + 原因）、课环节（第 k 课 · 环节名）、提分练习（题数 · 题型名）。
 * 数据缺字段时回退到服务端给的内容标题；仍为空返回 null（这一行不渲染）。
 */
internal fun todayPartText(part: TodayPartUi, lang: LangCode, strings: Strings): String? = when (part.kind) {
    TodayKind.REVIEW -> {
        val detail = when (part.reason) {
            TodayReason.DUE -> strings["learn.study.today.reason.due"]
            TodayReason.WRONG -> strings["learn.study.today.reason.wrong"]
            else -> null
        }
        if (detail == null) {
            strings.format("learn.study.today.review", part.itemCount)
        } else {
            strings.format("learn.study.today.review_combo", part.itemCount, detail)
        }
    }
    TodayKind.LESSON_SECTION -> {
        val section = sectionLabel(part.sectionKind, strings)
        when {
            part.lessonOrder != null && section != null ->
                strings.format("learn.study.today.lesson", part.lessonOrder, section)
            section != null -> section
            else -> part.title[lang].ifBlank { null }
        }
    }
    TodayKind.DRILL -> {
        val qtype = part.qtypeName?.get(lang).orEmpty()
        if (qtype.isBlank()) {
            strings.format("learn.study.today.drill", part.itemCount)
        } else {
            strings.format("learn.study.today.drill_qtype", part.itemCount, qtype)
        }
    }
    else -> part.title[lang].ifBlank { null }
}

private fun signedGain(gain: Int): String = if (gain >= 0) "+$gain" else gain.toString()

private const val ON_BRAND_SOFT_ALPHA = 0.85f
private const val GAUGE_TRACK_ALPHA = 0.3f
private const val WEEK_CHIP_ALPHA = 0.2f
private val ScoreValueStyle = TextStyles.PageTitle.copy(
    fontSize = 40.sp,
    lineHeight = 42.sp,
    fontWeight = FontWeight.Black,
)
private val GaugeHeight = 20.dp
private val GaugeBarHeight = 12.dp
private val GaugeMarkerWidth = 3.dp
private val NumberBadgeSize = 20.dp
