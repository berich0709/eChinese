package com.echinese.engine.lesson.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.mascot.ChimeMascot
import com.echinese.core.designsystem.components.mascot.ChimeMood
import com.echinese.core.designsystem.components.mascot.ChimePose
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.AiSlot
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.ai.AiSlots
import com.echinese.core.model.play.StepPitfall
import com.echinese.core.model.play.StepTarget
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepHost

/**
 * 反馈浮层（原型 .fb）：固定在底部按钮上方，覆盖在内容上，不改变页面高度。
 * 对 / 错显示标题（按步骤序号轮换）和这道题的讲解；答错再列标准答案，答对不重复列答案。
 * 待出分用中性色，不显示对错；答对时显示 XP。
 *
 * AI 插槽（sop/19 第 08 节）：标准讲解下方放 `step.after_answer` 插槽，开关、生成、失败都由宿主决定；
 * 这一层只负责「报错」和「这题不懂」两个小按钮。「报错」记一条本地学习事件；
 * 「这题不懂」把插槽 payload 的 expand 置 true，宿主跳过入口直接请求（详情见 FeedbackAi.kt）。
 */
@Composable
internal fun FeedbackPanel(
    state: LessonState,
    host: StepHost,
    xpGain: Int,
    modifier: Modifier = Modifier,
) {
    val tone = feedbackTone(state.result) ?: return
    val step = state.step ?: return
    val t = LocalTokens.current
    val s = LocalStrings.current
    val graded = state.result as? ScoreResult.Graded
    val background = when (tone) {
        FeedbackTone.Ok -> t.colors.okBg
        FeedbackTone.Bad -> t.colors.badBg
        FeedbackTone.Pending -> t.colors.card
    }
    val ink = when (tone) {
        FeedbackTone.Ok -> t.colors.okDark
        FeedbackTone.Bad -> t.colors.badDark
        FeedbackTone.Pending -> t.colors.ink
    }
    val accent = when (tone) {
        FeedbackTone.Ok -> t.colors.ok
        FeedbackTone.Bad -> t.colors.bad
        FeedbackTone.Pending -> t.colors.muted
    }
    val icon = when (tone) {
        FeedbackTone.Ok -> EIcons.Check
        FeedbackTone.Bad -> EIcons.X
        FeedbackTone.Pending -> EIcons.Clock
    }
    // 答对时讲解已经说明意思，不再重复列正确答案；答错才显示（布尔答案显示「对 / 错」）。
    // 待出分没有 detail.expected，保持不显示答案。
    val answer = if (tone == FeedbackTone.Ok) {
        null
    } else {
        answerTextFor(state.resolution as? Resolution.Playable, graded?.detail?.get("expected"), s)
    }
    val shape = RoundedCornerShape(topStart = t.radii.sheet, topEnd = t.radii.sheet)
    // 「这题不懂」只影响这一个插槽：换题自动归零。
    var explainNow by remember(step.id) { mutableStateOf(false) }

    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background, shape)
            .then(if (tone == FeedbackTone.Pending) Modifier.border(1.dp, t.colors.line, shape) else Modifier)
            .padding(horizontal = t.spacing.xl, vertical = t.spacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).background(accent, CircleShape), contentAlignment = Alignment.Center) {
                    Image(
                        painter = rememberVectorPainter(icon),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        colorFilter = ColorFilter.tint(t.colors.onBrand),
                    )
                }
                Spacer(Modifier.width(t.spacing.sm))
                EText(feedbackTitle(s, tone, state.index), style = TextStyles.H2, color = ink, modifier = Modifier.weight(1f), maxLines = 1)
                ChimeMascot(
                    mood = when (tone) {
                        FeedbackTone.Ok -> ChimeMood.Celebrate
                        FeedbackTone.Bad -> ChimeMood.Sad
                        FeedbackTone.Pending -> ChimeMood.Thinking
                    },
                    pose = ChimePose.Peek,
                    size = 44.dp,
                    pulseKey = state.index,
                )
            }
            val explanation = step.explanation?.get(host.explainLang)?.takeIf { it.isNotBlank() }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                // 答对时讲解就是这道题的整句意思，紧跟在标题下；答错时先给正确答案，讲解放在答案下方。
                if (tone == FeedbackTone.Ok && explanation != null) ExplanationText(explanation)
                if (answer != null) {
                    Row(verticalAlignment = Alignment.Top) {
                        EText(s["lesson.answer"], style = TextStyles.Body, color = t.colors.ink2)
                        Spacer(Modifier.width(t.spacing.xs))
                        EText(answer, style = TextStyles.Title, color = t.colors.ink, modifier = Modifier.weight(1f))
                    }
                } else if (tone == FeedbackTone.Ok && xpGain > 0) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { XpBadge(xpGain) }
                }
                if (tone == FeedbackTone.Bad && explanation != null) ExplanationText(explanation)
                // 答错时在正确答案与讲解之后补「印尼学员常错」：有常错数据才显示，只显示第一条。
                if (tone == FeedbackTone.Bad) {
                    step.pitfalls.firstOrNull()?.let { PitfallBlock(it, host.explainLang) }
                }
                if (tone != FeedbackTone.Pending && step.displayTargets.isNotEmpty()) {
                    TargetsBlock(targets = step.displayTargets, explainLang = host.explainLang)
                }
                if (tone != FeedbackTone.Pending) {
                    val payload = remember(step.id, state.response, state.result, host.explainLang, explainNow) {
                        feedbackAiPayload(state, host, s, explainNow)
                    }
                    if (payload != null) AiSlot(AiSlots.STEP_AFTER_ANSWER, payload)
                }
            }
            if (tone != FeedbackTone.Pending) {
                FeedbackActions(
                    reportLabel = s["lesson.report_error"],
                    explainLabel = s["lesson.dont_get_it"],
                    onReport = { host.event(EVENT_REPORT_ERROR, mapOf("stepId" to step.id)) },
                    onExplain = { explainNow = true },
                )
            }
        }
    }
}

/** 反馈条底部的两个小按钮：「报错」（本地事件）和「这题不懂」（直接展开 AI 插槽）。 */
@Composable
private fun FeedbackActions(
    reportLabel: String,
    explainLabel: String,
    onReport: () -> Unit,
    onExplain: () -> Unit,
) {
    val t = LocalTokens.current
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Chip(text = reportLabel, tone = ChipTone.Grey, onClick = onReport)
        Chip(text = explainLabel, tone = ChipTone.Brand, onClick = onExplain)
    }
}

/** 讲解 / 整句意思（原型 .fb-b）：灰字，最多 3 行，长内容省略号收尾。 */
@Composable
private fun ExplanationText(text: String) {
    EText(text, style = TextStyles.Body, color = LocalTokens.current.colors.ink2, maxLines = 3)
}

/**
 * 答题后「考点」展示块（对齐 Web LessonView `question-targets`）：
 * 仅在课程开启 `showTargets == true` 时由上游填充 [targets]，每行展示「汉字 · 拼音 · 释义」。
 */
@Composable
private fun TargetsBlock(targets: List<StepTarget>, explainLang: LangCode) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val shape = RoundedCornerShape(t.radii.md)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(t.colors.card, shape)
            .border(1.dp, t.colors.lineSubtle, shape)
            .padding(horizontal = t.spacing.md, vertical = t.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        EText(s["lesson.targets.title"], style = TextStyles.Label, color = t.colors.brandInk, maxLines = 1)
        targets.forEach { target ->
            val gloss = target.meaning[explainLang].trim()
            val line = buildString {
                append(target.hanzi)
                if (target.pinyin.isNotBlank()) {
                    append(" · ")
                    append(target.pinyin)
                }
                if (gloss.isNotEmpty() && gloss != target.hanzi) {
                    append(" · ")
                    append(gloss)
                }
            }
            EText(line, style = TextStyles.Small, color = t.colors.ink, maxLines = 2)
        }
    }
}

/**
 * 答错反馈里的「印尼学员常错」（原型 .pit）：浅黄底、标题、✗ 错误说法 / ✓ 正确说法。
 * 常错内容来自数据的 GrammarPoint.pitfalls；note 跟随讲解语言，没有就不显示。
 */
@Composable
private fun PitfallBlock(pitfall: StepPitfall, explainLang: LangCode) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val title = s["lesson.pitfall.title"]
    val note = pitfall.note[explainLang].trim()
    val heading = if (note.isEmpty()) title else s.format("lesson.pitfall.title_note", title, note)
    val shape = RoundedCornerShape(t.radii.md)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(t.colors.goldSoft, shape)
            .padding(horizontal = t.spacing.md, vertical = t.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        EText(heading, style = TextStyles.Label, color = t.colors.ink, maxLines = 2)
        EText(s.format("lesson.pitfall.wrong", pitfall.wrong), style = TextStyles.Small, color = t.colors.ink2, maxLines = 2)
        EText(s.format("lesson.pitfall.right", pitfall.right), style = TextStyles.Small, color = t.colors.ink, maxLines = 2)
    }
}

/** 答对后的 +XP（原型 .fb-xp）：闪电图标 + 金色数字。 */
@Composable
private fun XpBadge(xpGain: Int) {
    val t = LocalTokens.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = rememberVectorPainter(EIcons.Bolt),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            colorFilter = ColorFilter.tint(t.colors.gold),
        )
        EText(LocalStrings.current.format("lesson.xp", xpGain), style = TextStyles.Title, color = t.colors.goldDark)
    }
}
