package com.echinese.shell

import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking

/**
 * FX-3：一个测试类里共用构造函数（如 demoGraph() / signedInGraph()）的 AppGraph 登记簿：
 * 构造处调用 [track] 登记，测试类在 @AfterTest 里调用 [closeAll] 统一关闭。
 *
 * 关闭前先取消并等待 appScope 的子协程结束。AppGraph.close() 会取消 appScope 后立即关闭
 * SqlDriver；若后台会话收集器还在读库，会抛「database connection closed」，被
 * kotlinx-coroutines-test 记为后续 runTest 的 UncaughtExceptionsBeforeTest。
 *
 * 只适用于用普通 CoroutineScope（非 TestScope.backgroundScope）构造的 AppGraph。
 */
class GraphScope {
    private val graphs = mutableListOf<AppGraph>()

    /** 登记 [graph] 并原样返回，方便在构造处直接 `return graphs.track(AppGraph(...))`。 */
    fun <T : AppGraph> track(graph: T): T {
        graphs += graph
        return graph
    }

    /** 按登记顺序的逆序关闭全部已登记的 AppGraph，并清空登记表。 */
    fun closeAll() {
        val pending = graphs.toList()
        graphs.clear()
        pending.asReversed().forEach { graph -> graph.closeAfterScopeCancelled() }
    }
}

private fun AppGraph.closeAfterScopeCancelled() {
    val job = appScope.coroutineContext[Job]
    job?.cancel()
    runBlocking { job?.join() }
    close()
}
