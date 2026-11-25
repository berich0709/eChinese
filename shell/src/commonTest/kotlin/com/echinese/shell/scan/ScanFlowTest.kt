package com.echinese.shell.scan

import com.echinese.core.data.api.EntitlementRepository
import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.FakeClock
import com.echinese.shell.links.LinkRouter
import com.echinese.shell.links.builtInLinkHandlers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScanFlowTest {
    private fun setup(joinedClass: Boolean = false): Pair<EntitlementRepository, ScanFlow> {
        val entitlements = mockRepositories(FakeClock(), joinedClass = joinedClass).entitlements
        return entitlements to ScanFlow(entitlements, LinkRouter(builtInLinkHandlers()))
    }

    @Test
    fun `redeem link activates the entitlement`() = runTest {
        val (entitlements, flow) = setup()
        assertEquals(ScanAction.Redeemed, flow.handle("echinese://redeem/HSK4-MOCK-2026"))
        assertTrue(entitlements.entitlements.value.any { it.id == "en-hsk4-mock" })
    }

    @Test
    fun `raw redeem code activates the entitlement`() = runTest {
        val (entitlements, flow) = setup()
        assertEquals(ScanAction.Redeemed, flow.handle("HSK-ADV-2026"))
        assertTrue(entitlements.entitlements.value.any { it.id == "en-hsk-adv" })
    }

    @Test
    fun `unknown raw code is invalid`() = runTest {
        val (_, flow) = setup()
        assertEquals(ScanAction.Invalid, flow.handle("TIDAK-ADA"))
    }

    @Test
    fun `blank input is invalid`() = runTest {
        val (_, flow) = setup()
        assertEquals(ScanAction.Invalid, flow.handle("   "))
    }

    @Test
    fun `invalid join and redeem links are invalid`() = runTest {
        val (_, flow) = setup()
        assertEquals(ScanAction.Invalid, flow.handle("echinese://join/NOPE"))
        assertEquals(ScanAction.Invalid, flow.handle("https://echinese.app/redeem/NOPE"))
    }

    @Test
    fun `other routes are passed to navigation`() = runTest {
        val (_, flow) = setup()
        val cases = listOf(
            "https://echinese.app/course/hsk2" to Route.CourseRoute("hsk2"),
            "echinese://lesson/hsk2/u1/ls1" to Route.LessonRoute("hsk2", "u1", "ls1"),
            "https://echinese.app/paper/pp-hsk4-m1?mode=practice" to Route.PaperRoute("pp-hsk4-m1", "practice"),
        )
        for ((uri, route) in cases) {
            assertEquals(ScanAction.Go(route), flow.handle(uri), "链接 $uri 应解析为 $route")
        }
    }
}
