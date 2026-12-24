package com.echinese.feature.practice.studyroom

import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.Item
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.study.KnowledgeState
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/*
 * 错题本的兜底行（REQ-010）。
 *
 * 后端课的题有时映射不到真实考点（题里没有引用字词），作答只记在课时 id（ls_…）这个「考点」上；
 * 考纲查不到它，旧逻辑会把这一行丢掉，出现「分组有计数、列表空白」。现在：
 * - 一道错题同时记在真实考点和课时 id 上时，只留真实考点那一条（课时那条是重复的）；
 * - 只有课时 id / 考点取不到时，用题干摘要（或课名）作标题显示一行，点开去「练这些」的错题重做。
 * 封面计数、页头计数、分组计数与列表行都来自同一份 [MistakeEntry] 列表，数量一致。
 */

/** 后端课时 id 前缀：映射不到考点的后端题把作答记在课时 id 上（与 core:data 的 BACKEND_LESSON_PREFIX 一致）。 */
internal const val LESSON_POINT_PREFIX = "ls_"

/** 题干摘要最多显示的字数。 */
private const val SUMMARY_MAX = 24

/** 封面「待重做」数：与页面的 pending 同一口径（去重后的错题里还没复习的）。 */
internal fun mistakePendingCount(states: Map<String, KnowledgeState>): Int =
    mistakeEntries(states, emptyMap(), emptyMap()).count { !it.reviewed }

/**
 * 去掉重复的课时级错题：课时 id 上记的最近错题，如果也是某个真实考点的最近错题，就只算真实考点那一条。
 */
internal fun dedupeLessonEntries(entries: List<MistakeEntry>): List<MistakeEntry> {
    val realItems = entries.filterNot { it.pointId.startsWith(LESSON_POINT_PREFIX) }.map { it.lastWrongItemId }.toSet()
    return entries.filterNot { it.pointId.startsWith(LESSON_POINT_PREFIX) && it.lastWrongItemId in realItems }
}

/** 大纲里的课：课时 id → 课（课时级错题的分组与课名用）。 */
internal fun outlineLessons(outline: CourseOutline?): Map<String, LessonOutline> =
    outline?.units.orEmpty().flatMap { it.lessons }.associateBy { it.id }

/** 课时级错题也能按课分组：把课时 id 本身补进「考点 → 所属课」表（不覆盖已有的考点）。 */
internal fun withLessonIds(lessons: Map<String, BookLesson>, outline: CourseOutline?): Map<String, BookLesson> {
    val extra = outlineLessons(outline).values
        .filter { it.id !in lessons }
        .associate { lesson ->
            val learned = lessons.values.firstOrNull { it.id == lesson.id }?.learned == true
            lesson.id to BookLesson(id = lesson.id, order = lesson.order, learned = learned)
        }
    return lessons + extra
}

/** 考点内容取不到时的一行：标题用题干摘要 → 作答说明 → 课名 → 通用「错题」。 */
internal fun fallbackMistakeRow(
    entry: MistakeEntry,
    item: Item?,
    lesson: LessonOutline?,
    strings: Strings,
    lang: String,
    expandedId: String?,
): BookRowData {
    val lessonTitle = lesson?.title?.get(lang)?.trim().orEmpty()
    val title = item?.let { stemSummary(it) }
        ?: item?.instruction?.get(lang)?.trim()?.takeIf { it.isNotEmpty() }?.let { truncate(it) }
        ?: lessonTitle.takeIf { it.isNotEmpty() }
        ?: strings["studyroom.mistakes.fallback.title"]
    return BookRowData(
        id = entry.pointId,
        hanzi = title,
        meta = lessonTitle.takeIf { it.isNotEmpty() && it != title } ?: strings["studyroom.mistakes.fallback.meta"],
        lessonOrder = entry.lessonOrder,
        tagKey = mistakeStatusKey(entry),
        tagTone = if (entry.reviewed) ChipTone.Grey else ChipTone.Pend,
        expandable = true,
        expanded = entry.pointId == expandedId,
        wide = true,
    )
}

/** 题干里的汉字文本（hanzi_text / passage 的逐字 chars），去空白后截断；没有文字时为 null。 */
internal fun stemSummary(item: Item): String? {
    val text = buildString {
        item.stem.forEach { block -> appendChars(block.data, this) }
    }.replace(Regex("\\s+"), " ").trim()
    return text.takeIf { it.isNotEmpty() }?.let { truncate(it) }
}

private fun appendChars(element: JsonElement, into: StringBuilder) {
    when (element) {
        is JsonObject -> {
            val c = (element["c"] as? JsonPrimitive)?.contentOrNull
            if (c != null) into.append(c) else element.values.forEach { appendChars(it, into) }
        }
        is JsonArray -> element.forEach { appendChars(it, into) }
        else -> Unit
    }
}

private fun truncate(text: String): String = if (text.length <= SUMMARY_MAX) text else text.take(SUMMARY_MAX) + "…"
