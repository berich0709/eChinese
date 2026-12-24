package com.echinese.core.data.learn

import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.Item
import com.echinese.core.model.play.StepTarget
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/*
 * 后端题 → 真实考点（REQ-010）与答题后「考点」展示开关（CourseDocument.showTargets）。
 *
 * - 计分与错题归因（referencedPointIds）：targets → 作答组件 → 题干内容 → 材料；去重保序。
 * - 答题后界面展示的「考点」（displayTargets，严格对齐 Web LessonView）：
 *   仅当 CourseDocument.showTargets == true 时，只提取 question.targets 显式声明的字词引用，
 *   从 knowledge.json 解析汉字、拼音与全部已审核多语释义并按 (hanzi, pinyin, zhGloss) 去重。
 */

/** 题里能找到的考点 id（义项 partId 优先，否则条目 entryId），去重保序。 */
internal fun QuestionDocument.referencedPointIds(): List<String> {
    val ids = LinkedHashSet<String>()
    targets?.let { collectEntryPointIds(it, ids) }
    collectEntryPointIds(answer.payload, ids)
    stem?.content?.let { collectEntryPointIds(it.payload, ids) }
    materials.forEach { collectEntryPointIds(it.payload, ids) }
    return ids.toList()
}

/** 题里显式在 targets 字段声明的字词引用（供 showTargets == true 时渲染判分后「考点」）。 */
internal fun QuestionDocument.explicitTargetRefs(): List<EntryRef> {
    val raw = targets ?: return emptyList()
    val refs = LinkedHashSet<EntryRef>()
    collectExplicitEntryRefs(raw, refs)
    return refs.toList()
}

/** 题对应的 Item 换上真实考点；没有考点时原样返回（primaryPointId 仍是课时 id）。 */
internal fun Item.withQuestionPoints(question: QuestionDocument, lessonId: String): Item {
    val points = question.referencedPointIds().filter { it != lessonId }
    if (points.isEmpty()) return this
    return copy(
        primaryPointId = points.first(),
        pointIds = (points.drop(1) + lessonId).distinct(),
    )
}

/** 按课程级 showTargets 开关解析答题后展示的「考点」词条；开关关闭时恒为空列表。 */
internal fun Item.withDisplayTargets(
    question: QuestionDocument,
    showTargets: Boolean,
    knowledge: Map<String, KnowledgeEntry>,
    mediaUrl: (String) -> String,
): Item {
    if (!showTargets || knowledge.isEmpty()) return this
    val refs = question.explicitTargetRefs()
    if (refs.isEmpty()) return this
    val snapshot = KnowledgeSnapshot(entries = knowledge)
    val seenKeys = HashSet<String>()
    val resolved = mutableListOf<StepTarget>()
    for (ref in refs) {
        val baseWord = snapshot.word(ref.entryId, ref.partId, mediaUrl, Langs.ZH) ?: continue
        val zhGloss = baseWord.meaning[Langs.ZH]
        val dedupKey = "${baseWord.hanzi}|${baseWord.pinyin}|$zhGloss"
        if (!seenKeys.add(dedupKey)) continue
        val values = LinkedHashMap<String, String>()
        if (zhGloss.isNotBlank()) values[Langs.ZH] = zhGloss
        for (lang in listOf(Langs.ID, Langs.EN)) {
            val localized = snapshot.word(ref.entryId, ref.partId, mediaUrl, lang)?.meaning?.values?.get(lang)
            if (!localized.isNullOrBlank()) values[lang] = localized
        }
        resolved += StepTarget(
            id = ref.partId?.takeIf { it.isNotBlank() } ?: ref.entryId,
            hanzi = baseWord.hanzi,
            pinyin = baseWord.pinyin,
            meaning = LocalizedText(values),
        )
    }
    return if (resolved.isEmpty()) this else copy(displayTargets = resolved)
}

/** 递归找 {entryId, partId?} 形状的字词引用。 */
private fun collectEntryPointIds(element: JsonElement, into: MutableSet<String>) {
    when (element) {
        is JsonObject -> {
            entryRef(element)?.let { (entryId, partId) -> into += partId ?: entryId }
            element.values.forEach { collectEntryPointIds(it, into) }
        }
        is JsonArray -> element.forEach { collectEntryPointIds(it, into) }
        else -> Unit
    }
}

private fun collectExplicitEntryRefs(element: JsonElement, into: MutableSet<EntryRef>) {
    when (element) {
        is JsonObject -> {
            entryRef(element)?.let { (entryId, partId) -> into += EntryRef(entryId, partId) }
            element.values.forEach { collectExplicitEntryRefs(it, into) }
        }
        is JsonArray -> element.forEach { collectExplicitEntryRefs(it, into) }
        else -> Unit
    }
}
