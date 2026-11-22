package com.echinese.feature.exam.run

import com.echinese.core.model.EJson
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.MediaRef
import com.echinese.core.model.content.StemBlock
import com.echinese.core.model.exam.Group
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.ext.Position
import com.echinese.core.model.ext.TimerState

/*
 * 考试作答页的纯逻辑：计时显示、底部按钮切换、分部题号、材料音频拆分。
 * 不读 Compose、不读数据层，方便在 commonTest 里直接覆盖边界情况。
 */

internal const val AUDIO_STEM_TYPE = "audio"
private const val LABEL_SEPARATOR = " · "

/** 底部主按钮的动作：继续下一题、交本分部、交整卷。 */
internal enum class ExamFooterAction { Next, SubmitSection, Submit }

/** 试卷里所有有效题目位置（空题组 / 空分部不占位置），与 ExamSession 的题号顺序一致。 */
internal fun positionsOf(paper: Paper): List<Position> = buildList {
    paper.sections.forEachIndexed { sectionIndex, section ->
        section.groups.forEachIndexed { groupIndex, group ->
            group.items.indices.forEach { itemIndex ->
                add(Position(sectionIndex, groupIndex, itemIndex))
            }
        }
    }
}

/** 当前题的下一个动作；最后一题交卷，分部最后一题交本部分，其余下一题。 */
internal fun footerAction(paper: Paper, position: Position, sectionSubmit: Boolean = true): ExamFooterAction {
    val positions = positionsOf(paper)
    val index = positions.indexOf(position)
    if (index < 0) return ExamFooterAction.Next
    if (index == positions.lastIndex) return ExamFooterAction.Submit
    // 不按分部交卷的策略（自由翻页）跨分部直接下一题
    return if (!sectionSubmit || positions[index + 1].section == position.section) {
        ExamFooterAction.Next
    } else {
        ExamFooterAction.SubmitSection
    }
}

/** 整卷第一题没有上一题；其余题都可以尝试上一题（跨分部是否允许由引擎的翻页策略决定）。 */
internal fun previousEnabled(paper: Paper, position: Position): Boolean =
    positionsOf(paper).indexOf(position) > 0

/** 「第 N 部分」的 N：用分部序号（从 1 开始），与分部内的题组序号无关。 */
internal fun partNumber(position: Position): Int = position.section + 1

/** 本分部内第几题（从 1 开始）；位置不在试卷里时退回 1。 */
internal fun sectionQuestionNumber(paper: Paper, position: Position): Int {
    val positions = positionsOf(paper)
    val index = positions.indexOf(position)
    if (index < 0) return 1
    val section = positions[index].section
    return positions.take(index + 1).count { it.section == section }
}

/** 本分部题目总数。 */
internal fun sectionItemCount(paper: Paper, sectionIndex: Int): Int =
    positionsOf(paper).count { it.section == sectionIndex }

/** 整卷题目总数。 */
internal fun totalItemCount(paper: Paper): Int = positionsOf(paper).size

/** 某分部第一题的位置；分部为空时返回 null。 */
internal fun firstPositionOfSection(paper: Paper, sectionIndex: Int): Position? =
    positionsOf(paper).firstOrNull { it.section == sectionIndex }

/** 倒计时文本：分不补零、秒补两位（45 → 0:45，754 → 12:34）。 */
internal fun formatCountdown(remainingSec: Int): String {
    val total = remainingSec.coerceAtLeast(0)
    return "${total / 60}:${(total % 60).toString().padStart(2, '0')}"
}

/** 剩余一分钟（含 60 秒）变红。 */
internal fun isLastMinute(remainingSec: Int): Boolean = remainingSec <= 60

/** untimed 试卷没有倒计时条目，头部不显示计时胶囊。 */
internal fun hasCountdown(timer: TimerState): Boolean = timer.remainingSec.containsKey(timer.activeKey)

/** 底部主按钮的文案键，三语表里一一对应。 */
internal fun footerLabelKey(action: ExamFooterAction): String = when (action) {
    ExamFooterAction.Next -> "exam.run.next"
    ExamFooterAction.SubmitSection -> "exam.run.submit_section"
    ExamFooterAction.Submit -> "exam.run.submit"
}

/** 分部标签：中文标题 · 界面语言标题；两种语言相同时只显示一次。 */
internal fun sectionTabLabel(title: LocalizedText, lang: LangCode): String {
    val zh = title[Langs.ZH].trim()
    val localized = title[lang].trim()
    return when {
        zh.isEmpty() -> localized
        localized.isEmpty() || localized == zh -> zh
        else -> "$zh$LABEL_SEPARATOR$localized"
    }
}

/** 头部标题：等级 · 试卷标题（缺哪个就省略哪个）；标题已经含级别时不再重复拼级别。 */
internal fun paperHeading(paper: Paper, lang: LangCode): String {
    val level = paper.level?.trim().orEmpty()
    val title = paper.title[lang].trim()
    return when {
        title.isEmpty() -> level
        level.isEmpty() || title.contains(level, ignoreCase = true) -> title
        else -> "$level$LABEL_SEPARATOR$title"
    }
}

/** 题号 + 题干指令；没有指令时只显示题号。 */
internal fun questionLabel(number: Int, instruction: String?): String {
    val text = instruction?.trim().orEmpty()
    return if (text.isEmpty()) "$number." else "$number. $text"
}

/** 题组材料里的普通题干块（音频由本页单独画音频条）。 */
internal fun materialWithoutAudio(group: Group): List<StemBlock> =
    group.material.filterNot { it.type == AUDIO_STEM_TYPE }

/** 题组材料里的音频块。 */
internal fun materialAudio(group: Group): List<StemBlock> =
    group.material.filter { it.type == AUDIO_STEM_TYPE }

/** 从音频题干块里解析媒体引用；格式不合法时返回 null，页面跳过该条而不是崩溃。 */
internal fun materialAudioRef(block: StemBlock): MediaRef? {
    val element = block.data["audio"] ?: return null
    return runCatching { EJson.decodeFromJsonElement(MediaRef.serializer(), element) }.getOrNull()
}
