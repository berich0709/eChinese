package com.echinese.shell.ai

import com.echinese.core.model.ai.AiCapabilities
import com.echinese.core.model.ai.AiSlotConfig
import com.echinese.core.model.ai.AiSlots
import com.echinese.core.model.config.AppConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** 宿主显示规则（sop/19 第 08 节）：总开关、插槽开关、未知插槽 / 能力、展开设置。 */
class AiSlotPlanTest {
    private val configs = AppConfig().aiSlots

    @Test
    fun 总开关关掉时全部不显示() {
        assertNull(
            aiSlotPlan(
                slot = AiSlots.STEP_AFTER_ANSWER,
                configs = configs,
                aiEnabled = false,
                aiExpanded = true,
                expandRequested = true,
            ),
        )
    }

    @Test
    fun 插槽开关关掉时不显示() {
        val disabled = listOf(AiSlotConfig(AiSlots.STEP_AFTER_ANSWER, listOf(AiCapabilities.EXPLAIN), enabled = false))
        assertNull(aiSlotPlan(AiSlots.STEP_AFTER_ANSWER, disabled, aiEnabled = true, aiExpanded = true, expandRequested = false))
    }

    @Test
    fun 客户端不认识的插槽不显示() {
        assertNull(aiSlotPlan("unknown.slot", configs, aiEnabled = true, aiExpanded = true, expandRequested = false))
    }

    @Test
    fun 配置里没有的插槽不显示() {
        assertNull(aiSlotPlan(AiSlots.STEP_AFTER_ANSWER, emptyList(), aiEnabled = true, aiExpanded = true, expandRequested = false))
    }

    @Test
    fun 能力一个都不认识时不显示() {
        val unknown = listOf(AiSlotConfig(AiSlots.STEP_AFTER_ANSWER, listOf("future.capability")))
        assertNull(aiSlotPlan(AiSlots.STEP_AFTER_ANSWER, unknown, aiEnabled = true, aiExpanded = true, expandRequested = false))
    }

    @Test
    fun 展开设置为false时先显示入口() {
        val plan = assertNotNull(
            aiSlotPlan(AiSlots.STEP_AFTER_ANSWER, configs, aiEnabled = true, aiExpanded = false, expandRequested = false),
        )
        assertEquals(AiSlotMode.Entry, plan.mode)
        assertEquals(AiCapabilities.EXPLAIN, plan.capability)
    }

    @Test
    fun 展开设置为true时直接请求() {
        val plan = assertNotNull(
            aiSlotPlan(AiSlots.STEP_AFTER_ANSWER, configs, aiEnabled = true, aiExpanded = true, expandRequested = false),
        )
        assertEquals(AiSlotMode.Request, plan.mode)
    }

    @Test
    fun 页面要求展开时忽略展开设置直接请求() {
        val plan = assertNotNull(
            aiSlotPlan(AiSlots.STEP_AFTER_ANSWER, configs, aiEnabled = true, aiExpanded = false, expandRequested = true),
        )
        assertEquals(AiSlotMode.Request, plan.mode)
    }

    @Test
    fun 其余认识的能力成为结果卡片的动作() {
        val mixed = listOf(
            AiSlotConfig(
                slot = AiSlots.STEP_AFTER_ANSWER,
                capabilities = listOf(AiCapabilities.EXPLAIN, AiCapabilities.SIMILAR, "future.capability"),
            ),
        )
        val plan = assertNotNull(aiSlotPlan(AiSlots.STEP_AFTER_ANSWER, mixed, aiEnabled = true, aiExpanded = true, expandRequested = false))
        assertEquals(AiCapabilities.EXPLAIN, plan.capability)
        assertEquals(listOf(AiCapabilities.SIMILAR), plan.actions)
    }

    @Test
    fun 四个默认插槽都能显示() {
        listOf(
            AiSlots.STEP_AFTER_ANSWER,
            AiSlots.TEXT_SENTENCE,
            AiSlots.SESSION_COMPLETE,
            AiSlots.NOTEBOOK_ITEM,
        ).forEach { slot ->
            assertNotNull(aiSlotPlan(slot, configs, aiEnabled = true, aiExpanded = false, expandRequested = false), slot)
        }
    }

    @Test
    fun 文案键按插槽和能力生成() {
        assertEquals("ai.slot.text_sentence.title", aiSlotTitleKey(AiSlots.TEXT_SENTENCE))
        assertEquals("ai.slot.session_complete.entry", aiSlotEntryKey(AiSlots.SESSION_COMPLETE))
        assertEquals("ai.action.similar", aiActionKey(AiCapabilities.SIMILAR))
        assertEquals("ai.slot.default.title", aiSlotTitleKey("unknown.slot"))
        assertEquals("ai.failure.quota", aiFailureKey(com.echinese.core.model.ai.AiFailure.QuotaExceeded))
    }
}
