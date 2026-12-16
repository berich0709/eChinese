package com.echinese.core.data.learn

import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.StemBlock
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/*
 * 讲解组件（text / image / audio）→ 现有 explain_card 插件。
 *
 * 现有 explain_card 的 blocks 只支持段落 / 例句 / 强调等文字块，没有图片和音频块；
 * 图片、音频放进 step.stem（引擎在插件上方渲染题干块），explain_card 只负责标题。
 * 这样不新增插件、不改 engine:step，也不用把图片 / 音频硬塞进文字块。
 */
internal object LearnTextAdapter : LearnComponentAdapter {
    override val type = "text"
    override val maxVersion = 1

    override fun adapt(component: ComponentInstance, context: LearnAdapterContext): LearnAdaptation {
        val title = localized(component.payload["title"])
        val body = localized(component.payload["body"])
            ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        val payload = explainPayload(title ?: firstLineTitle(body), body)
        return LearnAdaptation.Adapted(context.item(type = "explain_card", payload = payload))
    }

    /** 标题只是讲解卡的抬头；没有标题时用正文第一行（最多 40 字），仍然来自内容数据。 */
    private fun firstLineTitle(body: LocalizedText): LocalizedText {
        val values = body.values.mapValues { (_, value) -> value.substringBefore('\n').trim().take(40) }
        return LocalizedText(values).takeIf { text -> text.values.values.any { it.isNotBlank() } } ?: LearnLabels.Explain
    }

    private fun explainPayload(title: LocalizedText, body: LocalizedText): JsonObject = buildJsonObject {
        put("title", localizedJson(title))
        put(
            "blocks",
            buildJsonArray {
                add(
                    buildJsonObject {
                        put("type", "p")
                        put("text", localizedJson(body))
                    },
                )
            },
        )
    }
}

internal object LearnImageAdapter : LearnComponentAdapter {
    override val type = "image"
    override val maxVersion = 1

    override fun adapt(component: ComponentInstance, context: LearnAdapterContext): LearnAdaptation {
        val id = component.mediaId() ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        val alt = localized(component.payload["alt"])
        val caption = localized(component.payload["caption"])
        val title = caption ?: alt ?: LearnLabels.Picture
        return LearnAdaptation.Adapted(
            context.item(
                type = "explain_card",
                payload = explainTitlePayload(title),
                stem = listOf(StemBlock(type = "image", data = imageStemData(context.mediaUrl(id), alt, caption))),
            ),
        )
    }
}

internal object LearnAudioAdapter : LearnComponentAdapter {
    override val type = "audio"
    override val maxVersion = 1

    override fun adapt(component: ComponentInstance, context: LearnAdapterContext): LearnAdaptation {
        val id = component.mediaId() ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        val transcript = localized(component.payload["transcript"])
        return LearnAdaptation.Adapted(
            context.item(
                type = "explain_card",
                payload = explainTitlePayload(transcript ?: LearnLabels.Listening),
                stem = listOf(StemBlock(type = "audio", data = audioStemData(context.mediaUrl(id)))),
            ),
        )
    }
}

/** 只有标题的 explain_card：ExplainCardPlugin 要求 title 非空，blocks 可以没有。 */
private fun explainTitlePayload(title: LocalizedText): JsonObject = buildJsonObject {
    put("title", localizedJson(title))
}
