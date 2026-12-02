package com.echinese.feature.practice.studyroom

import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.syllabus.KnowledgePoint

/*
 * 考纲「词汇」章节的按主题分组（竞品借鉴 sop/21 第 02 节，B-7）。
 *
 * 主题来自 Word.topicIds 与考纲里的 Topic 考点：一个词取第一个已知主题，没有主题（或主题不在
 * Topic 考点里）归入「其他」。每组显示已掌握数 / 总数（Chinesia Words 的 0/5 样式，与书的模板天然契合）。
 * 分组顺序跟 Topic 考点在数据里的顺序一致，「其他」永远最后。
 *
 * 纯函数，单测直接覆盖计数与顺序。
 */

/** 考纲词汇章节的分组方式；[key] 用于文案键 studyroom.syllabus.group.<key>。 */
internal enum class SyllabusGroup(val key: String) {
    Lesson("lesson"),
    Topic("topic"),
    ;

    companion object {
        /** 筛选顺序：按课 / 按主题。 */
        val GROUPS: List<SyllabusGroup> = listOf(Lesson, Topic)
    }
}

/** 一个主题组：[topicId] 为 null 表示「其他」组；[rows] 已按课顺序、汉字排序。 */
internal data class TopicGroupData(
    val topicId: String?,
    val rows: List<BookRowData>,
    val mastered: Int,
    val total: Int,
)

/**
 * 词汇 → 主题组：只保留有词的组；顺序跟 [topics] 的顺序，找不到主题的词进最后的「其他」组。
 * [lessons] 决定组内顺序（按课，找不到课的排最后），[states] 决定已掌握数。
 */
internal fun topicGroups(
    words: List<KnowledgePoint.Word>,
    states: Map<String, KnowledgeState>,
    topics: List<KnowledgePoint.Topic>,
    lessons: Map<String, BookLesson>,
): List<TopicGroupData> {
    val topicIds = topics.map { it.id }.toSet()
    val byTopic = words.groupBy { word ->
        word.topicIds.firstOrNull { it in topicIds }
    }
    val orderedTopicIds = topics.map { it.id }.filter { byTopic[it].orEmpty().isNotEmpty() }
    val ordered = buildList {
        orderedTopicIds.forEach { topicId -> add(topicId to byTopic.getValue(topicId)) }
        byTopic[null]?.takeIf { it.isNotEmpty() }?.let { add(null to it) }
        // topicIds 里不在 topics 数据里的主题也归「其他」：byTopic 的 key 是 null 时已经覆盖。
    }
    return ordered.map { (topicId, groupWords) ->
        val sorted = groupWords.sortedWith(
            compareBy({ lessons[it.id]?.order ?: Int.MAX_VALUE }, { it.hanzi }, { it.id }),
        )
        TopicGroupData(
            topicId = topicId,
            rows = sorted.mapNotNull { word -> bookRow(word, states[word.id], lessons) },
            mastered = sorted.count { word -> states[word.id]?.mastered == true },
            total = sorted.size,
        )
    }
}
