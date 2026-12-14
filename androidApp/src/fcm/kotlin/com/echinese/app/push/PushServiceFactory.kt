package com.echinese.app.push

import android.content.Context
import androidx.activity.ComponentActivity
import com.echinese.app.platform.ActivityBinding
import com.echinese.core.platform.api.PushService

/**
 * 推送变体入口（fcm，印尼正式）：壳只认 [PushService]，换通道只换本变体的实现。
 *
 * P0-1：推送服务由 EchineseApp（Application）创建，只依赖 applicationContext；
 * 需要 Activity 的通知权限通过 [ActivityBinding] 取当前 Activity。
 *
 * 与 jpush 变体的同名函数由产品变体二选一编译（构建脚本只启用 PUSH_PROVIDER 选中的变体，sop/23）。
 */
fun createPushService(
    context: Context,
    activityBinding: ActivityBinding<ComponentActivity>,
): PushService = FcmPushService(context, activityBinding)
