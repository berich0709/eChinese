package com.echinese.core.model.course

import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.syllabus.Sentence
import com.echinese.core.model.syllabus.Skill

import com.echinese.core.model.LenientListSerializer
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.play.StemBlock
import com.echinese.core.model.play.Step
import com.echinese.core.model.play.StepGroup
import com.echinese.core.model.play.StepTarget
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/*
 * 契约 repos · 课程与题（docs/api/openapi.yaml「课程」「试卷」）。
 * 级别课程 → 单元 → 课（5 个环节）→ 题。题挂主考点，可在课与试卷间复用。
 */

/** 课内环节：对话 / 生词 / 语法 / 练习 / 小测（docs/sop/09-一课的详细设计.md）。 */
object SectionKind {
    const val DIALOGUE = "dialogue"
    const val WORDS = "words"
    const val GRAMMAR = "grammar"
    const val PRACTICE = "practice"
    const val QUIZ = "quiz"
    val ALL = listOf(DIALOGUE, WORDS, GRAMMAR, PRACTICE, QUIZ)
}

@Serializable
data class CourseSummary(
    val id: String,
    val level: Int,
    /**
     * 课程路线（= 面向哪类学习目的，[com.echinese.core.model.study.Purpose]）：同一级别可以有考级 / 职场 / 华裔三门课，
     * 共用考纲内的字词与题型。后端按用户的学习目的只返回对应路线；客户端也会按 track 过滤兜底。空 = 通用（任何目的都可用）。
     */
    val track: String = "",
    val title: LocalizedText = LocalizedText.Empty,
    val version: Int = 1,
    val unitCount: Int = 0,
    val lessonCount: Int = 0,
    val coverUrl: String? = null,
    val levelLabel: String? = null,
)

@Serializable
data class CourseOutline(
    val id: String,
    val level: Int,
    val version: Int = 1,
    @Serializable(with = UnitListSerializer::class)
    val units: List<CourseUnit> = emptyList(),
    /** 课程目标（后端 CourseDocument.goals，按后端顺序）：学习页整门学完时「学完你能」（XLG-CS-6）。 */
    val goals: List<LocalizedText> = emptyList(),
)

/** 单元（「Unit」与 Kotlin 关键字冲突，类名用 CourseUnit）。 */
@Serializable
data class CourseUnit(
    val id: String,
    val order: Int,
    val title: LocalizedText = LocalizedText.Empty,
    val topicIds: List<String> = emptyList(),
    val guide: UnitGuide? = null,
    /** 单元跳过测试。 */
    val testOutPaperId: String? = null,
    @Serializable(with = LessonOutlineListSerializer::class)
    val lessons: List<LessonOutline> = emptyList(),
)

@Serializable
data class UnitGuide(
    val keySentences: List<Sentence> = emptyList(),
    val pointIds: List<String> = emptyList(),
)

@Serializable
data class LessonOutline(
    val id: String,
    val order: Int,
    val title: LocalizedText = LocalizedText.Empty,
    val scene: LocalizedText = LocalizedText.Empty,
    /** 上一课完成页「下一课」卡片上的介绍（后端随时可改，产品设计 v1）；空时用 [scene]。 */
    val teaser: LocalizedText = LocalizedText.Empty,
    val cover: MediaRef? = null,
    /** 本课新学考点。 */
    val newPointIds: List<String> = emptyList(),
    val estMinutes: Int = 0,
    val version: Int = 1,
    val sections: List<SectionOutline> = emptyList(),
    /** 解锁规则（服务端判断，客户端只显示）。 */
    val unlock: UnlockRule? = null,
    /** 课时学习目标（后端 LessonDocument.goals，按后端顺序）：学习页当前课气泡（XLG-CS-6）。 */
    val goals: List<LocalizedText> = emptyList(),
)

@Serializable
data class SectionOutline(
    /** [SectionKind] 之一。 */
    val kind: String,
    val summary: LocalizedText = LocalizedText.Empty,
    val itemCount: Int = 0,
    val estMinutes: Int = 0,
)

@Serializable
data class UnlockRule(val afterLessonIds: List<String> = emptyList())

/** 整课内容。 */
@Serializable
data class CourseLesson(
    val id: String,
    val version: Int = 1,
    val title: LocalizedText = LocalizedText.Empty,
    @Serializable(with = SectionListSerializer::class)
    val sections: List<LessonSection> = emptyList(),
)

@Serializable
data class LessonSection(
    val kind: String,
    val material: Material? = null,
    /** 语法环节讲解的语法点。 */
    val grammarPointId: String? = null,
    @Serializable(with = ItemListSerializer::class)
    val items: List<Item> = emptyList(),
)

/** 课文等素材。kind：dialogue / passage / image / audio。 */
@Serializable
data class Material(
    val kind: String,
    val lines: List<MaterialLine> = emptyList(),
    val image: MediaRef? = null,
    val audio: MediaRef? = null,
)

@Serializable
data class MaterialLine(
    val speaker: LocalizedText = LocalizedText.Empty,
    val sentence: Sentence,
)

/**
 * 题（题库，可在课与试卷间复用）。[type] 对应客户端题型插件，[payload] 由插件解析。
 * 和 v1 的 [Step] 基本一致，多了主考点、题型、技能、难度；用 [toStep] 交给现有课时播放器。
 */
@Serializable
data class Item(
    val id: String,
    val version: Int = 1,
    val type: String,
    val stem: List<StemBlock> = emptyList(),
    val payload: JsonObject = JsonObject(emptyMap()),
    val scoring: ScoringSpec? = null,
    val instruction: LocalizedText? = null,
    val explanation: LocalizedText? = null,
    /** 主考点（必填）。 */
    val primaryPointId: String,
    /** 辅考点。 */
    val pointIds: List<String> = emptyList(),
    /** 对应的 HSK 题型（Q-…）。 */
    val qtypeId: String? = null,
    /** [Skill] 之一。 */
    val skill: String? = null,
    /** 难度参数（选题与估分）。 */
    val difficulty: Double? = null,
    /** listening / speaking：「现在不方便听 / 说」可跳过。 */
    val skippable: String? = null,
    val fallback: List<Item> = emptyList(),
    /** 题目提示（同 [Step.hints]）。 */
    val hints: List<LocalizedText> = emptyList(),
    /** 课内题组信息（同 [Step.group]）；独立题 / 试卷题没有。 */
    val group: StepGroup? = null,
    /** 课程级 showTargets 开启时答题后显示的考点列表。 */
    val displayTargets: List<StepTarget> = emptyList(),
) {
    /** 主考点在前的全部考点（作答快照用）。 */
    val allPointIds: List<String> get() = listOf(primaryPointId) + (pointIds - primaryPointId)

    /** 转成 v1 步骤：题型插件与课时播放器不改。[tag] 见 [Step.tag]，[section] 见 [Step.section]。 */
    fun toStep(tag: String? = null, section: String? = null): Step = Step(
        id = id,
        type = type,
        version = version,
        stem = stem,
        payload = payload,
        scoring = scoring,
        kind = skill,
        instruction = instruction,
        explanation = explanation,
        knowledge = allPointIds,
        itemId = id,
        itemVersion = version,
        fallback = fallback.map { it.toStep(tag, section) },
        skippable = skippable,
        tag = tag,
        section = section,
        hints = hints,
        group = group,
        displayTargets = displayTargets,
    )
}

@Serializable
data class PackageManifest(
    val courseId: String,
    val version: Int = 1,
    val totalBytes: Long = 0,
    val lessons: List<PackageLesson> = emptyList(),
    val media: List<MediaRef> = emptyList(),
)

@Serializable
data class PackageLesson(val id: String, val version: Int = 1, val bytes: Long = 0)

// ── 试卷 ──

/** 试卷类别：quick（快速测试）/ section（分项）/ mock（模考）/ unit_test（单元测试）…… 开放集合。 */
@Serializable
data class PaperSummary(
    val id: String,
    val kind: String,
    val level: Int,
    val title: LocalizedText = LocalizedText.Empty,
    val questionCount: Int = 0,
    val durationSec: Int? = null,
    val lastResult: PaperResult? = null,
)

@Serializable
data class PaperContent(
    val id: String,
    val version: Int = 1,
    val kind: String,
    val level: Int,
    val title: LocalizedText = LocalizedText.Empty,
    /** paper_total / per_part / untimed */
    val timing: String = "paper_total",
    /** free / part_locked */
    val navigation: String = "free",
    val parts: List<PaperPart> = emptyList(),
)

@Serializable
data class PaperPart(
    val id: String,
    /** [Skill] 之一。 */
    val part: String,
    val durationSec: Int? = null,
    val groups: List<PaperGroup> = emptyList(),
)

@Serializable
data class PaperGroup(
    val id: String,
    val material: Material? = null,
    val audioPlays: Int? = null,
    @Serializable(with = ItemListSerializer::class)
    val items: List<Item> = emptyList(),
)

object UnitListSerializer : LenientListSerializer<CourseUnit>(CourseUnit.serializer())
object LessonOutlineListSerializer : LenientListSerializer<LessonOutline>(LessonOutline.serializer())
object SectionListSerializer : LenientListSerializer<LessonSection>(LessonSection.serializer())
object ItemListSerializer : LenientListSerializer<Item>(Item.serializer())

/**
 * repos 内容交给 v1 课时页（Route.LessonRoute）播放时用的 id 约定：nodeId 固定为 [NODE]，lessonId 用下面的格式。
 * 课程仓库的 repos 桥接按它把 repos 内容转成 v1 Lesson，续学、完成页、错题重做全部复用。
 */
object PlayIds {
    const val NODE = "v2"
    private const val LESSON = "v2:lesson:"
    private const val TODAY = "v2:today:"
    private const val ITEMS = "v2:items:"

    /** 一课：[section] 为 null 时整课 5 个环节，否则只播该环节。 */
    fun lesson(lessonId: String, section: String? = null) = LESSON + lessonId + ":" + (section ?: "all")
    /** 今天的提分清单（[date] = yyyy-MM-dd）。 */
    fun today(date: String) = TODAY + date
    /**
     * 一组题（知识库「练这些词」、分项练习、快速测试等）：[key] 为来源说明，可以带冒号
     * （如 placement:<paperId>、drill:<qtypeId>），不能含「|」；[itemIds] 逗号拼接。
     */
    fun items(key: String, itemIds: List<String>) = ITEMS + key + "|" + itemIds.joinToString(",")

    sealed interface Target {
        data class Lesson(val lessonId: String, val section: String?) : Target
        data class Today(val date: String) : Target
        data class Items(val key: String, val itemIds: List<String>) : Target
    }

    /** 解析；不是 repos 播放 id 时返回 null。 */
    fun parse(id: String): Target? = when {
        id.startsWith(LESSON) -> id.removePrefix(LESSON).let { rest ->
            val lessonId = rest.substringBeforeLast(':')
            val section = rest.substringAfterLast(':').takeIf { it != "all" }
            if (lessonId.isEmpty() || !rest.contains(':')) null else Target.Lesson(lessonId, section)
        }
        id.startsWith(TODAY) -> id.removePrefix(TODAY).takeIf { it.isNotEmpty() }?.let { Target.Today(it) }
        id.startsWith(ITEMS) -> id.removePrefix(ITEMS).let { rest ->
            val key = rest.substringBefore('|')
            val ids = rest.substringAfter('|', "").split(',').filter { it.isNotBlank() }
            if (key.isEmpty() || ids.isEmpty()) null else Target.Items(key, ids)
        }
        else -> null
    }
}
