package com.echinese.app.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 震动波形规则（体感规范第 3 节）：点选 10ms 轻、答对双击、答错稍长。 */
class HapticPatternsTest {
    @Test
    fun 点选是10毫秒轻震() {
        assertEquals(10L, TAP_DURATION_MS)
    }

    @Test
    fun 答错比点选稍长() {
        assertTrue(ERROR_DURATION_MS > TAP_DURATION_MS)
    }

    @Test
    fun 答对是两次短震() {
        // 波形从「停」开始：停 → 震 → 停 → 震，两次震动各 12ms。
        assertEquals(4, SUCCESS_WAVEFORM.size)
        assertEquals(0L, SUCCESS_WAVEFORM[0])
        assertTrue(SUCCESS_WAVEFORM[1] > 0, "第一下要震")
        assertTrue(SUCCESS_WAVEFORM[2] > 0, "两下之间要有停顿")
        assertTrue(SUCCESS_WAVEFORM[3] > 0, "第二下要震")
        assertEquals(listOf(0, SUCCESS_AMPLITUDE, 0, SUCCESS_AMPLITUDE), SUCCESS_AMPLITUDES.toList())
    }
}
