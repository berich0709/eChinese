package com.echinese.feature.exam.sheet

import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.ext.Position
import com.echinese.engine.exam.api.ItemMark
import com.echinese.engine.exam.api.SheetCell
import com.echinese.engine.exam.navigation.ForwardOnlyNavigation
import com.echinese.feature.exam.run.sectionTabLabel

/*
 * 答题卡的纯逻辑：格子状态、分部锁定、未答数量和底部按钮文案。
 * 不读 Compose、不读会话状态，方便在 commonTest 里直接覆盖边界情况。
 */

/** 一格答题卡的渲染数据。[mark] 来自引擎；[current] 是当前题；[locked] 是已交 / 未开放的分部。 */
internal data class SheetCellUi(
    val itemId: String,
    val number: Int,
    val position: Position,
    val mark: ItemMark,
    val current: Boolean,
    val locked: Boolean,
    val enabled: Boolean,
)

/** 引擎格子和当前题位置的组合；锁定的分部整片格子都不可点。 */
internal fun sheetCellUi(
    cell: SheetCell,
    current: Position,
    locked: Boolean,
    enabled: Boolean = !locked,
): SheetCellUi = SheetCellUi(
    itemId = cell.itemId,
    number = cell.number,
    position = cell.position,
    mark = cell.mark,
    current = cell.position == current,
    locked = locked,
    enabled = enabled,
)

/**
 * 格子能不能点：锁定 / 已交的分部不能点；forward_only 策略下当前题之前的格子也不能点。
 * 未知策略交给 [com.echinese.engine.exam.api.ExamSession.go] 最终判定。
 */
internal fun sheetCellEnabled(
    paper: Paper,
    position: Position,
    current: Position,
    submittedSections: Set<Int>,
    locked: Boolean,
): Boolean = when {
    locked || position.section in submittedSections -> false
    paper.navigation == ForwardOnlyNavigation.type -> atOrAfter(position, current)
    else -> true
}

private fun atOrAfter(position: Position, current: Position): Boolean =
    compareValuesBy(position, current, { it.section }, { it.group }, { it.item }) >= 0

/**
 * 分部是否锁定：已交的分部永远锁定；按分部交卷的策略下，除当前分部外的分部都还没开放。
 * 是否按分部交卷来自 ExamSession.sectionSubmit（翻页策略决定）。
 */
internal fun sheetSectionLocked(
    section: Int,
    currentSection: Int,
    submittedSections: Set<Int>,
    sectionSubmit: Boolean,
): Boolean = section in submittedSections || (sectionSubmit && section != currentSection)

/** 本分部未答数量：有作答的题不算，标记只表示待检查，仍然算未答。 */
internal fun unansweredCount(cells: List<SheetCell>, answered: Set<String>, section: Int): Int =
    cells.count { it.position.section == section && it.itemId !in answered }

/** 答题卡底部主按钮的文案键：分部交卷策略下交本部分，否则交整卷。 */
internal fun sheetSubmitLabelKey(sectionSubmit: Boolean): String =
    if (sectionSubmit) "exam.sheet.submit_section" else "exam.sheet.submit"

/** 分部标题：中文 · 界面语言标题 起–止题号（原型 .ac-t）。 */
internal fun sheetSectionTitle(title: LocalizedText, lang: LangCode, first: Int, last: Int): String =
    "${sectionTabLabel(title, lang)} $first–$last"
