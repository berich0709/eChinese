package com.echinese.shell

/**
 * FX-3：测试里创建的 AppGraph 用完必须关闭。
 *
 * RB-1 的 [AppGraph.close] 会取消 appScope 并关闭 SqlDriver / HttpClient；不关闭时后台协程
 * （内容刷新、上报、会话续期）会在同一个 JVM 里跨测试累积，负载高时拖慢后面的测试。
 *
 * 测试期间持有 [graph]，块正常结束或抛异常都会关闭它。
 */
inline fun <T> withGraph(graph: AppGraph, block: (AppGraph) -> T): T =
    try {
        block(graph)
    } finally {
        graph.close()
    }
