package com.echinese.shell

/**
 * 截图测试等待界面出现的统一超时（毫秒）。
 *
 * 并行构建、CI 预检同时跑时 CPU 繁忙，Compose 首帧与异步数据加载明显变慢，
 * 5 秒在高负载下偶发 ComposeTimeoutException（单独重跑都能通过）；统一放宽到 10 秒。
 * 仍是有限等待：真出现文案 / 路由回归时会失败，不会永久挂起。
 */
internal const val SHOT_WAIT_TIMEOUT_MILLIS = 10_000L
