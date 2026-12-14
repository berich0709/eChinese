package com.echinese.app.platform

import com.echinese.core.platform.api.Analytics

/**
 * P0-3：正式包不接第三方埋点：事件直接丢弃，不保留任何缓冲。
 *
 * 以前壳从测试替身起步，漏配的 analytics 会把事件存进内存 List 永不清理；
 * 生产壳必须显式用这个实现。
 */
internal object NoopAnalytics : Analytics {
    override fun track(event: String, params: Map<String, Any?>) = Unit
}
