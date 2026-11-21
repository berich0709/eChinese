package com.echinese.engine.lesson.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.content.StepPitfall
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.lesson.LocalLessonAi
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.ui.ai.AskAiState
import com.echinese.engine.lesson.ui.ai.askAiState
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepHost

/**
 * 反馈浮层（原型 .fb）：固定在底部按钮上方，覆盖在内容上，不改变页面高度。
 * 对 / 错显示标题（按步骤序号轮换）、标准答案和这道题的讲解；待出分用中性色，不显示对错；
 * 答对时显示 XP，右上角保持「问 AI」入口（没有 AI 服务时隐藏，离线时置灰并提示）。
 */
@Composable
internal fun FeedbackPanel(
    state: LessonState,
    host: StepHost,
    xpGain: Int,
    onAskAi: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tone = feedbackTone(state.result) ?: return
    val t = LocalTokens.current
    val s = LocalStrings.current
    val ai = LocalLessonAi.current
    val online = if (ai != null) ai.online.collectAsState().value else false
    val ask = askAiState(available = ai != null, online = online)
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
    val answer = answerTextFor(state.resolution as? Resolution.Playable, graded?.detail?.get("expected"))
    val shape = RoundedCornerShape(topStart = t.radii.sheet, topEnd = t.radii.sheet)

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
                if (tone != FeedbackTone.Pending && ask != AskAiState.Hidden) {
                    Spacer(Modifier.width(t.spacing.sm))
                    AskAiEntry(
                        label = s["lesson.ask_ai"],
                        tint = when {
                            ask == AskAiState.NeedsInternet -> t.colors.muted
                            tone == FeedbackTone.Bad -> t.colors.badDark
                            else -> t.colors.brandInk
                        },
                        hint = if (ask == AskAiState.NeedsInternet) s["lesson.ai.offline_hint"] else null,
                        enabled = ask == AskAiState.Enabled,
                        onClick = {
                            host.event("ask_ai", mapOf("stepId" to state.step.id))
                            onAskAi()
                        },
                    )
                }
            }
            val explanation = state.step.explanation?.get(host.explainLang)?.takeIf { it.isNotBlank() }
            // 答对时讲解就是这道题的整句意思，紧跟在标题下；答错时先给正确答案，讲解放在答案下方。
            if (tone == FeedbackTone.Ok && explanation != null) ExplanationText(explanation)
            if (answer != null) {
                Row(verticalAlignment = Alignment.Top) {
                    EText(s["lesson.answer"], style = TextStyles.Body, color = t.colors.ink2)
                    Spacer(Modifier.width(t.spacing.xs))
                    EText(answer, style = TextStyles.Title, color = t.colors.ink, modifier = Modifier.weight(1f))
                    if (tone == FeedbackTone.Ok && xpGain > 0) {
                        Spacer(Modifier.width(t.spacing.sm))
                        XpBadge(xpGain)
                    }
                }
            } else if (tone == FeedbackTone.Ok && xpGain > 0) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { XpBadge(xpGain) }
            }
            if (tone == FeedbackTone.Bad && explanation != null) ExplanationText(explanation)
            // 答错时在正确答案与讲解之后补「印尼学员常错」：有常错数据才显示，只显示第一条。
            if (tone == FeedbackTone.Bad) {
                state.step.pitfalls.firstOrNull()?.let { PitfallBlock(it, host.explainLang) }
            }
        }
    }
}

/** 讲解 / 整句意思（原型 .fb-b）：灰字，最多 3 行，长内容省略号收尾。 */
@Composable
private fun ExplanationText(text: String) {
    EText(text, style = TextStyles.Body, color = LocalTokens.current.colors.ink2, maxLines = 3)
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

/** 浮层右上角的「问 AI」入口：打开讲解面板；离线时置灰并在下方提示需要联网。 */
@Composable
private fun AskAiEntry(
    label: String,
    tint: Color,
    hint: String?,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val t = LocalTokens.current
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(t.radii.sm))
            .semantics(mergeDescendants = true) { if (!enabled) disabled() }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = t.spacing.xs, vertical = t.spacing.xs),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = rememberVectorPainter(EIcons.Spark),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                colorFilter = ColorFilter.tint(tint),
            )
            EText(label, style = TextStyles.Small, color = tint, maxLines = 1)
        }
        if (hint != null) {
            EText(hint, style = TextStyles.Micro, color = t.colors.muted, maxLines = 1)
        }
    }
}
