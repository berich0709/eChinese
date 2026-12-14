package com.echinese.app.platform

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import com.echinese.core.platform.api.ReminderScheduler

/**
 * 每日学习提醒的 Android 实现（契约：core:platform 的 [ReminderScheduler]）。
 *
 * - [schedule] 每次调用都把设置镜像到 SharedPreferences，并排下一次闹钟；null 取消闹钟并收掉通知。
 *   采用「每次触发后在 Receiver 里排下一次」而不是 setInexactRepeating：跨 DST / 改时区后
 *   仍然按本地日历日的同一时刻触发；
 * - 闹钟用 `setAndAllowWhileIdle`（非精确），不申请 SCHEDULE_EXACT_ALARM；提醒晚几分钟可以接受，
 *   但不能因为 Doze 整天不响；
 * - Android 13+ 在用户改动提醒设置（首次启动的同步除外）时请求 POST_NOTIFICATIONS 运行时权限；
 * - 开机后由 [ReminderReceiver] 读 SharedPreferences 重排；
 * - [updateUiLang] 把当前界面语言镜像下来，通知文案按它取 strings（Receiver 里读得到）。
 *
 * 进程内只有一个实例（P0-1）；请求运行时权限时从 [ActivityBinding] 取当前 Activity。
 */
class AndroidReminders(
    context: Context,
    private val activityBinding: ActivityBinding<ComponentActivity>? = null,
) : ReminderScheduler {
    private val appContext = context.applicationContext

    /** 首次启动时 App 会把当前设置同步进来；那次不弹权限框。 */
    private var hasScheduled = false

    init {
        ReminderNotification.ensureChannel(appContext)
    }

    override fun schedule(minuteOfDay: Int?) {
        val firstSync = !hasScheduled
        hasScheduled = true
        ReminderPreferences.saveMinuteOfDay(appContext, minuteOfDay)
        if (minuteOfDay == null) {
            cancelDailyAlarm(appContext)
            ReminderNotification.cancel(appContext)
            return
        }
        scheduleDailyAlarm(appContext, minuteOfDay)
        // 用户开启提醒或改时间（启动同步除外）时申请通知权限；已授权时直接返回。
        if (!firstSync) requestNotificationPermission()
    }

    /** 界面语言变化时由 MainActivity 调用；通知在 App 不运行时也要能按当前语言显示。 */
    fun updateUiLang(uiLang: String) {
        ReminderPreferences.saveUiLang(appContext, uiLang)
    }

    /**
     * 调试入口：N 分钟后发一条测试提醒，不改每日提醒设置，也不影响已经排好的每日闹钟。
     * 调试面板（连按版本号 5 次）里的按钮调用它，方便真机验收「2 分钟后收到通知」。
     */
    fun scheduleTestIn(minutes: Int = TEST_REMINDER_MINUTES) {
        requestNotificationPermission()
        val delayMs = minutes.coerceAtLeast(0) * 60_000L
        val triggerAt = System.currentTimeMillis() + delayMs
        scheduleOneShot(appContext, ACTION_DEBUG_FIRE, REQUEST_DEBUG, triggerAt)
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val current = activityBinding?.current ?: return
        val granted = appContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) return
        runCatching {
            current.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_PERMISSION)
        }
    }

    companion object {
        /** 每日闹钟的广播 action（显式 PendingIntent，Receiver 不对外导出）。 */
        internal const val ACTION_REMINDER = "com.echinese.app.action.REMINDER"

        /** 调试测试提醒的广播 action：只发通知，不重排每日闹钟。 */
        internal const val ACTION_DEBUG_FIRE = "com.echinese.app.action.REMINDER_DEBUG_FIRE"

        internal const val TEST_REMINDER_MINUTES = 2

        private const val REQUEST_DAILY = 8_101
        private const val REQUEST_DEBUG = 8_102
        private const val REQUEST_PERMISSION = 8_103

        /** 排下一次每日提醒；Receiver 触发后也调用它实现「每次触发后排下一次」。 */
        internal fun scheduleDailyAlarm(context: Context, minuteOfDay: Int) {
            val triggerAt = nextTriggerAt(System.currentTimeMillis(), minuteOfDay)
            scheduleOneShot(context, ACTION_REMINDER, REQUEST_DAILY, triggerAt)
        }

        internal fun cancelDailyAlarm(context: Context) {
            val manager = alarmManager(context) ?: return
            val pending = pendingIntent(context, ACTION_REMINDER, REQUEST_DAILY, PendingIntent.FLAG_NO_CREATE) ?: return
            runCatching { manager.cancel(pending) }
        }

        private fun scheduleOneShot(context: Context, action: String, requestCode: Int, triggerAt: Long) {
            val manager = alarmManager(context) ?: return
            val pending = pendingIntent(
                context,
                action,
                requestCode,
                PendingIntent.FLAG_UPDATE_CURRENT,
            ) ?: return
            runCatching {
                // 非精确闹钟：不需要 SCHEDULE_EXACT_ALARM，Doze 下也能在几分钟内送达。
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            }
        }

        private fun alarmManager(context: Context): AlarmManager? =
            context.applicationContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

        private fun pendingIntent(
            context: Context,
            action: String,
            requestCode: Int,
            flags: Int,
        ): PendingIntent? {
            val appContext = context.applicationContext
            val intent = Intent(appContext, ReminderReceiver::class.java).setAction(action)
            return PendingIntent.getBroadcast(
                appContext,
                requestCode,
                intent,
                flags or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
