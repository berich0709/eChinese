package com.echinese.core.data.learn

import com.echinese.core.model.EJson
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.Item
import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.play.StemBlock
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull

/*
 * 后端组件 → 现有播放步骤（Item）的适配器（docs/sop/24 第 3.2 节）。
 *
 * 一种后端组件一个适配器；不认识或版本过高的组件返回 null，由步骤展开跳过这一步（现有降级），
 * 不影响同一环节的其它步骤。注册表只允许新增一行（CT-2 再加 match / order / cloze / input）。
 *
 * 适配器只做数据翻译：payload 形状照抄 core/data/mock/content/lessons 里同题型插件的写法，
 * 判分仍然交给 engine:scoring 的现有规则，播放仍然交给现有插件。
 */
internal interface LearnComponentAdapter {
    /** 后端组件的 type（choice / text / image / audio / entry-card …）。 */
    val type: String

    /** 本适配器能处理的最高 payload 版本；后端 version 更高时降级。 */
    val maxVersion: Int

    /** 组件 → 一步 Item；返回 null 表示这一步跳过。 */
    fun toItem(component: ComponentInstance, context: LearnAdapterContext): Item?
}

/** 适配一个组件需要的上下文（来自课程包 + 当前课）。 */
internal class LearnAdapterContext(
    val lessonId: String,
    /** 这一步的 Item id（讲解组件用卡片 id / 组件 id，题用后端 q_ id）。 */
    val itemId: String,
    /** 后端组件的 payload 版本（ComponentInstance.version），写进 Item.version；不是课程包 contentVersion。 */
    val version: Int,
    /** 媒体 assetId → 完整地址。 */
    val mediaUrl: (assetId: String) -> String,
    /** 当前界面语言（optionsLanguage = translatable 时取译文；缺失时 LocalizedText 自己回退）。 */
    val uiLang: () -> LangCode,
    /** 本课程包的字词快照（entry-card 用）。 */
    val knowledge: Map<String, KnowledgeEntry> = emptyMap(),
)

internal object LearnComponentAdapters {

    /** 后端 textNormalizationSchema 的四种取值（input / cloze 空位的 normalization）。 */
    val textNormalizations: Set<String> = setOf("trim", "trim-lower", "trim-lower-stripPunct", "collapse-space")

    /** 注册表：一种组件一行；新增适配器只往这里加。 */
    private val all: List<LearnComponentAdapter> = listOf(
        LearnTextAdapter,
        LearnImageAdapter,
        LearnAudioAdapter,
        LearnEntryCardAdapter,
        LearnChoiceAdapter,
        LearnMatchAdapter,
        LearnOrderAdapter,
        LearnClozeAdapter,
        LearnInputAdapter,
        LearnVideoAdapter,
    )

    fun find(type: String, version: Int): LearnComponentAdapter? =
        all.firstOrNull { it.type == type && version in 1..it.maxVersion }
}

/** 构造一步 Item：知识点用课时的 id（后端暂时没有考点）。 */
internal fun LearnAdapterContext.item(
    type: String,
    payload: JsonObject = JsonObject(emptyMap()),
    stem: List<StemBlock> = emptyList(),
    scoring: ScoringSpec? = null,
    instruction: LocalizedText? = null,
    explanation: LocalizedText? = null,
): Item = Item(
    id = itemId,
    version = version,
    type = type,
    stem = stem,
    payload = payload,
    scoring = scoring,
    instruction = instruction,
    explanation = explanation,
    primaryPointId = lessonId,
)

/** 组件里的多语言文本：只有对象才算，全部为空时当作缺失。 */
internal fun localized(element: JsonElement?): LocalizedText? {
    val obj = element as? JsonObject ?: return null
    val text = runCatching { EJson.decodeFromJsonElement(LocalizedText.serializer(), obj) }.getOrNull() ?: return null
    return text.takeIf { candidate -> candidate.values.any { (_, value) -> value.isNotBlank() } }
}

/** LocalizedText → JSON（写进插件 payload 的形状）。 */
internal fun localizedJson(text: LocalizedText): JsonElement =
    EJson.encodeToJsonElement(LocalizedText.serializer(), text)

/** 普通字符串字段。 */
internal fun JsonObject.string(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

/** 媒体引用组件（{kind:"media", id:"media_…"}）→ 媒体 id；坏数据返回 null。 */
internal fun mediaId(element: JsonElement?): String? = (element as? JsonObject)?.string("id")

/** 组件 payload 里的媒体 id（image / audio 组件共用）。 */
internal fun ComponentInstance.mediaId(): String? = mediaId(payload["media"])

/** 图片题干 / 选项的 data 形状：{"image": {"url": …}, "alt": LocalizedText, "caption": LocalizedText}。 */
internal fun imageStemData(url: String, alt: LocalizedText?, caption: LocalizedText?): JsonObject =
    buildJsonObject {
        put("image", JsonObject(mapOf("url" to JsonPrimitive(url))))
        if (alt != null) put("alt", localizedJson(alt))
        if (caption != null) put("caption", localizedJson(caption))
    }

/** 音频题干的 data 形状：{"audio": {"url": …}, "slow": false}。 */
internal fun audioStemData(url: String): JsonObject =
    buildJsonObject {
        put("audio", JsonObject(mapOf("url" to JsonPrimitive(url))))
        put("slow", JsonPrimitive(false))
    }

/** 组件里的 entry 引用：{"entryId": "ke_…", "partId": "kp_…"}。 */
internal fun entryRef(element: JsonElement?): Pair<String, String?>? {
    val obj = element as? JsonObject ?: return null
    val entryId = obj.string("entryId") ?: return null
    return entryId to obj.string("partId")
}

/** 后端选项的展示文字：source 是字符串，translatable 是多语言对象（按界面语言取）。 */
internal fun optionText(option: JsonObject, optionsLanguage: String, lang: LangCode): String? =
    when (optionsLanguage) {
        "translatable" -> localized(option["text"])?.get(lang)?.trim()?.takeIf { it.isNotEmpty() }
        else -> option.string("text")
    }

/**
 * 配对项 / 排序词块 / 填空候选的展示文字（后端 ContentItem 的 text + imageAlt）。
 * 只有图片的项没有 text，退回图片替代说明 imageAlt（源语言字符串）；两者都没有时调用方跳过这一步。
 */
internal fun contentItemText(item: JsonObject, optionsLanguage: String, lang: LangCode): String? =
    optionText(item, optionsLanguage, lang) ?: item.string("imageAlt")
