package com.echinese.engine.lesson.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.content.Step
import com.echinese.core.model.v2.PlayIds
import com.echinese.core.model.v2.SectionKind
import com.echinese.engine.lesson.LessonSession
import com.echinese.engine.step.api.StepPhase

/*
 * 课时页顶部的环节标签与「环节 k / n」：
 * - 环节顺序固定为课文 → 生词 → 语法 → 练习 → 小测（与 SectionKind 一致），未知环节按出现顺序排在最后；
 * - 只显示本课出现过的环节，当前高亮、已过的打勾变淡；
 * - 「环节 k / n」只在进入一个环节的第一步出现（进入时显示，开始作答 / 换到下一步后收起）。
 *
 * Step.section 是数据里的环节；v1 内容没有这个字段，整行隐藏。
 */

/** 重做课的播放 id 后缀（LessonSession / retryLesson 生成）。 */
internal const val LessonRetrySuffix = "#retry"

private const val TAG_REVIEW = "review"
private const val TAG_RETRY = "retry"

/** 已过环节的整枚标签透明度（原型 `opacity:.5`）。 */
private const val PassedAlpha = 0.5f

/** 固定环节顺序；数据里不认识的环节不在这里，排序时追加在后面。 */
internal val LessonSectionOrder: List<String> = SectionKind.ALL

internal data class SectionPosition(val number: Int, val total: Int)

internal data class SectionChip(val kind: String, val done: Boolean, val current: Boolean)

internal data class SectionLine(val kind: String, val position: SectionPosition)

/**
 * 只保留步骤里出现过的环节：按 [LessonSectionOrder] 排序、去重，不认识的环节按出现顺序排在最后。
 * 单元测试按「出现过的环节」计算序号时用这个函数；课时页拿不到整课的步骤，见 [sectionsForLesson]。
 */
internal fun lessonSections(steps: List<Step>): List<String> =
    orderSections(steps.mapNotNull { it.section })

internal fun orderSections(kinds: List<String>): List<String> {
    val present = kinds.filter { it.isNotBlank() }.distinct()
    return LessonSectionOrder.filter { it in present } + present.filter { it !in LessonSectionOrder }
}

/**
 * 由播放 id 推断本课包含哪些环节：
 * - 整课（v2:lesson:<id>:all）= 五个环节（v2 内容契约保证每课都有五个环节）；
 * - 单环节（v2:lesson:<id>:<section>）= 只有该环节；
 * - 今日计划 / 题组 / v1 课时没有整课信息，返回空，由 [sectionsForLesson] 补上当前环节。
 */
internal fun sectionsForPlayId(lessonId: String): List<String> {
    val target = PlayIds.parse(lessonId.removeSuffix(LessonRetrySuffix))
    return when (target) {
        is PlayIds.Target.Lesson -> target.section?.let(::listOf) ?: LessonSectionOrder
        else -> emptyList()
    }
}

/**
 * 课时页要显示的环节列表。已知是整课 / 单环节时用播放 id 推断；
 * 今日的环节段、题组或旧课时只有当前步骤，至少让当前环节出现在标签行里。
 */
internal fun sectionsForLesson(lessonId: String, current: String?): List<String> {
    val inferred = sectionsForPlayId(lessonId)
    val base = if (inferred.isEmpty()) listOfNotNull(current?.takeIf { it.isNotBlank() }) else inferred
    val extra = current?.takeIf { it.isNotBlank() && it !in base }
    return if (extra == null) base else orderSections(base + extra)
}

/** 当前环节在出现过的环节里的序号（1 起）与总数；当前步骤不属于任何环节时返回 null。 */
internal fun sectionPosition(sections: List<String>, current: String?): SectionPosition? {
    val kind = current ?: return null
    val index = sections.indexOf(kind)
    return if (index < 0) null else SectionPosition(index + 1, sections.size)
}

/** 环节标签行的状态：当前环节高亮，序号比它小的算已过（打勾变淡）。 */
internal fun sectionChips(sections: List<String>, current: String?): List<SectionChip> {
    val currentIndex = sections.indexOf(current)
    return sections.mapIndexed { index, kind ->
        SectionChip(kind = kind, done = currentIndex >= 0 && index < currentIndex, current = index == currentIndex)
    }
}

internal fun sectionLine(sections: List<String>, current: String?): SectionLine? {
    val kind = current ?: return null
    val position = sectionPosition(sections, kind) ?: return null
    return SectionLine(kind, position)
}

internal fun sectionLabel(strings: Strings, kind: String): String {
    val key = "lesson.section.$kind"
    val label = strings[key]
    return if (label == key) kind else label
}

/**
 * 步骤的来源标签：Step.tag 优先；重做课的步骤可能没有 tag（retryLesson 只收步骤不改 tag），
 * 播放 id 以 #retry 结尾时按之前的错题处理。不认识的来源不显示。
 */
internal fun stepSourceTag(tag: String?, lessonId: String): String? = when {
    tag == TAG_REVIEW || tag == TAG_RETRY -> tag
    lessonId.endsWith(LessonRetrySuffix) -> TAG_RETRY
    else -> null
}

/**
 * 「环节 k / n」只在进入新环节的第一步出现，作答后收起。
 * 课时页拿不到整课的步骤，因此按会话状态的前后变化判断：环节变了 → 显示；
 * 同环节换了步骤或已经判分 → 收起。续播（resumed）时不知道当前步是不是环节的第一步，首帧不显示。
 */
@Composable
internal fun rememberSectionLine(
    session: LessonSession,
    sections: List<String>,
    current: String?,
    index: Int,
    phase: StepPhase,
    resumed: Boolean,
): SectionLine? {
    val initial = if (resumed || phase == StepPhase.Checked) null else sectionLine(sections, current)
    return produceState(initial, session, sections, resumed) {
        var lastKind = current
        var lastIndex = index
        var first = true
        session.state.collect { state ->
            val kind = state.step.section
            if (first) {
                first = false
            } else if (kind != lastKind) {
                value = sectionLine(sections, kind)
            } else if (state.index != lastIndex || state.phase == StepPhase.Checked) {
                value = null
            }
            lastKind = kind
            lastIndex = state.index
        }
    }.value
}

/** 顶部环节标签行：当前环节品牌浅底，已过的打勾并变淡，未到的灰字。 */
@Composable
internal fun LessonSectionStrip(chips: List<SectionChip>, modifier: Modifier = Modifier) {
    if (chips.isEmpty()) return
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Row(
        modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        chips.forEach { chip ->
            val label = sectionLabel(strings, chip.kind)
            when {
                chip.current -> Chip(label, tone = ChipTone.Brand)
                chip.done -> EText(
                    text = "✓ $label",
                    modifier = Modifier.alpha(PassedAlpha),
                    style = TextStyles.Micro,
                    color = t.colors.muted,
                    maxLines = 1,
                )
                else -> EText(label, style = TextStyles.Micro, color = t.colors.muted, maxLines = 1)
            }
        }
    }
}

/** 「环节 k / n · 名称」一行；[line] 为 null 时不占位（不是新环节的第一步）。 */
@Composable
internal fun SectionStartLine(line: SectionLine?, modifier: Modifier = Modifier) {
    if (line == null) return
    val t = LocalTokens.current
    val strings = LocalStrings.current
    EText(
        text = strings.format(
            "lesson.section.progress",
            line.position.number,
            line.position.total,
            sectionLabel(strings, line.kind),
        ),
        modifier = modifier.fillMaxWidth().padding(horizontal = t.spacing.page),
        style = TextStyles.Small,
        color = t.colors.muted,
        maxLines = 1,
    )
}

/** 题型徽标旁的来源标签：复习（品牌浅色）/ 之前的错题（金色）。 */
@Composable
internal fun SourceTag(tag: String, modifier: Modifier = Modifier) {
    val key = when (tag) {
        TAG_REVIEW -> "lesson.tag.review"
        TAG_RETRY -> "lesson.tag.retry"
        else -> return
    }
    Chip(
        text = LocalStrings.current[key],
        modifier = modifier,
        tone = if (tag == TAG_RETRY) ChipTone.Prem else ChipTone.Brand,
    )
}
