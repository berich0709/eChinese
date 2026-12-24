package com.echinese.core.model.play

import com.echinese.core.model.LenientListSerializer
import com.echinese.core.model.LocalizedText
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** 课时：后端编排好的步骤序列。 */
@Serializable
data class Lesson(
    val id: String,
    val version: Int = 1,
    val title: LocalizedText = LocalizedText.Empty,
    @Serializable(with = StepListSerializer::class)
    val steps: List<Step> = emptyList(),
)

/**
 * 课时里的一步：展示类（词卡、讲解卡、句子）或作答类（各种题型）。
 * [type] 是开放集合，对应一个 StepPlugin；客户端不认识或版本过高时按 [fallback] 依次降级。
 */
@Serializable
data class Step(
    val id: String,
    val type: String,
    val version: Int = 1,
    /** 题干块：文本（可点字查词）、拼音、音频、图片、部件、短文…… */
    val stem: List<StemBlock> = emptyList(),
    /** 插件自己的数据（选项、候选词、笔画等），由插件 decode。 */
    val payload: JsonObject = JsonObject(emptyMap()),
    /** 判分规则；展示类步骤为 null。 */
    val scoring: ScoringSpec? = null,
    /** 题型徽标的类别（开放集合）：listening / reading / speaking / writing / word / sentence / image / tone / fill / order / match / parts / compose / explain …… 由后台编排时给出，引擎只负责映射成文案和图标。 */
    val kind: String? = null,
    /** 指令文案（多语言），例如「选出你听到的词」。 */
    val instruction: LocalizedText? = null,
    /** 解析（跟随讲解语言）。 */
    val explanation: LocalizedText? = null,
    /** 知识点标签：词、字、语法点、技能、HSK 大纲条目。掌握度和薄弱点按它统计。 */
    val knowledge: List<String> = emptyList(),
    /** 引用题库时的题目 id 与版本（作答事件要带上）。 */
    val itemId: String? = null,
    val itemVersion: Int? = null,
    /** 降级链：当前客户端不支持本步骤时依次尝试。 */
    val fallback: List<Step> = emptyList(),
    /** 「现在不方便听 / 说」可跳过的类别：listening / speaking；为空表示不能跳过。 */
    val skippable: String? = null,
    /**
     * 题目来源标签（学练融合，docs/学练融合方案.md）：review = 热身 / 复习插入的旧题，
     * retry = 课末错题重做；为空是本课新内容。界面据此显示「复习」「之前的错题」标签。
     */
    val tag: String? = null,
    /**
     * 所属课内环节（契约 repos：dialogue / words / grammar / practice / quiz）。课时页据此显示环节标签与
     * 「环节 k / 5」；v1 内容为空，不显示。
     */
    val section: String? = null,
    /** 学习者常见错误（契约 repos 来自 GrammarPoint.pitfalls）：答错时反馈条显示「印尼学员常错」。 */
    val pitfalls: List<StepPitfall> = emptyList(),
    /** 题目提示（多语言），来自后端 Question.hints；旧数据 / 演示内容为空。界面在 CC-6。 */
    val hints: List<LocalizedText> = emptyList(),
    /**
     * 课内题组信息（后端 GroupItem）：同组小题共享同一份材料与题组位置；不是题组时为 null。
     * CC-4 完成题组界面前，课时引擎把 [StepGroup.shared] 拼在题干前面显示。
     */
    val group: StepGroup? = null,
    /** 课程开启 showTargets 时，答题判分反馈层展示的显式考查点（字词汉字、拼音与多语释义）。 */
    val displayTargets: List<StepTarget> = emptyList(),
)

@Serializable
data class StepTarget(
    val id: String,
    val hanzi: String,
    val pinyin: String = "",
    val meaning: LocalizedText = LocalizedText.Empty,
)

@Serializable
data class StepPitfall(
    val wrong: String,
    val right: String,
    val note: LocalizedText = LocalizedText.Empty,
)

/**
 * 课内题组（后端内容组 GroupItem）的信息，随组内每道小题一起下发。
 * [id] 是后端组 id（gr_…）；[shared] 是共享材料转换后的题干块（全组一份）；
 * [index] 从 0 开始，[count] 是组内可播放的小题数。
 */
@Serializable
data class StepGroup(
    val id: String,
    val shared: List<StemBlock> = emptyList(),
    val index: Int = 0,
    val count: Int = 1,
)

object StepListSerializer : LenientListSerializer<Step>(Step.serializer())

/** 题干块。[type] 是开放集合：text / audio / image / component / passage …… 由 StemRenderer 渲染。 */
@Serializable
data class StemBlock(
    val type: String,
    val data: JsonObject = JsonObject(emptyMap()),
)

/** 判分规则：[rule] 是开放集合（exact / set / order / per_blank / numeric / stroke / remote / teacher），[spec] 是规则参数。 */
@Serializable
data class ScoringSpec(
    val rule: String,
    val spec: JsonObject = JsonObject(emptyMap()),
)

/** 媒体资源引用：音频、图片、字体、笔画数据等。按 [hash] 去重和校验。 */
@Serializable
data class MediaRef(
    val url: String,
    val hash: String? = null,
    val bytes: Long? = null,
    val mime: String? = null,
)
