package com.echinese.engine.exam.navigation

import com.echinese.core.model.play.Group
import com.echinese.core.model.ext.Position
import com.echinese.engine.exam.session.answer
import com.echinese.engine.exam.session.examplePaper
import com.echinese.engine.exam.session.harness
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SectionLockedNavigationTest {
    private val first = Position(0, 0, 0)
    private val second = Position(0, 0, 1)
    private val reading = Position(1, 0, 0)

    @Test fun 分部内自由翻跨分部必须先交本分部() {
        assertTrue(SectionLockedNavigation.canGo(first, second, emptySet()))
        assertTrue(SectionLockedNavigation.canGo(second, first, emptySet()))
        assertFalse(SectionLockedNavigation.canGo(first, reading, emptySet()))
        assertFalse(SectionLockedNavigation.canGo(first, Position(2, 0, 1), emptySet()))
        assertFalse(SectionLockedNavigation.canGo(reading, first, emptySet()))
    }

    @Test fun 已交分部不能进入() {
        assertTrue(SectionLockedNavigation.canGo(reading, Position(1, 0, 1), setOf(0)))
        assertFalse(SectionLockedNavigation.canGo(reading, first, setOf(0)))
        assertFalse(SectionLockedNavigation.canGo(first, second, setOf(0)))
        assertFalse(SectionLockedNavigation.canGo(reading, first, setOf(0, 1)))
    }

    @Test fun 按分部交卷且音频默认只播一次() {
        assertEquals("section_locked", SectionLockedNavigation.type)
        assertTrue(SectionLockedNavigation.sectionSubmit)
        assertEquals(1, SectionLockedNavigation.audioPlays(Group(id = "default")))
        assertEquals(3, SectionLockedNavigation.audioPlays(Group(id = "override", audioPlays = 3)))
    }

    @Test fun 示例试卷交本分部后锁定并开放下一分部() = runTest {
        val session = harness(examplePaper()).session

        assertEquals(first, session.state.value.position)
        assertTrue(session.next())
        assertTrue(session.prev())
        assertFalse(session.go(reading))
        assertFalse(session.go(Position(2, 0, 1)))
        assertEquals(first, session.state.value.position)

        session.onResponse("pq1", answer("B"))
        session.submitSection()
        assertEquals(setOf(0), session.state.value.submittedSections)
        assertEquals(reading, session.state.value.position)

        assertFalse(session.go(second))
        assertFalse(session.prev())
        session.onResponse("pq1", answer("A"))
        assertEquals(answer("B"), session.state.value.responses["pq1"])
        assertFalse(session.go(Position(2, 0, 0)))

        session.onResponse("pq3", answer("B"))
        session.submitSection()
        assertEquals(setOf(0, 1), session.state.value.submittedSections)
        assertEquals(Position(2, 0, 0), session.state.value.position)
        assertFalse(session.go(reading))

        assertTrue(session.next())
        assertEquals(Position(2, 0, 1), session.state.value.position)
        assertTrue(session.prev())

        session.submitSection()
        assertTrue(session.state.value.finished)
        assertEquals(setOf(0, 1, 2), session.state.value.submittedSections)
        assertNotNull(session.result.value)
    }

    @Test fun 示例试卷音频在分部切换后仍只播一次() = runTest {
        val session = harness(examplePaper()).session

        assertTrue(session.canPlayAudio("g1"))
        session.onAudioPlayed("g1")
        assertFalse(session.canPlayAudio("g1"))
        assertEquals(1, session.state.value.audioPlays["g1"])

        assertTrue(session.canPlayAudio("g2"))
        session.onAudioPlayed("g2")
        assertFalse(session.canPlayAudio("g2"))
        assertEquals(1, session.state.value.audioPlays["g2"])

        session.submitSection()
        assertFalse(session.canPlayAudio("g1"))
        assertFalse(session.canPlayAudio("g2"))
    }
}
