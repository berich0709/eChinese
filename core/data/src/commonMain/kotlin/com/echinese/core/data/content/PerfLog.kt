package com.echinese.core.data.content

/*
 * 学习页性能日志出口（PF-1 ⑤）。
 *
 * 数据层只负责把「命中内存 / 命中本地缓存 / 走网络 + 毫秒数」交给这里；日志格式、Log 标签
 * （EchinesePerf）和「release 不打」都由壳决定：Android 调试包传 AndroidPerfLog，正式包传 [NoopPerfLog]。
 * 这样 commonMain 不需要依赖 android.util.Log，单测和桌面预览也不会打日志。
 */
fun interface PerfLog {
    fun log(message: String)
}

/** 默认实现：什么都不做（单测、预览、release）。 */
object NoopPerfLog : PerfLog {
    override fun log(message: String) = Unit
}
