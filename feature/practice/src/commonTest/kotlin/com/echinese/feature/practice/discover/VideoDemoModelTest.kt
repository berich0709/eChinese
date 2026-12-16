package com.echinese.feature.practice.discover

import com.echinese.core.designsystem.slot.VideoSession
import com.echinese.core.designsystem.slot.VideoSource
import com.echinese.core.designsystem.slot.VideoState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 视频 Demo：内置内容能解析、当前句 / 小句按时间算对、点词 / 点画面 / 单句循环 / 倍速 / 生词本。 */
class VideoDemoModelTest {
    private val content = VideoDemoContent.parse()

    private class FakeSession : VideoSession {
        override val state: StateFlow<VideoState> = MutableStateFlow(VideoState())
        val seeks = mutableListOf<Long>()
        var plays = 0
        var pauses = 0
        var lastSpeed = 1f
        override fun load(source: VideoSource, startMs: Long, autoPlay: Boolean) {}
        override fun play() { plays++ }
        override fun pause() { pauses++ }
        override fun seekTo(positionMs: Long) { seeks += positionMs }
        override fun setSpeed(speed: Float) { lastSpeed = speed }
        override fun release() {}
    }

    private fun playing(ms: Long) = VideoState(phase = VideoState.Phase.Playing, positionMs = ms, durationMs = 151_000L)

    @Test
    fun parsesBundledContent() {
        assertEquals(24, content.sentences.size)
        assertEquals(187, content.dict.size)
        assertEquals("CC BY 4.0", content.source.license)
        assertTrue(content.summary.words.isNotEmpty())
        // 时间递增，每句都有词，小句起点不早于句首。
        content.sentences.zipWithNext().forEach { (a, b) -> assertTrue(a.startMs <= b.startMs) }
        content.sentences.forEach { s ->
            assertTrue(s.tokens.isNotEmpty(), s.zh)
            assertTrue(s.clauseStartsMs.first() >= s.startMs - 1, s.zh)
        }
        // 第 4 句（下标 3）：「恢复」在词典里，标 HSK 5。
        val sentence = content.sentences[3]
        assertTrue(sentence.zh.startsWith("3月13日"))
        assertEquals("5", content.dict.getValue("恢复").hsk)
        assertTrue(3 in content.occurrences("恢复"))
        // 语法点（数据里是对象）能读出来；每句的小句时间递增、个数与分词一致。
        assertTrue(content.sentences.any { it.grammar.isNotEmpty() })
        content.sentences.forEach { s ->
            assertEquals(s.tokens.last().clause + 1, s.clauseStartsMs.size, s.zh)
            s.clauseStartsMs.zipWithNext().forEach { (a, b) -> assertTrue(a < b, s.zh) }
        }
    }

    @Test
    fun sentenceAndClauseFollowPosition() {
        val sentences = content.sentences
        assertEquals(-1, demoSentenceAt(sentences, sentences.first().startMs - 1))
        sentences.forEachIndexed { i, s ->
            assertEquals(i, demoSentenceAt(sentences, s.startMs))
            assertEquals(0, demoClauseAt(s, s.startMs))
            s.clauseStartsMs.forEachIndexed { c, start -> assertEquals(c, demoClauseAt(s, start)) }
        }
        assertEquals(sentences.lastIndex, demoSentenceAt(sentences, Long.MAX_VALUE))
    }

    @Test
    fun tapWordPausesAndOpensLookup() {
        val session = FakeSession()
        val model = VideoDemoModel(content, session, audio = null)
        model.onVideoState(playing(content.sentences[3].startMs + 100))
        assertEquals(3, model.state.value.sentence)

        model.tapWord("恢复")
        assertEquals(DemoSheet.Word, model.state.value.sheet)
        assertEquals("恢复", model.state.value.word)
        assertEquals(1, session.pauses)

        model.tapWord("不存在的词")
        assertEquals("恢复", model.state.value.word)

        model.toggleSaved("恢复")
        assertEquals(listOf("恢复"), model.state.value.saved)
        model.toggleSaved("恢复")
        assertTrue(model.state.value.saved.isEmpty())

        model.closeSheet()
        assertEquals(DemoSheet.None, model.state.value.sheet)
        assertNull(model.state.value.word)
    }

    @Test
    fun tapVideoWhilePlayingExplainsSentence() {
        val session = FakeSession()
        val model = VideoDemoModel(content, session, audio = null)
        model.onVideoState(playing(content.sentences[5].startMs + 10))
        model.tapVideo()
        assertEquals(DemoSheet.Explain, model.state.value.sheet)
        assertFalse(model.state.value.playing)
        model.tapVideo()
        assertEquals(DemoSheet.None, model.state.value.sheet)
        assertEquals(1, session.plays)
    }

    @Test
    fun loopJumpsBackToSentenceStart() {
        val session = FakeSession()
        val model = VideoDemoModel(content, session, audio = null)
        val s = content.sentences[2]
        model.onVideoState(playing(s.startMs + 10))
        model.toggleLoop()
        model.onVideoState(playing(s.endMs + 50))
        assertEquals(listOf(s.startMs), session.seeks)
        assertEquals(2, model.state.value.sentence)
    }

    @Test
    fun seekAndSpeed() {
        val session = FakeSession()
        val model = VideoDemoModel(content, session, audio = null)
        model.seekToSentence(7)
        assertEquals(listOf(content.sentences[7].startMs), session.seeks)
        assertEquals(7, model.state.value.sentence)
        model.nextSentence()
        assertEquals(8, model.state.value.sentence)
        model.previousSentence()
        assertEquals(7, model.state.value.sentence)

        model.cycleSpeed()
        assertEquals(1.25f, session.lastSpeed)
        model.cycleSpeed()
        assertEquals(0.75f, session.lastSpeed)
        assertEquals("2:31", demoTimeLabel(151_000L))
        assertEquals("0:05", demoTimeLabel(5_400L))
    }
}
