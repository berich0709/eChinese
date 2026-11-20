package com.echinese.app.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 每日提醒的闹钟接收器，同时负责开机重排：
 * - [AndroidReminders.ACTION_REMINDER]：弹通知，并按本地时间排下一次（每次触发后排下一次）；
 * - [AndroidReminders.ACTION_DEBUG_FIRE]：调试面板的「2 分钟后测试提醒」，只弹通知；
 * - `BOOT_COMPLETED`：系统重启后 AlarmManager 的闹钟会丢，读 SharedPreferences 重排。
 *
 * Manifest 里 `exported=false`：系统广播（BOOT_COMPLETED）仍可送达，App 自己的显式
 * PendingIntent 也能送达；其他应用无法伪造广播来弹我们的通知。
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED -> rescheduleDaily(context)
            AndroidReminders.ACTION_REMINDER -> {
                ReminderNotification.show(context)
                rescheduleDaily(context)
            }

            AndroidReminders.ACTION_DEBUG_FIRE -> ReminderNotification.show(context)
        }
    }

    /** 用户关闭提醒后 [ReminderPreferences.minuteOfDay] 为 null，开机不再排。 */
    private fun rescheduleDaily(context: Context) {
        val minuteOfDay = ReminderPreferences.minuteOfDay(context) ?: return
        AndroidReminders.scheduleDailyAlarm(context, minuteOfDay)
    }
}
