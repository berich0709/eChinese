package com.echinese.shell.nav

import com.echinese.core.designsystem.i18n.StringTable

/** 导航宿主的界面文案。 */
object NavStrings : StringTable {
    override val prefix = "nav."
    override val id = mapOf(
        "nav.unsupported.title" to "Belum didukung",
        "nav.unsupported.body" to "Halaman ini butuh versi aplikasi yang lebih baru.",
        "nav.back" to "Kembali",
    )
    override val en = mapOf(
        "nav.unsupported.title" to "Not supported yet",
        "nav.unsupported.body" to "This page needs a newer app version.",
        "nav.back" to "Back",
    )
    override val zh = mapOf(
        "nav.unsupported.title" to "暂不支持",
        "nav.unsupported.body" to "这个页面需要更新版本的 App。",
        "nav.back" to "返回",
    )
}
