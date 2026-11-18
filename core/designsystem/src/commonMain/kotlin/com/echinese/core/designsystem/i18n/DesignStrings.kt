package com.echinese.core.designsystem.i18n

/** 设计系统自带组件用到的通用文案（按钮、面板等）。 */
object DesignStrings : StringTable {
    override val prefix = "ds."
    override val id = mapOf(
        "ds.check" to "Periksa", "ds.continue" to "Lanjut", "ds.got_it" to "Mengerti", "ds.cancel" to "Batal",
        "ds.close" to "Tutup", "ds.or" to "atau",
        "ds.date" to "{0} {1} {2}", "ds.today" to "Hari ini", "ds.days_left" to "{0} hari lagi", "ds.days_ago" to "{0} hari lalu",
        "ds.month.1" to "Jan", "ds.month.2" to "Feb", "ds.month.3" to "Mar", "ds.month.4" to "Apr", "ds.month.5" to "Mei", "ds.month.6" to "Jun", "ds.month.7" to "Jul", "ds.month.8" to "Agu", "ds.month.9" to "Sep", "ds.month.10" to "Okt", "ds.month.11" to "Nov", "ds.month.12" to "Des",
    )
    override val en = mapOf(
        "ds.check" to "Check", "ds.continue" to "Continue", "ds.got_it" to "Got it", "ds.cancel" to "Cancel",
        "ds.close" to "Close", "ds.or" to "or",
        "ds.date" to "{1} {0}, {2}", "ds.today" to "Today", "ds.days_left" to "{0} days left", "ds.days_ago" to "{0} days ago",
        "ds.month.1" to "Jan", "ds.month.2" to "Feb", "ds.month.3" to "Mar", "ds.month.4" to "Apr", "ds.month.5" to "May", "ds.month.6" to "Jun", "ds.month.7" to "Jul", "ds.month.8" to "Aug", "ds.month.9" to "Sep", "ds.month.10" to "Oct", "ds.month.11" to "Nov", "ds.month.12" to "Dec",
    )
    override val zh = mapOf(
        "ds.check" to "检查", "ds.continue" to "继续", "ds.got_it" to "知道了", "ds.cancel" to "取消",
        "ds.close" to "关闭", "ds.or" to "或",
        "ds.date" to "{2}年{1}月{0}日", "ds.today" to "今天", "ds.days_left" to "还有 {0} 天", "ds.days_ago" to "{0} 天前",
        "ds.month.1" to "1", "ds.month.2" to "2", "ds.month.3" to "3", "ds.month.4" to "4", "ds.month.5" to "5", "ds.month.6" to "6", "ds.month.7" to "7", "ds.month.8" to "8", "ds.month.9" to "9", "ds.month.10" to "10", "ds.month.11" to "11", "ds.month.12" to "12",
    )
}
