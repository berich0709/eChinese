package com.echinese.shell.ai

import com.echinese.core.data.ai.AiAvailabilityApi
import com.echinese.core.data.ai.AiAvailabilityStatus
import com.echinese.core.data.ai.AiScenarioAvailability
import com.echinese.core.model.ai.AiSlots
import com.echinese.core.model.config.AppConfig
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** REQ-020：AiAvailabilityCache（5 分钟 TTL + 失败降级 + 账号清理）与 aiSlotPlan 远端可用性融合单测。 */
class AiAvailabilityIntegrationTest {

    private val configs = AppConfig().aiSlots

    @Test
    fun 后端明确返回available为false时隐藏插槽而未声明或可用时保持本地行为() {
        val remote = mapOf(
            "step.after-answer" to AiScenarioAvailability(available = false, status = AiAvailabilityStatus.Unavailable, reason = "budget_exhausted"),
            "text.sentence" to AiScenarioAvailability(available = true, status = AiAvailabilityStatus.Degraded, reason = "primary_unavailable"),
        )

        // step.after_answer 自动映射到 step.after-answer -> 隐藏
        assertNull(
            aiSlotPlan(
                slot = AiSlots.STEP_AFTER_ANSWER,
                configs = configs,
                aiEnabled = true,
                aiExpanded = true,
                expandRequested = false,
                remoteAvailability = remote,
            ),
        )
        // text.sentence 后端 degraded 仍可用 -> 正常显示
        assertNotNull(
            aiSlotPlan(
                slot = AiSlots.TEXT_SENTENCE,
                configs = configs,
                aiEnabled = true,
                aiExpanded = false,
                expandRequested = false,
                remoteAvailability = remote,
            ),
        )
        // session.complete 未在后端声明 -> 保持既有本地配置不退化
        assertNotNull(
            aiSlotPlan(
                slot = AiSlots.SESSION_COMPLETE,
                configs = configs,
                aiEnabled = true,
                aiExpanded = false,
                expandRequested = false,
                remoteAvailability = remote,
            ),
        )
    }

    @Test
    fun availabilityCache在5分钟TTL内复用结果并在过期或clear后重新拉取() = runTest {
        var now = 10_000L
        var calls = 0
        var lastRequested: List<String> = emptyList()
        val api = object : AiAvailabilityApi {
            override suspend fun availability(scenarios: List<String>): Map<String, AiScenarioAvailability> {
                calls++
                lastRequested = scenarios
                return mapOf(
                    "step.after-answer" to AiScenarioAvailability(available = calls != 2, status = if (calls == 2) AiAvailabilityStatus.Disabled else AiAvailabilityStatus.Available),
                )
            }
        }
        val cache = AiAvailabilityCache(api = api, clock = Clock { now }, ttlMs = AI_AVAILABILITY_TTL_MS)

        cache.refreshIfStale(listOf(AiSlots.STEP_AFTER_ANSWER))
        assertEquals(1, calls)
        assertEquals(listOf("step.after-answer"), lastRequested, "下划线应转为连字符匹配后端契约")
        assertEquals(true, cache.snapshot.value["step.after-answer"]?.available)

        // 4 分钟后仍在 TTL 内：不重复请求
        now += 4 * 60 * 1000L
        cache.refreshIfStale(listOf(AiSlots.STEP_AFTER_ANSWER))
        assertEquals(1, calls)

        // 超过 5 分钟 TTL：重新拉取并刷新快照
        now += 2 * 60 * 1000L
        cache.refreshIfStale(listOf(AiSlots.STEP_AFTER_ANSWER))
        assertEquals(2, calls)
        assertEquals(false, cache.snapshot.value["step.after-answer"]?.available)

        // 退出登录清空缓存后立即重新可拉取
        cache.clear()
        assertTrue(cache.snapshot.value.isEmpty())
        cache.refreshIfStale(listOf(AiSlots.STEP_AFTER_ANSWER))
        assertEquals(3, calls)
    }

    @Test
    fun 后端返回null降级或未登录时不覆盖既有本地行为() = runTest {
        var calls = 0
        val api = object : AiAvailabilityApi {
            override suspend fun availability(scenarios: List<String>): Map<String, AiScenarioAvailability>? {
                calls++
                return null
            }
        }
        val disabledCache = AiAvailabilityCache(api = api, clock = Clock { 1_000L }, isEnabled = { false })
        disabledCache.refreshIfStale(listOf(AiSlots.TEXT_SENTENCE))
        assertEquals(0, calls)
        assertTrue(disabledCache.snapshot.value.isEmpty())

        val failingCache = AiAvailabilityCache(api = api, clock = Clock { 1_000L }, isEnabled = { true })
        failingCache.refreshIfStale(listOf(AiSlots.TEXT_SENTENCE))
        assertEquals(1, calls)
        assertTrue(failingCache.snapshot.value.isEmpty())
        assertNotNull(
            aiSlotPlan(
                slot = AiSlots.TEXT_SENTENCE,
                configs = configs,
                aiEnabled = true,
                aiExpanded = false,
                expandRequested = false,
                remoteAvailability = failingCache.snapshot.value,
            ),
        )
    }
}
