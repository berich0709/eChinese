package com.echinese.feature.profile.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.study.WeeklyReport

/*
 * P25 周报的可分享卡片（需求池 16）。
 *
 * 固定 360×450dp（4:5，Instagram 友好），内容和样式只来自 [WeeklyShareCardUi]；
 * 记录成 GraphicsLayer 后由 WeeklyReportScreen 导出像素走系统分享。
 */

/** 分享卡上的一个数字（学习天数 / 时长 / 学会的词）。 */
internal data class WeeklyShareStatUi(val label: String, val value: String)

/** 周报分享卡的全部展示数据；界面只渲染它，文案在 [weeklyShareCardUi] 里拼好。 */
internal data class WeeklyShareCardUi(
    val title: String,
    val delta: String,
    val unit: String,
    val scoreLine: String,
    val stats: List<WeeklyShareStatUi>,
    val bars: List<DayBarUi>,
    val brand: String,
    val link: String,
    val tagline: String,
)

/** 周报 → 分享卡数据：标题（名字 / 等级 / 周次）、提分、分数行、三个数字、7 天分钟与页脚。 */
internal fun weeklyShareCardUi(
    report: WeeklyReport,
    accountName: String,
    strings: Strings,
): WeeklyShareCardUi {
    val name = reportName(report, accountName, strings)
    val weekNo = weekNumber(report.week)
    val title = if (weekNo != null) {
        strings.format("profile.me.report.hero", name, levelText(report.level), weekNo)
    } else {
        strings.format("profile.me.report.hero_no_week", name, levelText(report.level))
    }
    return WeeklyShareCardUi(
        title = title,
        delta = signedInt(reportDelta(report)),
        unit = strings["profile.me.report.unit"],
        scoreLine = reportScoreLine(report, strings),
        stats = listOf(
            WeeklyShareStatUi(
                label = strings["profile.me.report.stat.study"],
                value = strings.format("profile.me.report.days", report.studyDays.coerceAtLeast(0)),
            ),
            WeeklyShareStatUi(
                label = strings["profile.me.report.stat.minutes"],
                value = strings.format("profile.me.report.minutes", report.minutes.coerceAtLeast(0)),
            ),
            WeeklyShareStatUi(
                label = strings["profile.me.report.stat.words"],
                value = strings.format("profile.me.report.words", report.newWords.coerceAtLeast(0)),
            ),
        ),
        bars = reportBars(report.dailyMinutes),
        brand = strings["profile.me.share.card.brand"],
        link = strings["profile.me.share.card.link"],
        tagline = strings["profile.me.share.card.tagline"],
    )
}

/**
 * 品牌色周报卡：昵称 + 等级 / 周次、提分大字、预计分数、三项数字、每天分钟柱、eChinese 页脚。
 *
 * 卡片通过 [layer] 记录下来，分享按钮取 [GraphicsLayer.toImageBitmap] 导出；平时也画这个图层，
 * 保证屏幕上的卡与分享出去的图完全一致。
 */
@Composable
internal fun WeeklyShareCard(
    data: WeeklyShareCardUi,
    layer: GraphicsLayer,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.card)
    Box(
        modifier
            .width(CardWidth)
            .height(CardHeight)
            .drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .clip(shape)
                .background(t.colors.brand)
                .padding(horizontal = t.spacing.xxl, vertical = t.spacing.xxl),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                EText(
                    text = data.title,
                    modifier = Modifier.fillMaxWidth(),
                    style = TextStyles.Small,
                    color = t.colors.onBrand.copy(alpha = HeaderAlpha),
                    maxLines = 2,
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    EText(
                        text = data.delta,
                        style = DeltaStyle,
                        color = t.colors.onBrand,
                        maxLines = 1,
                    )
                    EText(
                        text = data.unit,
                        modifier = Modifier.padding(start = t.spacing.xs, bottom = UnitBaseline),
                        style = TextStyles.Title,
                        color = t.colors.onBrand,
                        maxLines = 1,
                    )
                }
                EText(
                    text = data.scoreLine,
                    modifier = Modifier.fillMaxWidth(),
                    style = TextStyles.Small,
                    color = t.colors.onBrand.copy(alpha = HeaderAlpha),
                    maxLines = 2,
                )
            }
            Spacer(Modifier.height(t.spacing.lg))
            ShareStats(data.stats)
            Spacer(Modifier.height(t.spacing.lg))
            ShareBars(data.bars)
            Spacer(Modifier.weight(1f))
            ShareFooter(data.brand, data.link, data.tagline)
        }
    }
}

/** 三个数字并排：半透明白底圆角面板，标签小字、数值大字。 */
@Composable
private fun ShareStats(stats: List<WeeklyShareStatUi>) {
    val t = LocalTokens.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.lg))
            .background(t.colors.onBrand.copy(alpha = PanelAlpha))
            .padding(horizontal = t.spacing.sm, vertical = t.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        stats.forEach { stat ->
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                EText(
                    text = stat.label,
                    style = TextStyles.Micro,
                    color = t.colors.onBrand.copy(alpha = MutedAlpha),
                    align = TextAlign.Center,
                    maxLines = 1,
                )
                EText(
                    text = stat.value,
                    style = TextStyles.Title,
                    color = t.colors.onBrand,
                    align = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 7 天分钟柱：与「我的」的本周记录同一套高度算法，颜色换成品牌底上的白色。 */
@Composable
private fun ShareBars(bars: List<DayBarUi>) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val maxMinutes = bars.maxOfOrNull { it.minutes } ?: 0
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        EText(
            text = s["profile.me.report.bars"],
            style = TextStyles.Micro,
            color = t.colors.onBrand.copy(alpha = MutedAlpha),
            maxLines = 1,
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
            verticalAlignment = Alignment.Bottom,
        ) {
            bars.forEachIndexed { index, bar ->
                Column(
                    Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
                ) {
                    Box(
                        Modifier.fillMaxWidth().height(BarArea),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(BarWidth)
                                .height(barHeight(bar.minutes, maxMinutes))
                                .clip(RoundedCornerShape(t.radii.xs))
                                .background(
                                    t.colors.onBrand.copy(
                                        alpha = if (bar.minutes > 0) BarAlpha else EmptyBarAlpha,
                                    ),
                                ),
                        )
                    }
                    EText(
                        text = s["ds.weekday.${index + 1}"],
                        modifier = Modifier.fillMaxWidth(),
                        style = TextStyles.Micro,
                        color = t.colors.onBrand.copy(alpha = MutedAlpha),
                        align = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** 页脚：品牌字标 + 短链接 + 家长提示，上方一条半透明分隔线。 */
@Composable
private fun ShareFooter(brand: String, link: String, tagline: String) {
    val t = LocalTokens.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(LineHeight)
                .background(t.colors.onBrand.copy(alpha = LineAlpha)),
        )
        Row(
            Modifier.fillMaxWidth().padding(top = t.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EText(text = brand, style = TextStyles.H2, color = t.colors.onBrand, maxLines = 1)
            Spacer(Modifier.weight(1f))
            EText(
                text = link,
                style = TextStyles.Small,
                color = t.colors.onBrand.copy(alpha = HeaderAlpha),
                maxLines = 1,
            )
        }
        EText(
            text = tagline,
            style = TextStyles.Micro,
            color = t.colors.onBrand.copy(alpha = MutedAlpha),
            maxLines = 1,
        )
    }
}

/** 4:5 分享卡尺寸（dp）：Instagram 信息流裁剪友好。 */
internal val CardWidth = 360.dp
internal val CardHeight = 450.dp

private val DeltaStyle = TextStyles.PageTitle.copy(fontSize = 56.sp, lineHeight = 60.sp)
private val UnitBaseline = 10.dp
private val BarArea = 52.dp
private val MinBarHeight = 6.dp
private val ZeroBarHeight = 3.dp
private val LineHeight = 1.dp
private const val BarWidth = 0.62f
private const val HeaderAlpha = 0.86f
private const val MutedAlpha = 0.68f
private const val PanelAlpha = 0.12f
private const val BarAlpha = 0.9f
private const val EmptyBarAlpha = 0.22f
private const val LineAlpha = 0.24f

/** 柱高：按最大值等比缩放到 [BarArea]；有记录至少 6dp，没记录 3dp（与周报卡一致）。 */
private fun barHeight(minutes: Int, maxMinutes: Int): Dp {
    if (minutes <= 0) return ZeroBarHeight
    if (maxMinutes <= 0) return MinBarHeight
    val fraction = minutes.toFloat() / maxMinutes
    return (BarArea * fraction).coerceAtLeast(MinBarHeight)
}
