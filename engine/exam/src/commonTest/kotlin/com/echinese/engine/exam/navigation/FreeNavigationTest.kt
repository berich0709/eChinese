package com.echinese.engine.exam.navigation

import com.echinese.core.model.ext.Position
import kotlin.test.Test
import kotlin.test.assertEquals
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

    @Test fun 内置翻页策略只有free() {
        assertEquals(listOf("free"), builtInNavigation().map { it.type })
    }
}
