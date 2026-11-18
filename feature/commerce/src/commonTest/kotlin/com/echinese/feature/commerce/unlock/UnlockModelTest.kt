package com.echinese.feature.commerce.unlock

import com.echinese.core.data.api.EntitlementRepository
import com.echinese.core.data.api.RedeemResult
import com.echinese.core.data.mock.MockEntitlementRepository
import com.echinese.core.model.commerce.ContentRef
import com.echinese.core.model.commerce.Entitlement
import com.echinese.core.model.commerce.Offer
import com.echinese.core.model.commerce.covers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UnlockModelTest {
    private val now = 1_795_600_000_000L

    @Test
    fun `兑换成功后权益写入仓库并可被 covers`() = runTest {
        val repo = MockEntitlementRepository()
        val model = UnlockModel(repo, listOf("of-hsk4-mock"))

        model.onCodeChange("HSK4-MOCK-2026")
        assertTrue(model.activate())

        assertTrue(model.state.value.success)
        assertNull(model.state.value.errorKey)
        assertTrue(repo.entitlements.value.covers(ContentRef("paper_pack", "pp-hsk4-m2"), now))
    }

    @Test
    fun `兑换码错误返回 Failed 并进入错误状态`() = runTest {
        val repo = MockEntitlementRepository()
        val model = UnlockModel(repo, listOf("of-hsk4-mock"))

        model.onCodeChange("HSK4-MOCK-WRONG")
        assertFalse(model.activate())

        assertEquals("commerce.redeem_invalid", model.state.value.errorKey)
        assertFalse(model.state.value.success)
        assertEquals(
            RedeemResult.Failed("commerce.redeem_invalid"),
            repo.redeem("HSK4-MOCK-WRONG"),
        )
    }

    @Test
    fun `加载时只取仓库返回的第一个 offer`() = runTest {
        val model = UnlockModel(MockEntitlementRepository(), listOf("of-hsk-adv", "of-hsk2"))
        model.load()
        assertEquals("of-hsk2", model.state.value.offer?.id)
    }

    @Test
    fun 输入为空时不能激活() = runTest {
        val repo = CountingEntitlementRepository()
        val model = UnlockModel(repo, emptyList())

        model.onCodeChange("   ")
        assertFalse(model.state.value.canActivate)
        assertFalse(model.activate())
        assertEquals(0, repo.redeemCalls)
    }

    @Test
    fun 修改输入会清掉错误() = runTest {
        val model = UnlockModel(MockEntitlementRepository(), listOf("of-hsk4-mock"))
        model.onCodeChange("WRONG")
        assertFalse(model.activate())

        model.onCodeChange("H")
        assertNull(model.state.value.errorKey)
        assertFalse(model.state.value.success)
    }

    @Test
    fun `读取 offer 失败时保持默认标题`() = runTest {
        val model = UnlockModel(ThrowingEntitlementRepository(), listOf("of-1"))
        model.load()
        assertNull(model.state.value.offer)
    }
}

private class CountingEntitlementRepository : EntitlementRepository {
    var redeemCalls = 0
    override val entitlements = MutableStateFlow<List<Entitlement>>(emptyList())
    override suspend fun offers(ids: List<String>): List<Offer> = emptyList()
    override suspend fun redeem(code: String): RedeemResult {
        redeemCalls++
        return RedeemResult.Failed("commerce.redeem_invalid")
    }
}

private class ThrowingEntitlementRepository : EntitlementRepository {
    override val entitlements = MutableStateFlow<List<Entitlement>>(emptyList())
    override suspend fun offers(ids: List<String>): List<Offer> = error("offline")
    override suspend fun redeem(code: String): RedeemResult = error("offline")
}
