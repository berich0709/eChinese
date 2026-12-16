package com.echinese.core.data.learn

import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseUnit
import com.echinese.core.model.course.Item
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.course.LessonSection
import com.echinese.core.model.course.SectionOutline
import com.echinese.core.model.play.StemBlock
import com.echinese.core.model.play.StepGroup

/*
 * 后端课程文档 → core:model 的课程结构（docs/sop/24 第 3.1 节）。
 *
 * - 课程 / 单元 / 课 / 环节的标题、顺序全部照后端；环节 kind = 后端环节 id（se_…）；
 * - 没有单元的直属课时按出现顺序归进一个合成单元（标题用课程标题）；
 * - 讲解卡 / 题 / 题组的标题与顺序不变：讲解卡按组件拆成可播放的步骤（现有插件一步一个组件），
 *   题一步，题组内每题一步；题组的共享材料挂在每步的 StepGroup.shared（全组一份），不再复制进每题题干；
 * - CC-0：后端 Question.hints 传进 Item.hints；题组的小题带 StepGroup(id / shared / index / count)；
 * - 后端没有考点：Item.primaryPointId 用 lessonId；没有预计时长：按步骤数估（每步 2 分钟）。
 * - FX-5：适配器跳过时不再静默丢弃，转换结果带「被跳过的组件 id / type / 原因」汇总。
 */

/** 每步预估分钟：后端没有预计时长，课程页只显示一个量级。 */
private const val MINUTES_PER_STEP = 2

/** 一个被跳过的组件（FX-5）：进调试日志与 learn_content_skipped 埋点。 */
internal data class LearnSkippedComponent(
    val id: String,
    val type: String,
    val reason: LearnSkipReason,
)

/** 一节课的转换结果：课程结构 + 被跳过组件清单（按文档顺序）。 */
internal data class LearnLessonConversion(
    val lesson: CourseLesson,
    val skipped: List<LearnSkippedComponent>,
)

internal fun CourseDocument.toCourseOutline(courseId: String, level: Int, version: Int): CourseOutline {
    val units = mutableListOf<CourseUnit>()
    val loose = mutableListOf<LessonDocument>()

    fun flushLoose() {
        if (loose.isEmpty()) return
        val order = units.size + 1
        // 直属课时没有单元标题：合成单元的标题用课程标题（后端没有给这一组一个名字）。
        units += CourseUnit(
            id = "$id:loose:$order",
            order = order,
            title = title,
            lessons = loose.mapIndexed { index, lesson -> lesson.toOutline(version, index + 1) },
        )
        loose.clear()
    }

    for (node in outline) {
        when (node) {
            is CourseOutlineNode.UnitNode -> {
                flushLoose()
                val order = units.size + 1
                units += CourseUnit(
                    id = node.unit.id,
                    order = order,
                    title = node.unit.title,
                    lessons = node.unit.lessons.mapIndexed { index, lesson -> lesson.toOutline(version, index + 1) },
                )
            }
            is CourseOutlineNode.LessonNode -> loose += node.lesson
        }
    }
    flushLoose()
    return CourseOutline(id = courseId, level = level, version = version, units = units)
}

private fun LessonDocument.toOutline(version: Int, order: Int): LessonOutline {
    val sections = sections.mapIndexed { index, section ->
        val steps = section.items.sumOf { it.stepCount() }
        SectionOutline(
            kind = section.id,
            summary = section.title ?: LearnLabels.section(index + 1),
            itemCount = steps,
            estMinutes = steps * MINUTES_PER_STEP,
        )
    }
    return LessonOutline(
        id = id,
        order = order,
        title = title,
        newPointIds = entries.mapNotNull { it.partId ?: it.entryId }.distinct(),
        estMinutes = sections.sumOf { it.estMinutes },
        version = version,
        sections = sections,
    )
}

/** 环节里真正能播放的步骤数：讲解卡按可适配的组件数，题组按可适配的题数。 */
private fun LessonItemDocument.stepCount(): Int = when (this) {
    is CardDocument -> components.count { LearnComponentAdapters.find(it.type, it.version) != null }
    is QuestionDocument -> if (LearnComponentAdapters.find(answer.type, answer.version) != null) 1 else 0
    is GroupDocument -> questions.count { LearnComponentAdapters.find(it.answer.type, it.answer.version) != null }
}

/** 整课内容：环节 kind = 后端环节 id；每个环节按组件 / 题展开成步骤，并汇总被跳过的组件。 */
internal fun CourseDocument.convertLesson(
    lessonId: String,
    version: Int,
    mediaUrl: (String) -> String,
    knowledge: Map<String, KnowledgeEntry>,
    uiLang: () -> LangCode,
    intoItemIndex: MutableMap<String, Item>? = null,
): LearnLessonConversion? {
    val lesson = lessonDocument(lessonId) ?: return null
    val skipped = mutableListOf<LearnSkippedComponent>()
    val sections = lesson.sections.map { section ->
        val items = section.items.flatMap { item ->
            item.toItems(lesson.id, mediaUrl, knowledge, uiLang, skipped)
        }
        items.forEach { item -> intoItemIndex?.put(item.id, item) }
        LessonSection(kind = section.id, items = items)
    }
    return LearnLessonConversion(
        lesson = CourseLesson(id = lesson.id, version = version, title = lesson.title, sections = sections),
        skipped = skipped,
    )
}

private fun LessonItemDocument.toItems(
    lessonId: String,
    mediaUrl: (String) -> String,
    knowledge: Map<String, KnowledgeEntry>,
    uiLang: () -> LangCode,
    skipped: MutableList<LearnSkippedComponent>,
): List<Item> = when (this) {
    is CardDocument -> cardItems(lessonId, mediaUrl, knowledge, uiLang, skipped)
    is QuestionDocument ->
        listOfNotNull(questionItem(this, lessonId, mediaUrl, knowledge, uiLang, skipped))
    is GroupDocument -> groupItems(this, lessonId, mediaUrl, knowledge, uiLang, skipped)
}

/**
 * 题组：共享材料只转换一次并挂到组内每道小题的 [StepGroup.shared]（不再复制进每题题干），
 * 小题带 0 起的 [StepGroup.index] 与可播放的 [StepGroup.count]。
 */
private fun groupItems(
    group: GroupDocument,
    lessonId: String,
    mediaUrl: (String) -> String,
    knowledge: Map<String, KnowledgeEntry>,
    uiLang: () -> LangCode,
    skipped: MutableList<LearnSkippedComponent>,
): List<Item> {
    val sharedContext = LearnAdapterContext(
        lessonId = lessonId,
        itemId = group.id,
        version = 1,
        mediaUrl = mediaUrl,
        uiLang = uiLang,
        knowledge = knowledge,
    )
    val shared = group.shared.flatMap { materialStemBlocks(it, sharedContext, skipped) }
    val items = group.questions.mapNotNull { question ->
        questionItem(question, lessonId, mediaUrl, knowledge, uiLang, skipped)
    }
    return items.mapIndexed { index, item ->
        item.copy(
            group = StepGroup(
                id = group.id,
                shared = shared,
                index = index,
                count = items.size,
            ),
        )
    }
}

private fun CardDocument.cardItems(
    lessonId: String,
    mediaUrl: (String) -> String,
    knowledge: Map<String, KnowledgeEntry>,
    uiLang: () -> LangCode,
    skipped: MutableList<LearnSkippedComponent>,
): List<Item> {
    val result = mutableListOf<Item>()
    var first = true
    for (component in components) {
        val context = LearnAdapterContext(
            lessonId = lessonId,
            // 讲解卡的第一个可播放组件用卡片 id（后端的 cd_），其余用组件 id（ci_）保证一步一个 id。
            itemId = if (first) id else component.id,
            // Item.version 是题型 payload 版本（StepCatalog 按它对插件），不是课程包 contentVersion。
            version = component.version,
            mediaUrl = mediaUrl,
            uiLang = uiLang,
            knowledge = knowledge,
        )
        val item = adaptComponent(component, context, skipped) ?: continue
        result += item
        first = false
    }
    return result
}

private fun questionItem(
    question: QuestionDocument,
    lessonId: String,
    mediaUrl: (String) -> String,
    knowledge: Map<String, KnowledgeEntry>,
    uiLang: () -> LangCode,
    skipped: MutableList<LearnSkippedComponent>,
): Item? {
    val context = LearnAdapterContext(
        lessonId = lessonId,
        itemId = question.id,
        version = question.answer.version,
        mediaUrl = mediaUrl,
        uiLang = uiLang,
        knowledge = knowledge,
    )
    // 先转题干 / 材料，再转作答组件：按后端文档字段顺序记录被跳过的组件，
    // 作答被跳过时材料里的未知组件也不会被静默吞掉。
    val stem = questionStemBlocks(question, context, skipped)
    val answer = adaptComponent(question.answer, context, skipped) ?: return null
    return answer.copy(
        stem = stem,
        instruction = instructionText(question.stem) ?: answer.instruction,
        explanation = question.explanation,
        hints = hintTexts(question.hints),
    )
}

/** 题目提示（后端 Question.hints）：空文本丢弃，其余按后端顺序保留。 */
private fun hintTexts(hints: List<HintDocument>): List<LocalizedText> =
    hints.map { it.text }.filter { text -> text.values.any { (_, value) -> value.isNotBlank() } }

/** 适配一个组件；失败时把组件 id / type / 原因记进 [skipped]（FX-5），并返回 null。 */
private fun adaptComponent(
    component: ComponentInstance,
    context: LearnAdapterContext,
    skipped: MutableList<LearnSkippedComponent>,
): Item? {
    val adaptation = when (val lookup = LearnComponentAdapters.resolve(component.type, component.version)) {
        is LearnAdapterLookup.Missing -> LearnAdaptation.Skipped(lookup.reason)
        is LearnAdapterLookup.Found -> lookup.adapter.adapt(component, context)
    }
    return when (adaptation) {
        is LearnAdaptation.Adapted -> adaptation.item
        is LearnAdaptation.Skipped -> {
            skipped += LearnSkippedComponent(component.id, component.type, adaptation.reason)
            null
        }
    }
}

/** 题干：题目内容组件 → 题目自己的材料。题组的共享材料在 [StepGroup.shared]，不再复制进每题题干。 */
private fun questionStemBlocks(
    question: QuestionDocument,
    context: LearnAdapterContext,
    skipped: MutableList<LearnSkippedComponent>,
): List<StemBlock> = buildList {
    question.stem?.content?.let { addAll(materialStemBlocks(it, context, skipped)) }
    question.materials.forEach { addAll(materialStemBlocks(it, context, skipped)) }
}

private fun instructionText(stem: StemDocument?): LocalizedText? = when (val instruction = stem?.instruction) {
    is InstructionDocument.Key -> LearnLabels.instruction(instruction.key)
    is InstructionDocument.Text -> instruction.text.takeIf { text -> text.values.any { (_, value) -> value.isNotBlank() } }
    null -> null
}

// ── 索引 ──

internal fun CourseDocument.lessonDocument(lessonId: String): LessonDocument? =
    allLessonDocuments().firstOrNull { it.id == lessonId }

/** 后端单元；直属课时的合成单元（`…:loose:…`）不在后端大纲里，返回 null。 */
internal fun CourseDocument.unitDocument(unitId: String): UnitDocument? =
    outline.filterIsInstance<CourseOutlineNode.UnitNode>().firstOrNull { it.unit.id == unitId }?.unit

internal fun CourseDocument.allLessonDocuments(): List<LessonDocument> {
    val result = mutableListOf<LessonDocument>()
    for (node in outline) {
        when (node) {
            is CourseOutlineNode.UnitNode -> result += node.unit.lessons
            is CourseOutlineNode.LessonNode -> result += node.lesson
        }
    }
    return result
}

internal fun CourseDocument.indexLessonCourses(index: MutableMap<String, String>, courseId: String) {
    allLessonDocuments().forEach { index[it.id] = courseId }
}

/** 这门课的环节里是否有 entry-card（决定要不要拉字词快照）。 */
internal fun LessonDocument.needsKnowledge(): Boolean {
    val components = sections.flatMap { section ->
        section.items.flatMap { item ->
            when (item) {
                is CardDocument -> item.components
                is QuestionDocument -> emptyList()
                is GroupDocument -> item.shared
            }
        }
    }
    return components.any { it.type == "entry-card" && LearnComponentAdapters.find(it.type, it.version) != null }
}
