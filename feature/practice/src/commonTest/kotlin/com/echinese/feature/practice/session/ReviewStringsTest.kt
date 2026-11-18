package com.echinese.feature.practice.session

import com.echinese.core.designsystem.i18n.problems
import kotlin.test.Test
import kotlin.test.assertEquals

class ReviewStringsTest {
    @Test
    fun 文案表三种语言完整且键名带前缀() {
        assertEquals(emptyList(), ReviewStrings.problems())
    }

    @Test
    fun 每种来源映射到自己的副标题文案键() {
        val expected = mapOf(
            "due" to "practice.review.subtitle.due",
            "wrong" to "practice.review.subtitle.wrong",
            "words" to "practice.review.subtitle.words",
            "tone" to "practice.review.subtitle.tone",
            "listening" to "practice.review.subtitle.listening",
            "reading" to "practice.review.subtitle.reading",
            "hanzi" to "practice.review.subtitle.hanzi",
        )
        expected.forEach { (source, key) ->
            assertEquals(key, reviewSubtitleKey(source), "来源 $source")
        }
    }

    @Test
    fun 未知来源回退到今日复习() {
        assertEquals("practice.review.subtitle.due", reviewSubtitleKey("unknown"))
    }

    @Test
    fun 用到的副标题键都在文案表里() {
        val sources = listOf("due", "wrong", "words", "tone", "listening", "reading", "hanzi", "unknown")
        val missing = sources.map(::reviewSubtitleKey).filterNot { it in ReviewStrings.id }
        assertEquals(emptyList(), missing)
    }
}
