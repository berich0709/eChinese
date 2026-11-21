package com.echinese.feature.profile.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.ButtonTone
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.overlay.Toast
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.v2.WeeklyReport
import com.echinese.core.platform.api.ShareService

/**
 * P25 周报：分享卡（名字 / 周次、预计分数变化、学习天数 / 时长 / 学会的词、7 天分钟条），
 * 底部「分享给家长（WhatsApp）」。
 *
 * 分享走 [ShareService]；返回 false（没有可用的分享方式）时把 shareUrl 复制到剪贴板并 Toast。
 * 文案全部来自 LocalStrings，颜色与圆角只从 LocalTokens 取。
 */
@Suppress("DEPRECATION")
@Composable
internal fun WeeklyReportScreen(
    state: WeeklyReportUiState,
    nav: Navigator,
    share: ShareService,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val clipboard = LocalClipboardManager.current
    var toast by remember { mutableStateOf<String?>(null) }
    val report = state.report
    val onShare: () -> Unit = {
        if (report == null) {
            toast = s["profile.me.report.share_unavailable"]
        } else if (!share.shareText(buildShareText(report, state.accountName, s))) {
            val url = report.shareUrl.orEmpty().trim()
            if (url.isNotBlank()) {
                clipboard.setText(AnnotatedString(url))
                toast = s["profile.me.report.share_copied"]
            } else {
                toast = s["profile.me.report.share_unavailable"]
            }
        }
    }
    Box(Modifier.fillMaxSize().background(t.colors.bg)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(
                start = t.spacing.page,
                end = t.spacing.page,
                top = t.spacing.xs,
                bottom = t.spacing.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            item(key = "report-top") { ReportTopBar(nav) }
            when {
                !state.loaded -> item(key = "report-loading") { Spacer(Modifier.size(1.dp)) }
                report == null -> item(key = "report-empty") {
                    EText(
                        text = s["profile.me.report.empty"],
                        modifier = Modifier.fillMaxWidth().padding(top = t.spacing.xl),
                        style = TextStyles.Body,
                        color = t.colors.muted,
                        align = TextAlign.Center,
                    )
                }

                else -> {
                    item(key = "report-hero") { ReportHero(report, state.accountName) }
                    item(key = "report-stats") { ReportStats(report) }
                    item(key = "report-bars") { ReportBarsCard(report) }
                    item(key = "report-share") {
                        PrimaryButton(
                            text = s["profile.me.report.share"],
                            onClick = onShare,
                            tone = ButtonTone.Ok,
                            icon = EIcons.WhatsApp,
                        )
                    }
                    item(key = "report-tip") {
                        EText(
                            text = s["profile.me.report.tip"],
                            modifier = Modifier.fillMaxWidth(),
                            style = TextStyles.Small,
                            color = t.colors.muted,
                            align = TextAlign.Center,
                        )
                    }
                }
            }
        }
        Toast(
            message = toast.orEmpty(),
            visible = toast != null,
            onDismiss = { toast = null },
        )
    }
}

/** 顶部返回 + 居中标题（原型 topBar）。 */
@Composable
private fun ReportTopBar(nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            icon = EIcons.ChevL,
            contentDescription = s["profile.me.report.back"],
            onClick = { nav.back() },
        )
        EText(
            text = s["profile.me.report.title"],
            modifier = Modifier.weight(1f),
            style = TextStyles.H2,
            color = t.colors.ink,
            align = TextAlign.Center,
            maxLines = 1,
        )
        Spacer(Modifier.size(TopBarActionSize))
    }
}

/** 品牌色分享卡：名字 / 周次、大号分数变化、预计分数与及格线。 */
@Composable
private fun ReportHero(report: WeeklyReport, accountName: String) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val name = reportName(report, accountName, s)
    val weekNo = weekNumber(report.week)
    val hero = if (weekNo != null) {
        s.format("profile.me.report.hero", name, levelText(report.level), weekNo)
    } else {
        s.format("profile.me.report.hero_no_week", name, levelText(report.level))
    }
    ECard(
        modifier = Modifier.fillMaxWidth(),
        background = t.colors.brand,
        borderColor = t.colors.brand,
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.xl, vertical = t.spacing.lg),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            EText(
                text = hero,
                modifier = Modifier.fillMaxWidth(),
                style = TextStyles.Small,
                color = t.colors.onBrand,
                align = TextAlign.Center,
            )
            Row(
                modifier = Modifier.padding(top = t.spacing.xs),
                verticalAlignment = Alignment.Bottom,
            ) {
                EText(
                    text = signedInt(reportDelta(report)),
                    style = ReportDeltaStyle,
                    color = t.colors.onBrand,
                    maxLines = 1,
                )
                EText(
                    text = s["profile.me.report.unit"],
                    modifier = Modifier.padding(start = t.spacing.xs, bottom = UnitBaseline),
                    style = TextStyles.Title,
                    color = t.colors.onBrand,
                    maxLines = 1,
                )
            }
            EText(
                text = reportScoreLine(report, s),
                modifier = Modifier.fillMaxWidth().padding(top = t.spacing.xs),
                style = TextStyles.Small,
                color = t.colors.onBrand,
                align = TextAlign.Center,
            )
        }
    }
}

/** 三个数字卡：学习天数、时长、学会的词。 */
@Composable
private fun ReportStats(report: WeeklyReport) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        ReportStat(
            label = s["profile.me.report.stat.study"],
            value = s.format("profile.me.report.days", report.studyDays.coerceAtLeast(0)),
            modifier = Modifier.weight(1f),
        )
        ReportStat(
            label = s["profile.me.report.stat.minutes"],
            value = s.format("profile.me.report.minutes", report.minutes.coerceAtLeast(0)),
            modifier = Modifier.weight(1f),
        )
        ReportStat(
            label = s["profile.me.report.stat.words"],
            value = s.format("profile.me.report.words", report.newWords.coerceAtLeast(0)),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ReportStat(label: String, value: String, modifier: Modifier) {
    val t = LocalTokens.current
    ECard(
        modifier = modifier,
        borderColor = t.colors.line,
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = t.spacing.sm, vertical = t.spacing.md),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            EText(text = label, style = TextStyles.Micro, color = t.colors.muted, maxLines = 1)
            EText(text = value, style = TextStyles.Title, color = t.colors.ink, maxLines = 1)
        }
    }
}

/** 7 天分钟条：与「我的」的本周记录同一套柱子。 */
@Composable
private fun ReportBarsCard(report: WeeklyReport) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.md),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            EText(
                text = s["profile.me.report.bars"],
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 1,
            )
            WeekBars(reportBars(report.dailyMinutes), highlightToday = false)
        }
    }
}

private val ReportDeltaStyle = TextStyles.PageTitle.copy(fontSize = 40.sp, lineHeight = 44.sp)
private val UnitBaseline = 6.dp
private val TopBarActionSize = 40.dp
