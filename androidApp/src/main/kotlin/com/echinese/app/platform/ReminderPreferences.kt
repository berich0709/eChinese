package com.echinese.app.platform

import android.content.Context

/**
 * 每日提醒的本地持久化（SharedPreferences）。
 *
 * 闹钟触发时 App 进程可能没在运行，Receiver 读不到 core:data 的设置流，所以调度所需的
 * 「提醒时间」和「界面语言」在 App 运行时镜像到这里：
 * - [saveMinuteOfDay]：`-1` 表示关闭；没有这个键表示从未设置过（开机不排）；
 * - [saveUiLang]：通知文案按这里记录的语言取 resources。
 *
 * 用 SharedPreferences 而不是数据库：Receiver 里要同步读，SQLDelight 是异步驱动。
 */
internal object ReminderPreferences {
    private const val FILE = "study_reminder"
    private const val KEY_MINUTE_OF_DAY = "minute_of_day"
    private const val KEY_UI_LANG = "ui_lang"

    /** 没有记录时按产品默认界面语言（印尼语）处理。 */
    private const val DEFAULT_UI_LANG = "id"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** 已设置的提醒时间；关闭或从未设置时返回 null。 */
    fun minuteOfDay(context: Context): Int? {
        val value = prefs(context).getInt(KEY_MINUTE_OF_DAY, CLOSED)
        return if (value in 0 until MINUTES_PER_DAY) value else null
    }

    /** null 写入 [CLOSED] 而不是删键：区分「用户关掉了」和「从未设置」对调度结果一样，但语义清楚。 */
    fun saveMinuteOfDay(context: Context, minuteOfDay: Int?) {
        val value = minuteOfDay?.let(::normalizeMinuteOfDay) ?: CLOSED
        prefs(context).edit().putInt(KEY_MINUTE_OF_DAY, value).apply()
    }

    fun uiLang(context: Context): String =
        prefs(context).getString(KEY_UI_LANG, DEFAULT_UI_LANG).orEmpty().ifEmpty { DEFAULT_UI_LANG }

    fun saveUiLang(context: Context, uiLang: String) {
        prefs(context).edit().putString(KEY_UI_LANG, uiLang).apply()
    }

    private const val CLOSED = -1
}
