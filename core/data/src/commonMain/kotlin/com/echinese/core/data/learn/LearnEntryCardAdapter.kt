package com.echinese.core.data.learn

import com.echinese.core.model.EJson
import com.echinese.core.model.course.Item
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

    override fun toItem(component: ComponentInstance, context: LearnAdapterContext): Item? {
        val (entryId, partId) = entryRef(component.payload["entry"]) ?: return null
        val snapshot = KnowledgeSnapshot(context.knowledge)
        val word = snapshot.word(entryId, partId, context.mediaUrl, context.uiLang()) ?: return null
        val payload = buildJsonObject {
            put("word", EJson.encodeToJsonElement(Word.serializer(), word))
        }
        return context.item(type = "word_card", payload = payload)
    }
}
