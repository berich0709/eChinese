package com.echinese.app.push

import androidx.activity.ComponentActivity
import com.echinese.core.platform.api.PushService

/**
 * 推送变体入口（jpush，国内测试）：壳只认 [PushService]，换通道只换本变体的实现。
 *
 * 与 fcm 变体的同名函数由产品变体二选一编译（构建脚本只启用 PUSH_PROVIDER 选中的变体，sop/23）。
 */
fun createPushService(activity: ComponentActivity): PushService = JPushService(activity)
