package com.echinese.core.model.study

import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.StrokeShape

import com.echinese.core.model.EJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Z-09 契约：KnowledgePoint.Char.strokeOrder（StrokeShape(name, path, median)）。
 * 带笔顺的字能解析并往返；不带笔顺的老数据默认为空，不能因为新增字段解析失败。
 */
class StrokeOrderParseTest {
    @Test
    fun 字考点带笔顺能解析并往返() {
        val json = """{"kind":"char","id":"C-口","level":1,"version":1,"char":"口","pinyin":["kǒu"],
          "readLevel":1,"writeLevel":1,"strokeOrder":[
            {"name":"竖","path":"M28 22V82","median":[[28,22],[28,52],[28,82]]},
            {"name":"横折","median":[[28,22],[76,22],[76,82]]},
            {"name":"点","path":null,"median":[[50,30]]}
          ]}"""

        val char = assertIs<KnowledgePoint.Char>(EJson.decodeFromString<KnowledgePoint>(json))

        assertEquals(3, char.strokeOrder.size)
        val vertical = char.strokeOrder[0]
        assertEquals("竖", vertical.name)
        assertEquals("M28 22V82", vertical.path)
        assertEquals(listOf(28f, 52f), vertical.median[1])
        val turn = char.strokeOrder[1]
        assertNull(turn.path)
        assertEquals(listOf(76f, 82f), turn.median.last())
        assertEquals(listOf(50f, 30f), char.strokeOrder[2].median.single())

        // 上报 / 缓存往返不丢笔画。
        val back = EJson.decodeFromString<KnowledgePoint>(EJson.encodeToString<KnowledgePoint>(char))
        assertEquals(char, back)
    }

    @Test
    fun 不带笔顺的字解析为空列表() {
        val json = """{"kind":"char","id":"C-碗","level":3,"version":1,"char":"碗","pinyin":["wǎn"],
          "readLevel":1,"writeLevel":2,"componentIds":["C-石"]}"""

        val char = assertIs<KnowledgePoint.Char>(EJson.decodeFromString<KnowledgePoint>(json))

        assertTrue(char.strokeOrder.isEmpty())
        assertEquals(listOf("C-石"), char.componentIds)
    }

    @Test
    fun 笔顺数据缺median时按空默认值解析() {
        val json = """{"kind":"char","id":"C-口","level":1,"char":"口","strokeOrder":[{"name":"横","path":"M20 40H80"}]}"""

        val char = assertIs<KnowledgePoint.Char>(EJson.decodeFromString<KnowledgePoint>(json))

        assertEquals(1, char.strokeOrder.size)
        assertEquals("横", char.strokeOrder.single().name)
        assertTrue(char.strokeOrder.single().median.isEmpty())
    }
}
