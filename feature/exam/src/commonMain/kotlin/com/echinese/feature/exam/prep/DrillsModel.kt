package com.echinese.feature.exam.prep

import com.echinese.core.data.api.Repositories
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.study.QtypeRate
import com.echinese.core.model.syllabus.Skill
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

/*
 * V-16：分项练习（P22）的状态与计算。
 *
 * 数据只来自 Repositories：
 * - repos.syllabus.questionTypes(级别)：该级要考的题型（名称、所属部分、题量、权重）；
 * - repos.courses.papers(级别, section) + paper(id)：每个题型一张分项卷（section-<qtypeId>），
 *   按 qtypeId 抽出该卷的题，一个部分的多张卷都保留；
 * - repos.study.scoreEstimate：该题型当前正确率（rate），用来显示「68%」与标出「最弱」；
 * - repos.courses.courseForLevel：练习用 v1 课时页播放，需要 repos 课程 id 拼播放 id。
 * 辅助请求失败一律降级为空，不阻塞整页；界面只渲染 [DrillsUiState]。
 */

/** 一个题型：名称、该题型分项卷里的题、正确率与「最弱」标记。 */
internal data class DrillQtypeUi(
    val qtypeId: String = "",
    val name: LocalizedText = LocalizedText.Empty,
    val itemIds: List<String> = emptyList(),
    val rate: Double? = null,
    val weakest: Boolean = false,
) {
    /** 该题型分项卷里的题数（每题型的卷是 section-<qtypeId>）。 */
    val itemCount: Int get() = itemIds.size
    val enabled: Boolean get() = itemIds.isNotEmpty()
    val ratePercent: Int? get() = rate?.let { (it * 100).roundToInt().coerceIn(0, 100) }
}

/** 一个部分（听 / 读 / 写）：该部分所有分项卷的题与题型列表。 */
internal data class DrillPartUi(
    val part: String = Skill.LISTENING,
    /** 该部分所有分项卷的题（卷内顺序、去重）；底部「整套练习」用它播放。 */
    val itemIds: List<String> = emptyList(),
    val qtypes: List<DrillQtypeUi> = emptyList(),
) {
    val questionCount: Int get() = itemIds.size
    val wholeSetEnabled: Boolean get() = itemIds.isNotEmpty()
}

/** 分项练习页的不可变状态；[loaded] 为 false 时页面不渲染假数据。 */
internal data class DrillsUiState(
    val loaded: Boolean = false,
    val level: Int = 0,
    val courseId: String = "",
    val parts: List<DrillPartUi> = emptyList(),
) {
    val hasContent: Boolean get() = parts.any { it.qtypes.isNotEmpty() }
}

/** 一张分项卷里的一个部分：题型 id → 可练的题（卷内顺序、去重）。 */
internal data class DrillSection(
    val paperId: String = "",
    val part: String = Skill.LISTENING,
    val items: Map<String, List<String>> = emptyMap(),
) {
    val itemCount: Int get() = items.values.flatten().distinct().size
}

/** 把分项卷拆成「部分 → 题型 → 题」；没有题型标记的题不进练习。 */
internal fun drillSections(paper: PaperContent): List<DrillSection> = paper.parts.mapNotNull { part ->
    val items = LinkedHashMap<String, MutableList<String>>()
    part.groups.flatMap { it.items }.forEach { item ->
        val qtypeId = item.qtypeId ?: return@forEach
        val ids = items.getOrPut(qtypeId) { mutableListOf() }
        if (item.id !in ids) ids += item.id
    }
    if (items.isEmpty()) {
        null
    } else {
        DrillSection(paperId = paper.id, part = part.part, items = items.mapValues { it.value.toList() })
    }
}

/**
 * 把考纲、分项卷与正确率拼成整页状态（纯函数，单测直接调用）。
 * 部分的顺序固定为听 / 读 / 写；只有一个题型正确率最低时标「最弱」。
 * 每个题型优先取同名分项卷（section-<qtypeId>）里的题，一个部分有多张分项卷时都能保留下来。
 */
internal fun drillsState(
    level: Int,
    courseId: String,
    questionTypes: List<KnowledgePoint.QuestionType>,
    sections: List<DrillSection>,
    rates: List<QtypeRate>,
): DrillsUiState {
    val sectionsByPart = sections.groupBy { it.part }
    val rateOf = rates.associate { it.qtypeId to it.rate }
    fun itemIdsOf(qtypeId: String, part: String): List<String> =
        drillItemIds(qtypeId, sectionsByPart[part].orEmpty())
    val weakest = questionTypes
        .filter { qtype -> itemIdsOf(qtype.id, qtype.part).isNotEmpty() }
        .mapNotNull { qtype -> rateOf[qtype.id]?.let { qtype.id to it } }
        .minByOrNull { it.second }
        ?.first
    val parts = PART_ORDER.mapNotNull { part ->
        val qtypes = questionTypes.filter { it.part == part }
        if (qtypes.isEmpty()) return@mapNotNull null
        val partSections = sectionsByPart[part].orEmpty()
        DrillPartUi(
            part = part,
            itemIds = partSections.flatMap { it.items.values.flatten() }.distinct(),
            qtypes = qtypes.map { qtype ->
                DrillQtypeUi(
                    qtypeId = qtype.id,
                    name = qtype.name,
                    itemIds = drillItemIds(qtype.id, partSections),
                    rate = rateOf[qtype.id],
                    weakest = qtype.id == weakest,
                )
            },
        )
    }
    return DrillsUiState(loaded = true, level = level, courseId = courseId, parts = parts)
}

/**
 * 某个题型的可练题：优先取同名分项卷（section-<qtypeId>），
 * 否则退回任何标了这个题型的卷（兼容一张卷里混多个题型的数据）。
 */
internal fun drillItemIds(qtypeId: String, sections: List<DrillSection>): List<String> {
    val section = sections.firstOrNull { it.paperId == SECTION_PAPER_PREFIX + qtypeId }
        ?: sections.firstOrNull { it.items.containsKey(qtypeId) }
    return section?.items?.get(qtypeId).orEmpty()
}

/** 练一个题型的播放 id（PlayIds.items）；没有题或没有课程 id 时为 null。 */
internal fun drillPlayId(courseId: String, qtype: DrillQtypeUi): String? {
    if (courseId.isEmpty() || qtype.itemIds.isEmpty()) return null
    return PlayIds.items("drill:${qtype.qtypeId}", qtype.itemIds)
}

/** 练整个部分的播放 id（PlayIds.items）：该部分所有分项卷的题合起来；没有题或没有课程 id 时为 null。 */
internal fun drillWholePlayId(courseId: String, part: DrillPartUi): String? {
    if (courseId.isEmpty() || part.itemIds.isEmpty()) return null
    return PlayIds.items("drill:${part.part}", part.itemIds)
}

/** 分项卷 id 的前缀：题型 Q-3-L1 的分项卷是 section-Q-3-L1。 */
internal const val SECTION_PAPER_PREFIX = "section-"

/** 分项练习的数据来源（一次读完，页面生命周期内不变）。 */
internal class DrillsModel(private val repos: Repositories) {

    suspend fun load(level: Int): DrillsUiState {
        val purpose = repos.study.goal().value?.let { Purpose.primary(it.purposes) } ?: Purpose.EXAM
        val courseId = loadOrNull { repos.courses.courseForLevel(level, purpose) }?.id.orEmpty()
        val questionTypes = loadOrNull { repos.syllabus.questionTypes(level) }.orEmpty()
        val summaries = loadOrNull { repos.courses.papers(level, PAPER_KIND_SECTION) }.orEmpty()
        val sections = summaries.flatMap { summary ->
            val paper = loadOrNull { repos.courses.paper(summary.id) } ?: return@flatMap emptyList()
            drillSections(paper)
        }
        val rates = loadOrNull { repos.study.scoreEstimate().first() }?.qtypes.orEmpty()
        return drillsState(
            level = level,
            courseId = courseId,
            questionTypes = questionTypes,
            sections = sections,
            rates = rates,
        )
    }
}
