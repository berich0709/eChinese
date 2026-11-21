package com.echinese.feature.exam.prep

import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.v2.KnowledgePoint
import com.echinese.core.model.v2.PaperV2
import com.echinese.core.model.v2.PlayIds
import com.echinese.core.model.v2.QtypeRate
import com.echinese.core.model.v2.Skill
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

/*
 * V-16：分项练习（P22）的状态与计算。
 *
 * 数据只来自 RepositoriesV2：
 * - v2.syllabus.questionTypes(级别)：该级要考的题型（名称、所属部分、题量、权重）；
 * - v2.courses.papers(级别, section) + paper(id)：每个部分的分项卷（演示内容按部分各一套），
 *   按 qtypeId 抽出每组可练的题；
 * - v2.study.scoreEstimate：该题型当前正确率（rate），用来显示「68%」与标出「最弱」；
 * - v2.courses.courseForLevel：练习用 v1 课时页播放，需要 v2 课程 id 拼播放 id。
 * 辅助请求失败一律降级为空，不阻塞整页；界面只渲染 [DrillsUiState]。
 */

/** 一个题型：名称、考纲题量、可练的题、正确率与「最弱」标记。 */
internal data class DrillQtypeUi(
    val qtypeId: String = "",
    val name: LocalizedText = LocalizedText.Empty,
    /** 考纲里的题量（原型 P22 每行的「10 题」）；为 0 时退回可练题数。 */
    val questionCount: Int = 0,
    val itemIds: List<String> = emptyList(),
    val rate: Double? = null,
    val weakest: Boolean = false,
) {
    val itemCount: Int get() = itemIds.size
    val enabled: Boolean get() = itemIds.isNotEmpty()
    val ratePercent: Int? get() = rate?.let { (it * 100).roundToInt().coerceIn(0, 100) }
}

/** 一个部分（听 / 读 / 写）：该部分的分项卷、可练题数与题型列表。 */
internal data class DrillPartUi(
    val part: String = Skill.LISTENING,
    /** 该部分的分项卷 id；没有分项卷时为 null（只能按题型练，不能整套练）。 */
    val paperId: String? = null,
    val questionCount: Int = 0,
    val qtypes: List<DrillQtypeUi> = emptyList(),
) {
    val wholeSetEnabled: Boolean get() = paperId != null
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
internal fun drillSections(paper: PaperV2): List<DrillSection> = paper.parts.mapNotNull { part ->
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
 */
internal fun drillsState(
    level: Int,
    courseId: String,
    questionTypes: List<KnowledgePoint.QuestionType>,
    sections: List<DrillSection>,
    rates: List<QtypeRate>,
): DrillsUiState {
    val sectionByPart = sections.associateBy { it.part }
    val rateOf = rates.associate { it.qtypeId to it.rate }
    val weakest = questionTypes
        .filter { qtype -> sectionByPart[qtype.part]?.items?.get(qtype.id)?.isNotEmpty() == true }
        .mapNotNull { qtype -> rateOf[qtype.id]?.let { qtype.id to it } }
        .minByOrNull { it.second }
        ?.first
    val parts = PART_ORDER.mapNotNull { part ->
        val qtypes = questionTypes.filter { it.part == part }
        if (qtypes.isEmpty()) return@mapNotNull null
        val section = sectionByPart[part]
        DrillPartUi(
            part = part,
            paperId = section?.paperId,
            questionCount = section?.itemCount ?: 0,
            qtypes = qtypes.map { qtype ->
                val itemIds = section?.items?.get(qtype.id).orEmpty()
                DrillQtypeUi(
                    qtypeId = qtype.id,
                    name = qtype.name,
                    questionCount = if (qtype.questionCount > 0) qtype.questionCount else itemIds.size,
                    itemIds = itemIds,
                    rate = rateOf[qtype.id],
                    weakest = qtype.id == weakest,
                )
            },
        )
    }
    return DrillsUiState(loaded = true, level = level, courseId = courseId, parts = parts)
}

/** 练一个题型的播放 id（PlayIds.items）；没有题或没有课程 id 时为 null。 */
internal fun drillPlayId(courseId: String, qtype: DrillQtypeUi): String? {
    if (courseId.isEmpty() || qtype.itemIds.isEmpty()) return null
    return PlayIds.items("drill:${qtype.qtypeId}", qtype.itemIds)
}

/** 分项练习的数据来源（一次读完，页面生命周期内不变）。 */
internal class DrillsModel(private val repos: RepositoriesV2) {

    suspend fun load(level: Int): DrillsUiState {
        val courseId = loadOrNull { repos.courses.courseForLevel(level) }?.id.orEmpty()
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
