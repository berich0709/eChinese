package com.echinese.core.data.learn

import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.Item
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** REQ-009：后端题索引在切换界面语言后自动失效并重置全量索引标记，防止错题 / 复习读到旧语言译文。 */
class LearnItemIndexTest {

    private fun item(id: String, lang: String) = Item(
        id = id,
        type = "single_choice",
        primaryPointId = "ls_1",
        instruction = LocalizedText.of(lang to "$lang:$id"),
    )

    @Test
    fun 同语言读写命中缓存并保留indexed标记() {
        var current = Langs.ID
        val index = LearnItemIndex { current }

        assertFalse(index.indexed)
        index.putAll(mapOf("q1" to item("q1", Langs.ID)))
        index.indexed = true

        assertTrue(index.indexed)
        assertEquals("id:q1", index["q1"]?.instruction?.get(Langs.ID))
    }

    @Test
    fun 切换语言后自动清空旧语言缓存并重置indexed() {
        var current = Langs.ID
        val index = LearnItemIndex { current }

        index.putAll(mapOf("q1" to item("q1", Langs.ID)))
        index.indexed = true
        assertTrue(index.indexed)

        // 切换到英文：读取即失效，避免串语。
        current = Langs.EN
        assertNull(index["q1"])
        assertFalse(index.indexed)

        // 按英文重新写入后可正常命中。
        index.putAll(mapOf("q1" to item("q1", Langs.EN)))
        index.indexed = true
        assertTrue(index.indexed)
        assertEquals("en:q1", index["q1"]?.instruction?.get(Langs.EN))
    }
}
