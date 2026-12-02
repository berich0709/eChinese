package com.echinese.feature.practice.discover

import com.echinese.core.model.ai.AiScenario
import com.echinese.core.model.study.Purpose
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 情景对话按 6 大类分组：顺序、主目的置顶、未知类别归「其他」。 */
class ScenarioGroupsTest {

    private fun scenario(id: String, category: String?): AiScenario = AiScenario(
        id = id,
        title = discoverText(id),
        aiRole = discoverText("AI"),
        userRole = discoverText("Saya"),
        opening = "你好",
        category = category,
    )

    private val scenarios = listOf(
        scenario("u1", "self_intro"),
        scenario("u2", "food"),
        scenario("u3", "shopping"),
        scenario("u4", "transport"),
        scenario("u5", "family"),
        scenario("u6", "work"),
    )

    @Test
    fun 考级目的按产品顺序分六组() {
        val groups = scenarioGroups(scenarios, Purpose.EXAM)
        assertEquals(
            listOf("self_intro", "food", "shopping", "transport", "family", "work"),
            groups.map { it.category },
        )
        assertTrue(groups.all { it.scenarios.size == 1 })
    }

    @Test
    fun 职场目的把职场沟通置顶() {
        val groups = scenarioGroups(scenarios, Purpose.WORK)
        assertEquals("work", groups.first().category)
        assertEquals(
            listOf("work", "self_intro", "food", "shopping", "transport", "family"),
            groups.map { it.category },
        )
    }

    @Test
    fun 日常生活目的把家庭日常置顶() {
        val groups = scenarioGroups(scenarios, Purpose.DAILY)
        assertEquals("family", groups.first().category)
        assertEquals(
            listOf("family", "self_intro", "food", "shopping", "transport", "work"),
            groups.map { it.category },
        )
    }

    @Test
    fun 未知和空的类别归到其他并排最后() {
        val withOther = scenarios + scenario("x1", null) + scenario("x2", "future_category")
        val groups = scenarioGroups(withOther, Purpose.EXAM)
        assertEquals("other", groups.last().category)
        assertEquals(listOf("x1", "x2"), groups.last().scenarios.map { it.id })
        assertEquals(7, groups.size)
    }

    @Test
    fun 空列表不产生分组() {
        assertEquals(emptyList(), scenarioGroups(emptyList(), Purpose.EXAM))
    }
}
