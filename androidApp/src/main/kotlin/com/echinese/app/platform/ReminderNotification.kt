package com.echinese.app.platform

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import com.echinese.app.MainActivity
import com.echinese.app.R
import java.util.Locale

/**
 * 每日提醒的系统通知：
 * - 通知渠道只在 Android 8+ 创建，名称 / 说明也走 strings.xml；
 * - 文案按 App 的界面语言取（[ReminderPreferences.uiLang]，由 MainActivity 从 settings 镜像过来），
 *   而不是系统语言：App 界面语言和系统语言可以不同；
 * - 点通知打开 [MainActivity] 并带 [EXTRA_OPEN_LEARN]，由壳切到学习 Tab；
 * - 没有通知权限（Android 13+ 用户拒绝）时 [show] 静默返回，不崩溃。
 *
 * 小图标用系统自带的 `android.R.drawable.ic_popup_reminder`：任务卡不允许新增 res/drawable 文件，
 * 也避免为了一个通知图标扩大包体。
 */
internal object ReminderNotification {
    const val CHANNEL_ID = "study_reminder"
    const val NOTIFICATION_ID = 8101

    /** 通知点击：切到学习 Tab。 */
    const val ACTION_OPEN_LEARN = "com.echinese.app.action.OPEN_LEARN"
    const val EXTRA_OPEN_LEARN = "com.echinese.app.extra.OPEN_LEARN"

    private const val REQUEST_OPEN_LEARN = 8102

    /** 创建（或更新）通知渠道；重复调用无副作用。 */
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = notificationManager(context) ?: return
        val resources = localizedResources(context)
        val channel = NotificationChannel(
            CHANNEL_ID,
            resources.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = resources.getString(R.string.reminder_channel_description)
        }
        runCatching { manager.createNotificationChannel(channel) }
    }

    /** 发一条提醒；没有通知权限或系统服务不可用时不抛异常。 */
    fun show(context: Context) {
        val manager = notificationManager(context) ?: return
        ensureChannel(context)
        // areNotificationsEnabled 在 API 24+ 可用（minSdk 24）；用户关掉通知时直接返回。
        if (!manager.areNotificationsEnabled()) return
        val resources = localizedResources(context)
        val builder = notificationBuilder(context, resources)
        runCatching { manager.notify(NOTIFICATION_ID, builder) }
    }

    /** 用户关闭提醒时把已经展示的通知也收掉。 */
    fun cancel(context: Context) {
        runCatching { notificationManager(context)?.cancel(NOTIFICATION_ID) }
    }

    private fun notificationManager(context: Context): NotificationManager? =
        context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    private fun notificationBuilder(context: Context, resources: Resources): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
        }
        return builder
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(resources.getString(R.string.reminder_title))
            .setContentText(resources.getString(R.string.reminder_text))
            .setContentIntent(openLearnIntent(context))
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setShowWhen(true)
            .build()
    }

    private fun openLearnIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_LEARN
            putExtra(EXTRA_OPEN_LEARN, true)
            // 已有任务时复用 MainActivity 并走 onNewIntent；没有任务时新建。
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_OPEN_LEARN,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * 按 App 界面语言取 strings：values / values-in / values-zh。
     * 印尼语的资源限定符是 `in`（Android 的历史写法），不是 ISO 639-1 现在的 `id`。
     */
    private fun localizedResources(context: Context): Resources {
        val locale = when (ReminderPreferences.uiLang(context)) {
            "zh" -> Locale.SIMPLIFIED_CHINESE
            "en" -> Locale.ENGLISH
            else -> Locale("in", "ID")
        }
        val configuration = Configuration(context.resources.configuration).apply {
            setLocale(locale)
        }
        return context.createConfigurationContext(configuration).resources
    }
}
