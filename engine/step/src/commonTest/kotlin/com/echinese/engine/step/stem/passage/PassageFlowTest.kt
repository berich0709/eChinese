package com.echinese.engine.step.stem.passage

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PassageFlowTest {
    @Test
    fun 按可用宽度换行并保留每格句子下标() {
        val layout = layoutPassage(
            cells = listOf(
                PassageCell(0, 0, 10f),
                PassageCell(1, 0, 10f),
                PassageCell(2, 1, 10f),
            ),
            maxWidthPx = 25f,
            lineStepPx = 10f,
        )
        assertEquals(listOf(0, 0, 1), layout.cells.map { it.line })
        assertEquals(0, layout.cellAt(1f, 1f)?.sentenceIndex)
        assertEquals(0, layout.cellAt(19f, 1f)?.sentenceIndex)
        assertEquals(1, layout.cellAt(1f, 11f)?.sentenceIndex)
    }

    @Test
    fun 点行尾空白归到该行最后一个字() {
        val layout = layoutPassage(
            cells = listOf(PassageCell(0, 0, 10f), PassageCell(1, 1, 10f)),
            maxWidthPx = 25f,
            lineStepPx = 10f,
        )
        assertEquals(1, layout.cellAt(24f, 1f)?.sentenceIndex)
    }

    @Test
    fun 空段落不崩溃() {
        val layout = layoutPassage(emptyList(), maxWidthPx = 100f, lineStepPx = 10f)
        assertNull(layout.cellAt(0f, 0f))
    }
}
