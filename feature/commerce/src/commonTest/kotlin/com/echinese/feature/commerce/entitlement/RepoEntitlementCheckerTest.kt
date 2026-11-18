package com.echinese.feature.commerce.entitlement

import com.echinese.core.data.api.EntitlementRepository
import com.echinese.core.platform.api.Clock
import com.echinese.core.data.api.RedeemResult
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.commerce.Access
import com.echinese.core.model.commerce.ContentRef
import com.echinese.core.model.commerce.Entitlement
import com.echinese.core.model.commerce.Offer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals

class RepoEntitlementCheckerTest {
    private val now = 1_795_600_000_000L
    private val ref = ContentRef(scope = "course", id = "hsk5")

    private fun checker(initial: List<Entitlement>, offers: List<Offer> = emptyList()) =
        RepoEntitlementChecker(FakeEntitlementRepository(initial), Clock { now }, offers)

    @Test
    fun `有覆盖内容的权益时返回 Granted`() {
        val entitlement = Entitlement(
            id = "en-1",
            scope = "course",
            refIds = listOf("hsk5"),
            source = "redeem_code",
        )
        assertEquals(Access.Granted, checker(listOf(entitlement)).access(ref))
    }

    @Test
    fun `没有权益时返回 Locked 并带上解锁入口`() {
        val offer = Offer(id = "of-hsk-adv", title = LocalizedText.of("id" to "Buka HSK 5–9"))
        assertEquals(Access.Locked(listOf(offer)), checker(emptyList(), listOf(offer)).access(ref))
    }

    @Test
    fun 权益过期后重新锁定() {
        val entitlement = Entitlement(
            id = "en-2",
            scope = "course",
            refIds = listOf("hsk5"),
            source = "redeem_code",
            startMs = now - 10_000,
            endMs = now - 1,
        )
        assertEquals(Access.Locked(emptyList()), checker(listOf(entitlement)).access(ref))
    }

    @Test
    fun `refIds 为空表示覆盖整个 scope`() {
        val entitlement = Entitlement(
            id = "en-3",
            scope = "paper_pack",
            source = "org",
        )
        assertEquals(
            Access.Granted,
            checker(listOf(entitlement)).access(ContentRef("paper_pack", "pp-hsk4-m2")),
        )
    }

    @Test
    fun `scope 不匹配时锁定`() {
        val entitlement = Entitlement(
            id = "en-4",
            scope = "course",
            refIds = listOf("hsk6"),
            source = "redeem_code",
        )
        assertEquals(Access.Locked(emptyList()), checker(listOf(entitlement)).access(ref))
    }
}

private class FakeEntitlementRepository(initial: List<Entitlement>) : EntitlementRepository {
    override val entitlements = MutableStateFlow(initial)
    override suspend fun offers(ids: List<String>): List<Offer> = emptyList()
    override suspend fun redeem(code: String): RedeemResult = RedeemResult.Failed("commerce.redeem_invalid")
}
