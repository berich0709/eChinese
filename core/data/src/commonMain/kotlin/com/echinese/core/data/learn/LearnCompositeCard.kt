package com.echinese.core.data.learn

import com.echinese.core.model.EJson
import com.echinese.core.model.LangCode
import com.echinese.core.model.course.Item
import com.echinese.core.model.play.Word
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/*
 * 讲解卡（Card）→ 一个 composite_card 步骤（XLG-CC-3）。
 *
 * 后端一张卡的组件按文档顺序放进 composite_card payload 的 blocks，客户端一屏按顺序显示整张卡：
 * - text / image / audio / video / entry-card 是讲解组件，各自转成一个块；
 * - 块的数据形状复用现有插件的 payload / 题干块（图片、音频、视频、字词卡），
 *   媒体预取（LearnMediaUrls）能照常从这些块里取到图片 / 音频 / 视频；
 * - 只含一个讲解组件的卡也走 composite_card（不再产出 explain_card / word_card 步骤）；
 * - 历史数据里卡内若混入作答组件（后端编辑器不会放进卡片），仍按原有适配器各自成步，
 *   不让内容无声消失；卡里全部组件都不可适配时整张卡跳过并记进跳过汇总。
 */

/** 进 composite_card 的 blocks 的讲解组件类型 → 块 kind；其余类型走原有组件适配器。 */
private val COMPOSITE_CARD_BLOCK_KINDS: Map<String, String> = mapOf(
    "text" to "text",
    "image" to "image",
    "audio" to "audio",
    "video" to "video",
    "entry-card" to "entry",
)

internal val COMPOSITE_CARD_COMPONENT_TYPES: Set<String> = COMPOSITE_CARD_BLOCK_KINDS.keys

/** composite_card 插件的 payload 版本：Item.version 对插件版本，不是组件版本。 */
private const val COMPOSITE_CARD_VERSION = 1

/**
 * 一张讲解卡 → Item 列表：所有讲解组件合成一个 composite_card（id 用卡片 id），
 * 卡内混入的作答组件照旧各成一步。返回的步骤顺序与文档顺序一致。
 */
internal fun CardDocument.cardCompositeItems(
    lessonId: String,
    mediaUrl: (String) -> String,
    knowledge: Map<String, KnowledgeEntry>,
    annotations: Map<String, JsonElement> = emptyMap(),
    uiLang: () -> LangCode,
    skipped: MutableList<LearnSkippedComponent>,
): List<Item> {
    val items = mutableListOf<Item>()
    val blocks = mutableListOf<JsonObject>()
    var compositeIndex = -1
    for (component in components) {
        val context = LearnAdapterContext(
            lessonId = lessonId,
            itemId = component.id,
            version = component.version,
            mediaUrl = mediaUrl,
            uiLang = uiLang,
            knowledge = knowledge,
            annotations = annotations,
        )
        if (component.type in COMPOSITE_CARD_COMPONENT_TYPES) {
            val block = compositeBlock(component, context, skipped)
            if (block != null) {
                if (blocks.isEmpty()) compositeIndex = items.size
                blocks += block
            }
        } else {
            adaptComponent(component, context, skipped)?.let { items += it }
        }
    }
    if (blocks.isEmpty()) return items
    val composite = LearnAdapterContext(
        lessonId = lessonId,
        itemId = id,
        version = COMPOSITE_CARD_VERSION,
        mediaUrl = mediaUrl,
        uiLang = uiLang,
        knowledge = knowledge,
    ).item(
        type = "composite_card",
        payload = buildJsonObject { put("blocks", JsonArray(blocks)) },
    )
    items.add(compositeIndex.coerceIn(0, items.size), composite)
    return items
}

/** 一个讲解组件 → composite_card 的块（`{kind, data}`）；认不出 / 缺字段时记跳过原因并返回 null。 */
private fun compositeBlock(
    component: ComponentInstance,
    context: LearnAdapterContext,
    skipped: MutableList<LearnSkippedComponent>,
): JsonObject? {
    val lookup = LearnComponentAdapters.resolve(component.type, component.version)
    if (lookup is LearnAdapterLookup.Missing) {
        skipped += LearnSkippedComponent(component.id, component.type, lookup.reason)
        return null
    }
    val data = when (component.type) {
        "text" -> textBlockData(component.payload)
        "image" -> imageBlockData(component, context)
        "audio" -> audioBlockData(component, context)
        "video" -> videoBlockData(component, context)
        "entry-card" -> entryBlockData(component, context)
        else -> null
    }
    if (data == null) {
        skipped += LearnSkippedComponent(component.id, component.type, LearnSkipReason.MissingField)
        return null
    }
    val kind = COMPOSITE_CARD_BLOCK_KINDS[component.type] ?: return null
    return buildJsonObject {
        put("kind", kind)
        put("data", data)
    }
}

/** 文字组件：`{title?（可选）, body（必有）}`，两块都是 LocalizedText。 */
private fun textBlockData(payload: JsonObject): JsonObject? {
    val body = localized(payload["body"]) ?: return null
    return buildJsonObject {
        localized(payload["title"])?.let { put("title", localizedJson(it)) }
        put("body", localizedJson(body))
    }
}

/** 图片组件：转成 engine:step 的 image 题干块数据（媒体地址 + alt + caption）。 */
private fun imageBlockData(component: ComponentInstance, context: LearnAdapterContext): JsonObject? {
    val mediaId = component.mediaId() ?: return null
    val url = context.mediaUrl(mediaId).trim()
    if (url.isEmpty()) return null
    val alt = localized(component.payload["alt"])
    val caption = localized(component.payload["caption"])
    return imageStemData(url, alt, caption)
}

/** 音频组件：转成 engine:step 的 audio 题干块数据，另带可选原文 transcript。 */
private fun audioBlockData(component: ComponentInstance, context: LearnAdapterContext): JsonObject? {
    val mediaId = component.mediaId() ?: return null
    val url = context.mediaUrl(mediaId).trim()
    if (url.isEmpty()) return null
    val transcript = localized(component.payload["transcript"]) ?: return audioStemData(url)
    return JsonObject(audioStemData(url) + mapOf("transcript" to localizedJson(transcript)))
}

/** 字词卡组件：复用知识库快照里的 Word，与 word_card 的 payload.word 同构。 */
private fun entryBlockData(component: ComponentInstance, context: LearnAdapterContext): JsonObject? {
    val word = entryCardWord(component, context) ?: return null
    return buildJsonObject {
        put("word", EJson.encodeToJsonElement(Word.serializer(), word))
    }
}
