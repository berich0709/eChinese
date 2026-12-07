package com.echinese.app.push

/**
 * 推送通知点开时，极光接收器放进 MainActivity 启动 Intent 的深链（值就是消息里的 route）。
 *
 * MainActivity 只认这个 extra，交给 shell 的 LinkRouter 解析（与前台推送 Toast 的点击同一个入口）；
 * 解析不了就忽略，不崩溃。
 */
internal const val EXTRA_PUSH_ROUTE: String = "com.echinese.app.push.EXTRA_ROUTE"
