package com.echinese.feature.profile.notifications

import com.echinese.core.designsystem.i18n.StringTable

/** Figma R-17 🔔 通知中心文案表（前缀 profile.notif.）。 */
object NotificationsStrings : StringTable {
    override val prefix = "profile.notif."
    override val id = mapOf(
        "profile.notif.title" to "Notifikasi",
        "profile.notif.back" to "Kembali",
        "profile.notif.read_all" to "Tandai semua dibaca",
        "profile.notif.item1.tag" to "Review",
        "profile.notif.item1.title" to "Waktunya review kilat 3 menit",
        "profile.notif.item1.body" to "Kosakata pelajaran terakhirmu siap diulang agar tidak cepat lupa.",
        "profile.notif.item1.cta" to "Mulai review →",
        "profile.notif.item2.tag" to "Simulasi",
        "profile.notif.item2.title" to "Simulasi HSK 3.0 sudah siap",
        "profile.notif.item2.body" to "Coba simulasi penuh dengan uji audio & laporan skor lengkap.",
        "profile.notif.item2.cta" to "Buka ujian →",
        "profile.notif.item3.tag" to "Kursus",
        "profile.notif.item3.title" to "Lanjutkan target harianmu",
        "profile.notif.item3.body" to "Hanya 5–10 menit sehari untuk menjaga ritme belajar Mandarin.",
        "profile.notif.item3.cta" to "Lihat kursus →",
    )
    override val en = mapOf(
        "profile.notif.title" to "Notifications",
        "profile.notif.back" to "Back",
        "profile.notif.read_all" to "Mark all read",
        "profile.notif.item1.tag" to "Review",
        "profile.notif.item1.title" to "3-minute quick review is ready",
        "profile.notif.item1.body" to "Reinforce key vocabulary from your recent lessons before it fades.",
        "profile.notif.item1.cta" to "Start review →",
        "profile.notif.item2.tag" to "Exams",
        "profile.notif.item2.title" to "HSK 3.0 mock exams are live",
        "profile.notif.item2.body" to "Take a timed simulation with device audio check and full score breakdown.",
        "profile.notif.item2.cta" to "Open exams →",
        "profile.notif.item3.tag" to "Courses",
        "profile.notif.item3.title" to "Keep your daily rhythm going",
        "profile.notif.item3.body" to "Just 5–10 minutes a day builds steady progress toward your goal.",
        "profile.notif.item3.cta" to "Browse courses →",
    )
    override val zh = mapOf(
        "profile.notif.title" to "通知中心",
        "profile.notif.back" to "返回",
        "profile.notif.read_all" to "全部已读",
        "profile.notif.item1.tag" to "微复习",
        "profile.notif.item1.title" to "今日 3 分钟微复习已就绪",
        "profile.notif.item1.body" to "趁遗忘曲线之前快速巩固近期高频生词，3 分钟即可完成。",
        "profile.notif.item1.cta" to "立即复习 →",
        "profile.notif.item2.tag" to "模考",
        "profile.notif.item2.title" to "HSK 3.0 全真模拟卷已开放",
        "profile.notif.item2.body" to "支持考前试音预检、限时作答与 200 分成绩报告复盘。",
        "profile.notif.item2.cta" to "去模考大厅 →",
        "profile.notif.item3.tag" to "学习提醒",
        "profile.notif.item3.title" to "保持每日 5–10 分钟学习节奏",
        "profile.notif.item3.body" to "回到课程继续推进下一节，稳步提升听说读写能力。",
        "profile.notif.item3.cta" to "查看课程 →",
    )
}
