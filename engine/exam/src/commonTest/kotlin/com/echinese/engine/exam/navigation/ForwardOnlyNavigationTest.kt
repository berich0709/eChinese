package com.echinese.engine.exam.navigation

import com.echinese.core.model.exam.Group
import com.echinese.core.model.ext.Position
import com.echinese.engine.exam.session.answer
import com.echinese.engine.exam.session.examplePaper
import com.echinese.engine.exam.session.harness
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ForwardOnlyNavigationTest {
    private val first = Position(0, 0, 0)
    private val second = Position(0, 0, 1)
    private val last = Position(2, 0, 1)

    @Test fun 只能跳到当前位置或之后的题() {
        assertTrue(ForwardOnlyNavigation.canGo(first, first, emptySet()))
        assertTrue(ForwardOnlyNavigation.canGo(first, second, emptySet()))
        assertTrue(ForwardOnlyNavigation.canGo(first, last, emptySet()))
        assertFalse(ForwardOnlyNavigation.canGo(second, first, emptySet()))
        assertFalse(ForwardOnlyNavigation.canGo(last, first, emptySet()))
        assertFalse(ForwardOnlyNavigation.canGo(Position(1, 0, 0), second, setOf(0)))
    }

    @Test fun 不按分部交卷且音频默认只播一次() {
        assertEquals("forward_only", ForwardOnlyNavigation.type)
        assertFalse(ForwardOnlyNavigation.sectionSubmit)
        assertEquals(1, ForwardOnlyNavigation.audioPlays(Group(id = "default")))
        assertEquals(3, ForwardOnlyNavigation.audioPlays(Group(id = "override", audioPlays = 3)))
    }

    @Test fun 示例试卷只能往后翻不能回翻() = runTest {
        val paper = examplePaper().copy(navigation = "forward_only")
        val session = harness(paper).session

        assertEquals(first, session.state.value.position)
        session.onResponse("pq1", answer("B"))

        assertTrue(session.next())
        assertEquals(second, session.state.value.position)
        assertTrue(session.next())
        assertEquals(Position(1, 0, 0), session.state.value.position)

        assertFalse(session.prev())
        assertFalse(session.go(first))
        assertEquals(Position(1, 0, 0), session.state.value.position)
        assertEquals(answer("B"), session.state.value.responses["pq1"])

        assertTrue(session.go(last))
        assertEquals(last, session.state.value.position)
        assertFalse(session.next())
    }

    @Test fun 示例试卷音频默认只播一次() = runTest {
        val paper = examplePaper().copy(navigation = "forward_only")
        val session = harness(paper).session

        assertTrue(session.canPlayAudio("g1"))
        session.onAudioPlayed("g1")
        assertFalse(session.canPlayAudio("g1"))
        session.onAudioPlayed("g1")
        assertEquals(1, session.state.value.audioPlays["g1"])

        assertTrue(session.canPlayAudio("g2"))
        session.onAudioPlayed("g2")
        assertFalse(session.canPlayAudio("g2"))
        assertEquals(1, session.state.value.audioPlays["g2"])

        assertFalse(session.canPlayAudio("missing"))
    }
}
