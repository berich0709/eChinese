package com.echinese.core.model.play

import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.Item
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** CC-0：Item / Step 的 hints 与题组 group 契约、序列化往返、旧数据默认值。 */
class StepHintsGroupTest {

    private val hint = LocalizedText.of(Langs.ZH to "对老师要有礼貌。", Langs.ID to "Sopan kepada guru.")
    private val sharedBlock = StemBlock(
        type = "passage",
        data = JsonObject(mapOf("text" to JsonPrimitive("共享材料"))),
    )
    private val group = StepGroup(id = "gr_1", shared = listOf(sharedBlock), index = 1, count = 2)

    @Test
    fun step的提示与题组序列化往返() {
        val step = Step(id = "q_1", type = "single_choice", hints = listOf(hint), group = group)
        val json = EJson.encodeToString(Step.serializer(), step)
        val decoded = EJson.decodeFromString(Step.serializer(), json)
        assertEquals(step, decoded)
        assertEquals(listOf(hint), decoded.hints)
        assertEquals(group, decoded.group)
    }

    @Test
    fun item的提示与题组序列化往返() {
        val item = Item(
            id = "q_1",
            type = "single_choice",
            primaryPointId = "p_1",
            hints = listOf(hint),
            group = group,
        )
        val json = EJson.encodeToString(Item.serializer(), item)
        val decoded = EJson.decodeFromString(Item.serializer(), json)
        assertEquals(item, decoded)
        assertEquals(listOf(hint), decoded.hints)
        assertEquals(group, decoded.group)
    }

    @Test
    fun 旧数据没有提示和题组字段时取默认值() {
        val oldStep = EJson.decodeFromString(Step.serializer(), """{"id":"q_old","type":"single_choice"}""")
        assertEquals(emptyList<LocalizedText>(), oldStep.hints)
        assertNull(oldStep.group)
        val oldItem = EJson.decodeFromString(
            Item.serializer(),
            """{"id":"q_old","type":"single_choice","primaryPointId":"p_old"}""",
        )
        assertEquals(emptyList<LocalizedText>(), oldItem.hints)
        assertNull(oldItem.group)
    }

    @Test
    fun item转step透传提示与题组() {
        val item = Item(
            id = "q_1",
            type = "single_choice",
            primaryPointId = "p_1",
            hints = listOf(hint),
            group = group,
        )
        val step = item.toStep(tag = "retry", section = "practice")
        assertEquals(listOf(hint), step.hints)
        assertEquals(group, step.group)
        assertEquals("retry", step.tag)
        assertEquals("practice", step.section)
    }
}
