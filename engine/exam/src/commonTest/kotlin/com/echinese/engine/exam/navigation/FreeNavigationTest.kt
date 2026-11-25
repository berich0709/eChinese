package com.echinese.engine.exam.navigation

import com.echinese.core.model.play.Group
import com.echinese.core.model.ext.Position
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FreeNavigationTest {
    private val first = Position(0, 0, 0)
    private val last = Position(2, 0, 1)

    @Test fun 任意题都可以跳即使分部已交卷() {
        assertTrue(FreeNavigation.canGo(first, last, emptySet()))
        assertTrue(FreeNavigation.canGo(last, first, setOf(0, 1)))
    }

    @Test fun 自由翻页不按分部交卷() {
        assertEquals("free", FreeNavigation.type)
        assertEquals(false, FreeNavigation.sectionSubmit)
    }

    @Test fun 自由翻页保持题组配置的音频次数() {
        assertNull(FreeNavigation.audioPlays(Group(id = "unlimited")))
        assertEquals(2, FreeNavigation.audioPlays(Group(id = "limited", audioPlays = 2)))
    }

    @Test fun 内置翻页策略包含三种() {
        assertEquals(listOf("free", "forward_only", "section_locked"), builtInNavigation().map { it.type })
    }
}
