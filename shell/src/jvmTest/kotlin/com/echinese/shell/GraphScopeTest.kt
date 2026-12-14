package com.echinese.shell

import com.echinese.core.platform.fake.fakePlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** FX-3：GraphScope 统一关闭登记的 AppGraph。 */
class GraphScopeTest {

    @Test
    fun `FX-3 GraphScope 统一关闭登记的 AppGraph`() {
        val firstScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val secondScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val graphs = GraphScope()
        graphs.track(AppGraph(fakePlatform(), scope = firstScope))
        graphs.track(AppGraph(fakePlatform(), scope = secondScope))
        assertTrue(firstScope.isActive)
        assertTrue(secondScope.isActive)
        graphs.closeAll()
        assertFalse(firstScope.isActive, "closeAll 关闭所有登记的 AppGraph")
        assertFalse(secondScope.isActive, "closeAll 关闭所有登记的 AppGraph")
    }
}
