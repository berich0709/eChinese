package com.echinese.feature.practice.points

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.MiniBar
import com.echinese.core.designsystem.components.hanzi.HanziWritingBoard
import com.echinese.core.designsystem.components.hanzi.HanziWritingLabels
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.MediaRef

/*
 * P19 的卡片：例句（逐字拼音 + 点击播放）、释义 / 讲解 / 印尼语对比、常见搭配、构成的字 / 部件、
 * 笔顺、读写等级、常错、复习（掌握度条 + 下次复习）与所属课。全部用 designsystem 的组件与 token。
 */

/** 带小标题的卡片（原型 .card 里的 .m 标签 + 内容）。 */
@Composable
internal fun PointSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val t = LocalTokens.current
    ECard(
        modifier = modifier.fillMaxWidth(),
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.lg),
    ) {
        Column {
            EText(text = title, style = TextStyles.Small, color = t.colors.muted, maxLines = 1)
            Column(
                Modifier.fillMaxWidth().padding(top = t.spacing.sm),
                content = content,
            )
        }
    }
}

/** 一段文本卡片；当前讲解语言没有内容时不显示（不留空卡片）。 */
@Composable
internal fun PointTextCard(title: String, text: LocalizedText) {
    val value = text[LocalExplainLang.current]
    if (value.isBlank()) return
    PointSectionCard(title) {
        EText(text = value, style = TextStyles.Body, color = LocalTokens.current.colors.ink2)
    }
}

/** 例句卡：逐字拼音、句子（当前考点金色高亮）、翻译；有音频时整块可点播放。 */
@Composable
internal fun PointExamplesCard(examples: List<PointExampleUi>, onPlay: (MediaRef) -> Unit) {
    if (examples.isEmpty()) return
    val t = LocalTokens.current
    val s = LocalStrings.current
    PointSectionCard(s["practice.points.detail.examples"]) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.md)) {
            examples.forEach { example -> PointExampleItem(example, onPlay) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PointExampleItem(example: PointExampleUi, onPlay: (MediaRef) -> Unit) {
    val t = LocalTokens.current
    val audio = example.audio
    val translation = example.translation[LocalExplainLang.current]
    Column(
        Modifier
            .fillMaxWidth()
            .then(
                if (audio == null) {
                    Modifier
                } else {
                    Modifier.clickable(role = Role.Button) { onPlay(audio) }
                },
            )
            .padding(vertical = t.spacing.xs),
    ) {
        if (example.pinyin.isNotBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                EText(
                    text = example.pinyin,
                    style = TextStyles.Pinyin,
                    color = t.colors.brandInk,
                )
                if (audio != null) EIcon(EIcons.Speaker, t.colors.brandInk, size = 14.dp)
            }
        }
        if (example.chars.isNotEmpty()) {
            FlowRow(Modifier.fillMaxWidth()) {
                example.chars.forEach { char ->
                    EText(
                        text = char.c,
                        style = TextStyles.HanziS,
                        color = if (char.highlight) t.colors.goldDark else t.colors.ink,
                        maxLines = 1,
                    )
                }
            }
        } else if (example.text.isNotBlank()) {
            EText(text = example.text, style = TextStyles.HanziS, color = t.colors.ink)
        }
        if (translation.isNotBlank()) {
            EText(
                text = translation,
                modifier = Modifier.padding(top = t.spacing.xs),
                style = TextStyles.Small,
                color = t.colors.muted,
            )
        }
    }
}

/** 词性（量词 / 名词 …）：原型 P19 大字下的一排小标签；内容来自数据。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PointPosRow(pos: List<String>) {
    if (pos.isEmpty()) return
    val t = LocalTokens.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        pos.forEach { value -> Chip(text = value, tone = ChipTone.Prem) }
    }
}

/** 常见搭配（词）：不可点的胶囊标签。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PointCollocationsCard(collocations: List<String>) {
    if (collocations.isEmpty()) return
    val t = LocalTokens.current
    val s = LocalStrings.current
    PointSectionCard(s["practice.points.detail.collocations"]) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            collocations.forEach { collocation -> Chip(text = collocation, tone = ChipTone.Grey) }
        }
    }
}

/** 相关考点（词的字 / 字的部件）：点一下去它的词条。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PointRelatedCard(title: String, points: List<RelatedPointUi>, onPoint: (String) -> Unit) {
    if (points.isEmpty()) return
    val t = LocalTokens.current
    PointSectionCard(title) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            points.forEach { point ->
                Chip(
                    text = relatedLabel(point),
                    tone = ChipTone.Brand,
                    onClick = { onPoint(point.id) },
                )
            }
        }
    }
}

/**
 * 字的书写卡（B-7）：笔顺动画 → 描红 → 默写，三步一屏切换；没有笔顺数据（strokes 为空）时整张卡不显示。
 * 文案在这里从 LocalStrings 取好，designsystem 的 [HanziWritingBoard] 不写死任何字符串。
 */
@Composable
internal fun PointWritingCard(state: PointDetailUiState) {
    if (state.strokes.isEmpty()) return
    val s = LocalStrings.current
    PointSectionCard(s["practice.points.detail.strokes"]) {
        HanziWritingBoard(
            hanzi = state.hanzi,
            pinyin = state.pinyin,
            strokes = state.strokes,
            labels = HanziWritingLabels(
                order = s["practice.points.detail.strokes.order"],
                trace = s["practice.points.detail.strokes.trace"],
                write = s["practice.points.detail.strokes.write"],
                play = s["practice.points.detail.strokes_play"],
                traceHint = s["practice.points.detail.strokes.trace_hint"],
                writeHint = s["practice.points.detail.strokes.write_hint"],
                clear = s["practice.points.detail.strokes.clear"],
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** 字的读写等级：认读 / 书写各一个胶囊标签。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PointCharLevelCard(state: PointDetailUiState) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val levels = buildList {
        state.readLevel?.let { add(s.format("practice.points.detail.read_level", it)) }
        state.writeLevel?.let { add(s.format("practice.points.detail.write_level", it)) }
    }
    if (levels.isEmpty()) return
    PointSectionCard(s["practice.points.detail.readwrite"]) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            levels.forEach { level -> Chip(text = level, tone = ChipTone.Brand) }
        }
    }
}

/** 语法的常错：错误说法（红）、正确说法（绿）与说明。 */
@Composable
internal fun PointPitfallsCard(pitfalls: List<PointPitfallUi>) {
    if (pitfalls.isEmpty()) return
    val t = LocalTokens.current
    val s = LocalStrings.current
    PointSectionCard(s["practice.points.detail.pitfalls"]) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.md)) {
            pitfalls.forEach { pitfall ->
                Column(Modifier.fillMaxWidth()) {
                    EText(text = pitfall.wrong, style = TextStyles.Body, color = t.colors.bad)
                    EText(
                        text = pitfall.right,
                        modifier = Modifier.padding(top = t.spacing.xs),
                        style = TextStyles.Body,
                        color = t.colors.okDark,
                    )
                    val note = pitfall.note[LocalExplainLang.current]
                    if (note.isNotBlank()) {
                        EText(
                            text = note,
                            modifier = Modifier.padding(top = t.spacing.xs),
                            style = TextStyles.Small,
                            color = t.colors.muted,
                        )
                    }
                }
            }
        }
    }
}

/** 复习卡：掌握度条 + 当前状态 + 「上次答错 · 下次复习 x 天后 · 已练 N 次」。 */
@Composable
internal fun PointReviewCard(state: PointDetailUiState) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    PointSectionCard(s["practice.points.detail.review"]) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            EText(text = s["practice.points.mastery"], style = TextStyles.Small, color = t.colors.muted, maxLines = 1)
            Spacer(Modifier.weight(1f))
            EText(
                text = s.format("practice.points.percent", state.percent),
                style = TextStyles.Small,
                color = t.colors.ink,
                maxLines = 1,
            )
        }
        MiniBar(
            progress = state.mastery.toFloat(),
            modifier = Modifier.padding(top = t.spacing.xs),
            height = MasteryBarHeight,
            color = t.colors.gold,
        )
        Row(
            Modifier.padding(top = t.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            Chip(text = statusLabel(state, s), tone = statusTone(state))
            if (state.mastered) EIcon(EIcons.Check, t.colors.ok, size = 16.dp)
        }
        EText(
            text = reviewText(state, s),
            modifier = Modifier.padding(top = t.spacing.xs),
            style = TextStyles.Body,
            color = t.colors.ink2,
        )
    }
}

/** 所属课：点整行去课页（P08）。没有所属课时不显示。 */
@Composable
internal fun PointLessonCard(state: PointDetailUiState, onLesson: (String, String) -> Unit) {
    val lessonId = state.lessonId ?: return
    if (state.courseId.isEmpty()) return
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = { onLesson(state.courseId, lessonId) },
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                EText(
                    text = s["practice.points.detail.lesson"],
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 1,
                )
                EText(
                    text = s.format("practice.points.lesson", state.lessonOrder),
                    style = TextStyles.Title,
                    color = t.colors.ink,
                    maxLines = 1,
                )
            }
            EIcon(EIcons.ChevR, t.colors.muted, size = 18.dp)
        }
    }
}

/** 相关范围的胶囊文字：「碗 wǎn」；没有拼音时只显示字。 */
internal fun relatedLabel(point: RelatedPointUi): String =
    if (point.pinyin.isBlank()) point.label else "${point.label} ${point.pinyin}"

/** 掌握状态的标签；「已熟悉」优先显示（它决定不再安排复习）。 */
internal fun statusLabel(state: PointDetailUiState, strings: Strings): String =
    if (state.familiar) {
        strings["practice.points.detail.familiar_on"]
    } else {
        strings["practice.points.filter.${state.status.key}"]
    }

/** 掌握状态 → 胶囊语义：已掌握绿、薄弱金、学习中品牌色、未学灰。 */
internal fun statusTone(state: PointDetailUiState): ChipTone = when {
    state.familiar -> ChipTone.Free
    state.status == PointStatus.Mastered -> ChipTone.Free
    state.status == PointStatus.Weak -> ChipTone.Prem
    state.status == PointStatus.Learning -> ChipTone.Brand
    else -> ChipTone.Grey
}

/** 复习行：「上次答错 · 下次复习 3 天后 · 已练 4 次」（只显示有内容的段）。 */
internal fun reviewText(state: PointDetailUiState, strings: Strings): String {
    val parts = buildList {
        if (state.lastWrong) add(strings["practice.points.review.wrong"])
        add(dueLabel(state.dueDays, strings))
        if (state.reps > 0) add(strings.format("practice.points.review.reps", state.reps))
    }
    return parts.joinToString(strings["practice.points.review.separator"])
}

/** 下次复习：没有安排 / 今天 / x 天后（按设备时区的日历日）。 */
internal fun dueLabel(dueDays: Int?, strings: Strings): String = when {
    dueDays == null -> strings["practice.points.review.due_none"]
    dueDays <= 0 -> strings["practice.points.review.due_today"]
    else -> strings.format("practice.points.review.due_days", dueDays)
}

/** 掌握度条高度（原型 .mbar 10dp）。 */
private val MasteryBarHeight = 10.dp
