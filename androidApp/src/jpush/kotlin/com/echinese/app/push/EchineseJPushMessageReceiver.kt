package com.echinese.app.push

import android.content.Context
import android.content.Intent
import cn.jpush.android.api.CustomMessage
import cn.jpush.android.api.NotificationMessage
import cn.jpush.android.service.JPushMessageReceiver
import com.echinese.app.MainActivity

/**
 * 极光消息接收器（sop/23，国内测试通道）。
 *
 * JPush 以「以极光官方 Android 集成文档为准」：v5.4.0 及以上用继承 [JPushMessageReceiver] 的
 * BroadcastReceiver（v5.2.0–v5.3.1 才是 JPushMessageService），清单里注册在 jpush 变体，
 * action 为 `cn.jpush.android.intent.RECEIVER_MESSAGE`、category 为包名。
 *
 * 只负责把极光回调转给进程级事件总线（[JPushEvents]）与 MainActivity；不做判分 / 计时 / 上报。
 *
 * PU-2：极光 SDK 只有把通知成功构建出来之后才派发 `onNotifyMessageArrived`；小图标缺失时
 * `build small icon failed` 会在派发前 return，前台提示也跟着一起丢。图标资源见
 * `src/jpush/res/drawable/jpush_notification_icon.xml`；这里的日志（仅 debug）用来在真机上确认回调确实被调用。
 */
class EchineseJPushMessageReceiver : JPushMessageReceiver() {

    /** 自定义消息：extras → 统一消息 Map，前台由壳转成 Toast。 */
    override fun onMessage(context: Context, message: CustomMessage) {
        super.onMessage(context, message)
        logPush("jpush onMessage id=${message.messageId}")
        JPushEvents.publishMessage(message.toPushData())
    }

    /** 通知到达：extras 同样转成 Map（前台显示应用内提示；后台没人订阅时丢弃，通知栏由极光展示）。 */
    override fun onNotifyMessageArrived(context: Context, message: NotificationMessage) {
        super.onNotifyMessageArrived(context, message)
        logPush("jpush onNotifyMessageArrived id=${message.notificationId}")
        JPushEvents.publishMessage(message.toPushData())
    }

    /** 注册成功 / registrationId 变化：token() 与 tokenChanges 都从这里拿。 */
    override fun onRegister(context: Context, registrationId: String) {
        super.onRegister(context, registrationId)
        // PU-2 ③：调试包打印设备 ID，便于在极光后台定向推送；release 不打印（见 [logPush]）。
        if (registrationId.isNotBlank()) logPush("jpush registrationId=$registrationId")
        JPushEvents.publishToken(registrationId)
    }

    /**
     * 用户点通知：用 extras 里的 route 打开 MainActivity（onNewIntent 拿得到），
     * 再由 MainActivity 交给 shell 的 LinkRouter 解析导航（与前台 Toast 点击同一个深链入口）。
     * 没带 route 的通知保持极光默认行为（点开 App 首页）。
     */
    override fun onNotifyMessageOpened(context: Context, message: NotificationMessage) {
        super.onNotifyMessageOpened(context, message)
        val route = pushExtrasToMap(message.notificationExtras)["route"]?.trim().orEmpty()
        logPush("jpush onNotifyMessageOpened id=${message.notificationId} route=$route")
        if (route.isEmpty()) return
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
            putExtra(EXTRA_PUSH_ROUTE, route)
        }
        // 后台启动 Activity 在 Android 10+ 可能被系统拦截：通知点击通常已把 App 拉到前台，
        // 正常路径能启动；被拦截时只丢这一次跳转，不能崩溃。
        runCatching { context.startActivity(intent) }
    }
}
