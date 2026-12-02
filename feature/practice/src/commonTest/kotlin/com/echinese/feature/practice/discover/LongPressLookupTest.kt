package com.echinese.feature.practice.discover

import com.echinese.core.data.api.DictionaryRepository
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.DictEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 长按查词加入生词本：有考点 id 时直接写收藏，考纲外的字不写。 */
class LongPressLookupTest {

    private val tea = DictEntry(
        char = "茶",
        pinyin = "chá",
        meaning = LocalizedText.of(Langs.ID to "teh", Langs.EN to "tea", Langs.ZH to "茶"),
        pointId = "C-茶",
    )

    private fun state(entry: DictEntry?, favorited: MutableList<String>) = LongPressLookupState(
        scope = CoroutineScope(Dispatchers.Unconfined),
        lookup = FakeDictionary(entry),
        onFavorite = { pointId -> favorited += pointId },
    )

    @Test
    fun 长按查词加入生词本直接收藏考点() {
        val favorited = mutableListOf<String>()
        val state = state(tea, favorited)

        state.onLongPress(0, "茶")
        state.markAdded()

        assertEquals(listOf("C-茶"), favorited)
        assertTrue(state.added)
    }

    @Test
    fun 考纲外的字没有考点id时不收藏也不显示已加入() {
        val favorited = mutableListOf<String>()
        val state = state(tea.copy(pointId = null), favorited)

        state.onLongPress(0, "茶")
        state.markAdded()

        assertTrue(favorited.isEmpty())
        assertFalse(state.added)
    }

    private class FakeDictionary(private val entry: DictEntry?) : DictionaryRepository {
        override suspend fun lookup(char: String): DictEntry? = entry?.takeIf { it.char == char }
    }
}
