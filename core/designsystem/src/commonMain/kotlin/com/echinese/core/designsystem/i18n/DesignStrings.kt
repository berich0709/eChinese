package com.echinese.core.designsystem.i18n

/** 设计系统自带组件用到的通用文案（按钮、面板等）。 */
object DesignStrings : StringTable {
    override val prefix = "ds."
    override val id = mapOf(
        "ds.check" to "Periksa", "ds.continue" to "Lanjut", "ds.got_it" to "Mengerti", "ds.cancel" to "Batal",
        "ds.close" to "Tutup", "ds.or" to "atau",
    )
    override val en = mapOf(
        "ds.check" to "Check", "ds.continue" to "Continue", "ds.got_it" to "Got it", "ds.cancel" to "Cancel",
        "ds.close" to "Close", "ds.or" to "or",
    )
    override val zh = mapOf(
        "ds.check" to "检查", "ds.continue" to "继续", "ds.got_it" to "知道了", "ds.cancel" to "取消",
        "ds.close" to "关闭", "ds.or" to "或",
    )
}
