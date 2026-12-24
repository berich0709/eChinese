package com.echinese.feature.practice.studyroom

import com.echinese.core.model.study.KnowledgeState
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/*
 * 错题本的章节分组（竞品借鉴 sop/21 第 02 节，B-7）：
 * - 章节「按课 / 按题型」切换，两种都是把最近答错、还没到「掌握」的考点按不同维度分组；
 * - 每行只有「待复习 / 已复习」两种状态（已掌握 = 已复习），不给分数、不给 XP；
 * - 按题型分组用最近那道错题（KnowledgeState.lastWrongItemId）的 qtypeId，找不到题型时归入「其他」。
 *
 * 纯函数，单测直接覆盖分组顺序、状态与 AI 插槽 payload。
 */

/** 错题本的章节；[key] 用于文案键 studyroom.mistakes.chapter.<key>。 */
internal enum class MistakesChapter(val key: String) {
    Lesson("lesson"),
    Qtype("qtype"),
    ;

    companion object {
        /** 章节顺序：按课 / 按题型。 */
        val CHAPTERS: List<MistakesChapter> = listOf(Lesson, Qtype)
    }
}

/** 一道错题：考点、最近答错的那道题、是否已经复习（掌握）、所属课与题型。 */
internal data class MistakeEntry(
    val pointId: String,
    val lastWrongItemId: String,
    val reviewed: Boolean,
    val lessonOrder: Int?,
    val qtypeId: String?,
    val updatedAt: Long,
)

/** 一个分组：[lessonOrder] 用于按课分组的标题与顺序，[qtypeId] 用于按题型分组的标题与顺序。 */
internal data class MistakeGroup(
    val key: String,
    val entries: List<MistakeEntry>,
    val lessonOrder: Int? = null,
    val qtypeId: String? = null,
)

/**
 * 最近答错过的考点 → 错题条目（含已经复习的），按最近更新时间倒序。
 * [lessons] 是考点所属课（同上架其他书）；[qtypeOfItem] 是题 id → 题型 id（取不到时为 null）。
 */
internal fun mistakeEntries(
    states: Map<String, KnowledgeState>,
    lessons: Map<String, BookLesson>,
    qtypeOfItem: Map<String, String>,
): List<MistakeEntry> = states.values
    .filter { state -> state.lastWrongItemId != null }
    .sortedWith(compareByDescending<KnowledgeState> { it.updatedAt }.thenBy { it.pointId })
    .mapNotNull { state ->
        val itemId = state.lastWrongItemId ?: return@mapNotNull null
        MistakeEntry(
            pointId = state.pointId,
            lastWrongItemId = itemId,
            reviewed = state.mastered,
            lessonOrder = lessons[state.pointId]?.order,
            qtypeId = qtypeOfItem[itemId],
            updatedAt = state.updatedAt,
        )
    }
    // REQ-010：同一道错题同时记在真实考点和课时 id 上时只算一条（见 MistakesFallback.kt）。
    .let(::dedupeLessonEntries)

/**
 * 按章节分组：按课按课序号升序（找不到课的排最后）；按题型按题型 id（找不到题型的排最后）。
 * 每组内部保持 [entries] 的最近更新时间倒序。
 */
internal fun mistakeGroups(entries: List<MistakeEntry>, chapter: MistakesChapter): List<MistakeGroup> =
    when (chapter) {
        MistakesChapter.Lesson -> entries
            .groupBy { it.lessonOrder }
            .entries
            .sortedWith(compareBy({ it.key ?: Int.MAX_VALUE }, { it.key ?: 0 }))
            .map { (order, group) ->
                MistakeGroup(
                    key = "lesson:${order ?: GROUP_OTHER}",
                    entries = group,
                    lessonOrder = order,
                )
            }

        MistakesChapter.Qtype -> entries
            .groupBy { it.qtypeId }
            .entries
            .sortedWith(compareBy({ it.key == null }, { it.key.orEmpty() }))
            .map { (qtypeId, group) ->
                MistakeGroup(
                    key = "qtype:${qtypeId ?: GROUP_OTHER}",
                    entries = group,
                    qtypeId = qtypeId,
                )
            }
    }

/** 错题条目的状态文案键：掌握 = 已复习，否则待复习。 */
internal fun mistakeStatusKey(entry: MistakeEntry): String =
    if (entry.reviewed) "studyroom.mistakes.status.reviewed" else "studyroom.mistakes.status.pending"

/** 错题行的 AI 插槽 payload（notebook.item）：考点 id + 最近答错的那道题。 */
internal fun notebookPayload(pointId: String, lastWrongItemId: String?): JsonObject = buildJsonObject {
    put("pointId", pointId)
    if (lastWrongItemId != null) put("lastWrongItemId", lastWrongItemId)
}

/** 分组 key 里代表「其他」的段（找不到所属课 / 题型时）。 */
internal const val GROUP_OTHER = "other"
