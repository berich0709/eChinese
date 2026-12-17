package com.echinese.feature.practice.discover

import com.echinese.core.designsystem.slot.VideoState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 视频 Demo：内置内容（含印尼语讲解）能解析、当前句 / 小句按时间算对、点词 / 全屏右侧栏 / 生词本。 */
class VideoDemoModelTest {
    private val content = VideoDemoContent.parse()

    private fun playing(ms: Long) = VideoState(phase = VideoState.Phase.Playing, positionMs = ms, durationMs = 151_000L)

    @Test
    fun parsesBundledContentWithIndonesianNotes() {
        assertEquals(24, content.sentences.size)
        assertEquals(187, content.dict.size)
        assertEquals("CC BY 4.0", content.source.license)
        // 每个词都有印尼语用法；重点词都有提示和搭配；每句的语法点都有例句。
        assertTrue(content.dict.values.all { !it.noteId.isNullOrBlank() })
        val keys = content.sentences.flatMap { it.cards }.toSet()
        keys.forEach { w ->
            val e = content.dict.getValue(w)
            assertTrue(!e.tipId.isNullOrBlank() && e.colloc.isNotEmpty(), w)
        }
        assertTrue(content.sentences.all { s -> s.grammar.all { it.examples.isNotEmpty() } })
        val zhongyu = content.dict.getValue("终于")
        assertEquals("3", zhongyu.hsk)
        assertTrue(zhongyu.examples.first().py.isNotBlank())
        assertEquals(6, content.summary.grammarDetail.size)
        // 小句时间递增、个数与分词一致。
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
            s.clauseStartsMs.forEachIndexed { c, start -> assertEquals(c, demoClauseAt(s, start)) }
        }
    }

    @Test
    fun tapWordOpensWordPanelAndSavedToggles() {
        val model = VideoDemoModel(content, controller = null, audio = null)
        model.onVideoState(playing(content.sentences[3].startMs + 100))
        assertEquals(3, model.state.value.sentence)
        assertTrue(model.state.value.playing)

        model.tapWord("恢复")
        assertEquals(DemoPanel.Word, model.state.value.panel)
        assertEquals("恢复", model.state.value.word)
        assertFalse(model.state.value.playing)

        model.tapWord("不存在的词")
        assertEquals("恢复", model.state.value.word)

        model.toggleSaved("恢复")
        assertEquals(listOf("恢复"), model.state.value.saved)
        model.toggleSaved("恢复")
        assertTrue(model.state.value.saved.isEmpty())

        model.closePanel()
        assertEquals(DemoPanel.None, model.state.value.panel)
        assertNull(model.state.value.word)
    }

    @Test
    fun fullscreenPanelClosesWhenLeavingFullscreen() {
        val model = VideoDemoModel(content, controller = null, audio = null)
        model.onVideoState(playing(10_000), fullscreen = true)
        model.togglePanel(DemoPanel.Explain)
        assertEquals(DemoPanel.Explain, model.state.value.panel)
        model.togglePanel(DemoPanel.Explain)
        assertEquals(DemoPanel.None, model.state.value.panel)

        model.togglePanel(DemoPanel.Summary)
        model.onVideoState(playing(10_200), fullscreen = false)
        assertEquals(DemoPanel.None, model.state.value.panel)
        assertFalse(model.state.value.fullscreen)
    }

    @Test
    fun sentenceNavigationAndTabs() {
        val model = VideoDemoModel(content, controller = null, audio = null)
        assertEquals(0, model.state.value.explainIndex)
        model.seekToSentence(7, autoPlay = false)
        assertEquals(7, model.state.value.sentence)
        model.nextSentence()
        assertEquals(8, model.state.value.sentence)
        model.previousSentence()
        assertEquals(7, model.state.value.sentence)
        model.selectTab(DemoTab.Summary)
        assertEquals(DemoTab.Summary, model.state.value.tab)
        model.toggleLoop()
        assertTrue(model.state.value.loop)
        assertEquals("2:31", demoTimeLabel(151_000L))
    }
}
