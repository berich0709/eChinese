package com.echinese.feature.exam.result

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.SectionTitle
import com.echinese.core.designsystem.components.button.ExamButton
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.exam.Paper
import com.echinese.engine.exam.api.ExamResult
import com.echinese.engine.exam.api.SheetCell

private const val LABEL_SEPARATOR = " · "
private const val SCORE_MAX_ALPHA = 0.6f
private const val META_ALPHA = 0.7f
private const val DISABLED_ALPHA = 0.4f

private val ScoreStyle = TextStyles.PageTitle.copy(
    fontSize = 68.sp,
    lineHeight = 70.sp,
    fontWeight = FontWeight.Black,
)
private val ScoreMaxStyle = TextStyles.Title.copy(
    fontSize = 22.sp,
    lineHeight = 28.sp,
    fontWeight = FontWeight.Bold,
)

/**
 * 成绩报告（原型 #s-exam-result）：深蓝头部（总分 / 及格状态 / 试卷信息）、分部得分、作答详情，
 * 以及薄弱点、AI 复盘、查看解析三个入口。数据整理全部在 [resultSectionScores] / [answerSections] 里，
 * 本页只负责渲染。[onBack] 返回考试列表；三个入口本轮只保留回调，查看解析置灰（回看模式由后续卡实现）。
 */
@Composable
internal fun ExamResultScreen(
    result: ExamResult,
    paper: Paper,
    sheet: List<SheetCell>,
    onBack: () -> Unit,
    onWeakPoints: () -> Unit = {},
    onAiReview: () -> Unit = {},
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val sectionScores = remember(paper, result, sheet, s.lang) {
        resultSectionScores(paper, result, sheet, s.lang)
    }
    val details = remember(paper, sheet, result.items, result.pendingItemIds, s.lang) {
        answerSections(paper, sheet, result.items, result.pendingItemIds.toSet(), s.lang)
    }
    Column(Modifier.fillMaxSize().background(t.colors.bg)) {
        ResultHero(paper = paper, result = result, lang = s.lang, onBack = onBack)
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(
                start = t.spacing.page,
                end = t.spacing.page,
                bottom = t.spacing.xxl,
            ),
        ) {
            item { SectionTitle(s["exam.result.sections"]) }
            item { ResultSectionsCard(sectionScores) }
            item { SectionTitle(s["exam.result.detail"]) }
            item { ResultDetailsCard(details) }
            item { SectionTitle(s["exam.result.weak"]) }
            item { ResultActions(onWeakPoints = onWeakPoints, onAiReview = onAiReview) }
        }
    }
}

@Composable
private fun ResultHero(paper: Paper, result: ExamResult, lang: LangCode, onBack: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(t.colors.exam, t.colors.exam2)))
            .statusBarsPadding()
            .padding(start = t.spacing.page, end = t.spacing.page, bottom = t.spacing.xxl),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                icon = EIcons.ChevL,
                contentDescription = s["exam.result.back"],
                onClick = onBack,
                tint = t.colors.onBrand,
            )
            EText(
                text = s["exam.result.title"],
                modifier = Modifier.weight(1f),
                style = TextStyles.Title,
                color = t.colors.onBrand,
                align = TextAlign.Center,
                maxLines = 1,
            )
            Spacer(Modifier.size(40.dp))
        }
        Row(
            Modifier.fillMaxWidth().padding(top = t.spacing.lg),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.Bottom,
        ) {
            EText(result.total.toString(), style = ScoreStyle, color = t.colors.onBrand, maxLines = 1)
            EText(
                text = "/ ${result.totalMax}",
                modifier = Modifier.padding(start = t.spacing.xs, bottom = t.spacing.xs),
                style = ScoreMaxStyle,
                color = t.colors.onBrand.copy(alpha = SCORE_MAX_ALPHA),
                maxLines = 1,
            )
        }
        ResultPassPill(
            passed = result.passed,
            passLine = paper.scoring.passLine,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = t.spacing.md),
        )
        EText(
            text = heroMeta(paper, result, lang, s.format("exam.result.minutes", durationMinutes(result.durationSec))),
            modifier = Modifier.fillMaxWidth().padding(top = t.spacing.sm),
            style = TextStyles.Small,
            color = t.colors.onBrand.copy(alpha = META_ALPHA),
            align = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/** 头部副标题：等级 · 试卷标题 · 用时；缺哪个就省略哪个。 */
private fun heroMeta(paper: Paper, result: ExamResult, lang: LangCode, minutes: String): String = buildList {
    paper.level?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
    paper.title[lang].trim().takeIf { it.isNotEmpty() }?.let(::add)
    if (result.durationSec > 0) add(minutes)
}.joinToString(LABEL_SEPARATOR)

@Composable
private fun ResultPassPill(passed: Boolean?, passLine: Int?, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val ok = passed == true
    val background = if (ok) t.colors.okBg else t.colors.badBg
    val content = if (ok) t.colors.okDark else t.colors.badDark
    val label = when {
        passLine != null -> s.format(if (ok) "exam.result.pass" else "exam.result.fail", passLine)
        else -> s[if (ok) "exam.result.pass_noline" else "exam.result.fail_noline"]
    }
    Row(
        modifier
            .clip(RoundedCornerShape(t.radii.pill))
            .background(background, RoundedCornerShape(t.radii.pill))
            .padding(horizontal = t.spacing.md, vertical = t.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EIcon(if (ok) EIcons.Check else EIcons.X, content, size = 16.dp)
        EText(
            text = label,
            style = TextStyles.Small.copy(fontWeight = FontWeight.ExtraBold),
            color = content,
            maxLines = 1,
        )
    }
}

@Composable
private fun ResultActions(onWeakPoints: () -> Unit, onAiReview: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(padding = PaddingValues(t.spacing.md)) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            ExamButton(
                text = s["exam.result.weak_action"],
                onClick = onWeakPoints,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = EIcons.Practice,
            )
            ExamButton(
                text = s["exam.result.ai"],
                onClick = onAiReview,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = EIcons.Spark,
            )
            Box(Modifier.fillMaxWidth().alpha(DISABLED_ALPHA)) {
                ExamButton(
                    text = s["exam.result.review"],
                    onClick = {},
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = EIcons.Book,
                )
            }
        }
    }
}
