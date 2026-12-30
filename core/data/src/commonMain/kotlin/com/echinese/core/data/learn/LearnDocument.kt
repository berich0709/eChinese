package com.echinese.core.data.learn

import com.echinese.core.model.LenientListSerializer
import com.echinese.core.model.LocalizedText
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/*
 * 后端课程文档（~/code/learn 的 packages/edu/model/src/document.ts，contentSchemaVersion 2 / ADR 0023）的解析模型。
 *
 * 只放在 core:data 内部：界面与壳拿到的是 core:model 的 CourseOutline / CourseLesson / Item。
 * 解析一律宽松：不认识的字段忽略（EJson.ignoreUnknownKeys），不认识的项 / 组件类型被跳过，
 * 结构错误由调用方转成整课失败（学习页错误态）。
 * v2 顶层多了 kind = "course"；题允许 targets（考生包会剥掉，解析时忽略）；hints 缺省按空数组读回。
 * 不兼容 v1 文档：缓存里的 v1 文档由 LearnPackStore 当作不支持丢弃后重拉。
 */

/** 整门课的课程文档（GET …/entry）。[contentVersion] 只在已发布快照上出现。 */
@Serializable
internal data class CourseDocument(
    val id: String,
    val kind: String = "course",
    val subject: String = "zh",
    val title: LocalizedText = LocalizedText.Empty,
    val goals: List<GoalDocument> = emptyList(),
    val showTargets: Boolean = false,
    val sourceLocale: String = "zh-Hans",
    val translationLocales: List<String> = emptyList(),
    val explanationStrategy: String = "chinese-with-native-support",
    val contentSchemaVersion: Int = 2,
    val contentVersion: String? = null,
    val annotations: Map<String, JsonElement> = emptyMap(),
    @Serializable(with = CourseOutlineNodeListSerializer::class)
    val outline: List<CourseOutlineNode> = emptyList(),
)

/** 课程级 / 课时级目标。 */
@Serializable
internal data class GoalDocument(val id: String = "", val text: LocalizedText = LocalizedText.Empty)

/** outline 的一层：单元（有 lessons）或直属课时（有 sections）。后端两者可混排。 */
internal sealed interface CourseOutlineNode {
    data class UnitNode(val unit: UnitDocument) : CourseOutlineNode
    data class LessonNode(val lesson: LessonDocument) : CourseOutlineNode
}

internal object CourseOutlineNodeSerializer : KSerializer<CourseOutlineNode> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("CourseOutlineNode")

    override fun deserialize(decoder: Decoder): CourseOutlineNode {
        val json = decoder as? JsonDecoder ?: error("CourseOutlineNode requires a JSON decoder")
        val element = json.decodeJsonElement()
        val obj = element.jsonObject
        return if (obj.containsKey("lessons")) {
            CourseOutlineNode.UnitNode(json.json.decodeFromJsonElement(UnitDocument.serializer(), obj))
        } else {
            CourseOutlineNode.LessonNode(json.json.decodeFromJsonElement(LessonDocument.serializer(), obj))
        }
    }

    override fun serialize(encoder: Encoder, value: CourseOutlineNode) {
        val json = encoder as? JsonEncoder ?: error("CourseOutlineNode requires a JSON encoder")
        when (value) {
            is CourseOutlineNode.UnitNode ->
                json.encodeJsonElement(json.json.encodeToJsonElement(UnitDocument.serializer(), value.unit))
            is CourseOutlineNode.LessonNode ->
                json.encodeJsonElement(json.json.encodeToJsonElement(LessonDocument.serializer(), value.lesson))
        }
    }
}

internal object CourseOutlineNodeListSerializer :
    LenientListSerializer<CourseOutlineNode>(CourseOutlineNodeSerializer)

/** 单元（只一级）。 */
@Serializable
internal data class UnitDocument(
    val id: String,
    val title: LocalizedText = LocalizedText.Empty,
    val lessons: List<LessonDocument> = emptyList(),
)

/** 课时。 */
@Serializable
internal data class LessonDocument(
    val id: String,
    val title: LocalizedText = LocalizedText.Empty,
    val goals: List<GoalDocument> = emptyList(),
    val entries: List<EntryRef> = emptyList(),
    val sections: List<SectionDocument> = emptyList(),
)

/** 本课生词引用：entryId 是字词条目，partId 是义项（汉语是释义 id）。 */
@Serializable
internal data class EntryRef(val entryId: String, val partId: String? = null)

/** 环节（不分段时一个无标题环节）。 */
@Serializable
internal data class SectionDocument(
    val id: String,
    val title: LocalizedText? = null,
    @Serializable(with = LessonItemDocumentListSerializer::class)
    val items: List<LessonItemDocument> = emptyList(),
)

/** 课时内容项：讲解卡 / 独立题 / 内容组。 */
internal sealed interface LessonItemDocument {
    val id: String
}

/** 讲解卡：一组讲解组件（text / image / audio / entry-card …）。 */
@Serializable
internal data class CardDocument(
    override val id: String,
    val components: List<ComponentInstance> = emptyList(),
    val title: String? = null,
) : LessonItemDocument

/** 独立题。 */
@Serializable
internal data class QuestionDocument(
    override val id: String,
    val stem: StemDocument? = null,
    val materials: List<ComponentInstance> = emptyList(),
    val answer: ComponentInstance,
    /** hints 在课程包里缺省为空。 */
    val hints: List<HintDocument> = emptyList(),
    val explanation: LocalizedText? = null,
    val title: String? = null,
    /**
     * v2 的考查点（targets，课程包现在会剥掉）：原样保留 JSON，只用来找字词引用（REQ-010），
     * 结构不认识也不影响整题解析。
     */
    val targets: JsonElement? = null,
) : LessonItemDocument

/** 内容组：共享材料 + 多道独立题（题有自己的 questionId）。 */
@Serializable
internal data class GroupDocument(
    override val id: String,
    val shared: List<ComponentInstance> = emptyList(),
    val questions: List<QuestionDocument> = emptyList(),
    val title: String? = null,
) : LessonItemDocument

internal object LessonItemDocumentSerializer : KSerializer<LessonItemDocument> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("LessonItemDocument")

    override fun deserialize(decoder: Decoder): LessonItemDocument {
        val json = decoder as? JsonDecoder ?: error("LessonItemDocument requires a JSON decoder")
        val obj = json.decodeJsonElement().jsonObject
        val kind = (obj["kind"] as? JsonPrimitive)?.contentOrNull?.trim()
        return when (kind) {
            "card" -> json.json.decodeFromJsonElement(CardDocument.serializer(), obj)
            "question" -> json.json.decodeFromJsonElement(QuestionDocument.serializer(), obj)
            "group" -> json.json.decodeFromJsonElement(GroupDocument.serializer(), obj)
            else -> error("unknown lesson item kind: $kind")
        }
    }

    override fun serialize(encoder: Encoder, value: LessonItemDocument) {
        val json = encoder as? JsonEncoder ?: error("LessonItemDocument requires a JSON encoder")
        when (value) {
            is CardDocument -> json.encodeJsonElement(json.json.encodeToJsonElement(CardDocument.serializer(), value))
            is QuestionDocument ->
                json.encodeJsonElement(json.json.encodeToJsonElement(QuestionDocument.serializer(), value))
            is GroupDocument -> json.encodeJsonElement(json.json.encodeToJsonElement(GroupDocument.serializer(), value))
        }
    }
}

internal object LessonItemDocumentListSerializer :
    LenientListSerializer<LessonItemDocument>(LessonItemDocumentSerializer)

/** 组件实例：payload 由组件适配器按 type/version 解释。 */
@Serializable
internal data class ComponentInstance(
    val id: String,
    val type: String,
    val version: Int = 1,
    val payload: JsonObject = JsonObject(emptyMap()),
)

/** 题干：作答说明（平台 key 或本课专用多语言文本）+ 可选题目内容组件。 */
@Serializable
internal data class StemDocument(
    @Serializable(with = InstructionDocumentSerializer::class)
    val instruction: InstructionDocument? = null,
    val content: ComponentInstance? = null,
)

/** 作答说明二选一：平台标准说明的 key，或本课专用多语言文本。 */
internal sealed interface InstructionDocument {
    data class Key(val key: String) : InstructionDocument
    data class Text(val text: LocalizedText) : InstructionDocument
}

internal object InstructionDocumentSerializer : KSerializer<InstructionDocument> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("InstructionDocument")

    override fun deserialize(decoder: Decoder): InstructionDocument {
        val json = decoder as? JsonDecoder ?: error("InstructionDocument requires a JSON decoder")
        val obj = json.decodeJsonElement().jsonObject
        val key = (obj["key"] as? JsonPrimitive)?.contentOrNull
        if (key != null) return InstructionDocument.Key(key)
        val text = obj["text"]?.let {
            runCatching { json.json.decodeFromJsonElement(LocalizedText.serializer(), it) }.getOrNull()
        } ?: error("instruction needs key or text")
        return InstructionDocument.Text(text)
    }

    override fun serialize(encoder: Encoder, value: InstructionDocument) {
        val json = encoder as? JsonEncoder ?: error("InstructionDocument requires a JSON encoder")
        val obj = when (value) {
            is InstructionDocument.Key -> JsonObject(mapOf("key" to JsonPrimitive(value.key)))
            is InstructionDocument.Text -> JsonObject(
                mapOf("text" to json.json.encodeToJsonElement(LocalizedText.serializer(), value.text)),
            )
        }
        json.encodeJsonElement(obj)
    }
}

/** 提示：标准答案出现前给学习者看的一句话。 */
@Serializable
internal data class HintDocument(val id: String = "", val text: LocalizedText = LocalizedText.Empty)
