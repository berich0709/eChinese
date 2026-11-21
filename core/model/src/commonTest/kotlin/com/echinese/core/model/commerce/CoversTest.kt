package com.echinese.core.model.commerce

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CoversTest {
    private val course5 = ContentRef("course", "hsk5")

    @Test fun 范围和编号都匹配才算拥有() {
        val e = listOf(Entitlement("e1", "course", listOf("hsk5", "hsk6"), "redeem_code"))
        assertTrue(e.covers(course5, 0))
        assertFalse(e.covers(ContentRef("course", "hsk7"), 0))
        assertFalse(e.covers(ContentRef("paper_pack", "hsk5"), 0))
    }

    @Test fun 编号为空表示整个范围() {
        assertTrue(listOf(Entitlement("e1", "course", emptyList(), "org")).covers(course5, 0))
    }

    @Test fun 只在有效期内生效() {
        val e = listOf(Entitlement("e1", "course", listOf("hsk5"), "pay", startMs = 100, endMs = 200))
        assertFalse(e.covers(course5, 99))
        assertTrue(e.covers(course5, 150))
        assertFalse(e.covers(course5, 200))
    }

    @Test fun 通配权益覆盖所有范围但不能带编号() {
        val all = listOf(Entitlement("dev", ALL_SCOPE, emptyList(), "dev"))
        assertTrue(all.covers(course5, 0))
        assertTrue(all.covers(ContentRef("paper_pack", "pp-1"), 0))
        assertFalse(listOf(Entitlement("dev", ALL_SCOPE, listOf("hsk5"), "dev")).covers(course5, 0))
    }
}
