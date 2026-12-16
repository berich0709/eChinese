package com.echinese.core.data.learn

import com.echinese.core.model.EJson
import com.echinese.core.model.play.Word
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/*
 * 字词卡组件（entry-card）→ 现有 word_card 插件。
 *
 * 组件只带 {entryId, partId}；卡片文字来自课程包的字词快照（knowledge.json），
 * 发布时已固化，学习端不再查字词库。条目缺失 / 词条没有拼音时返回 null（跳过这一步，不崩）。
 */
internal object LearnEntryCardAdapter : LearnComponentAdapter {
    override val type = "entry-card"
    override val maxVersion = 1

    override fun adapt(component: ComponentInstance, context: LearnAdapterContext): LearnAdaptation {
        val word = entryCardWord(component, context)
            ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        val payload = buildJsonObject {
            put("word", EJson.encodeToJsonElement(Word.serializer(), word))
        }
        return LearnAdaptation.Adapted(context.item(type = "word_card", payload = payload))
    }
}

/** 字词卡组件引用的条目（知识库快照里查不到 / 缺拼音时返回 null）；组合讲解卡的 entry 块复用它。 */
internal fun entryCardWord(component: ComponentInstance, context: LearnAdapterContext): Word? {
    val (entryId, partId) = entryRef(component.payload["entry"]) ?: return null
    return KnowledgeSnapshot(context.knowledge).word(entryId, partId, context.mediaUrl, context.uiLang())
}
