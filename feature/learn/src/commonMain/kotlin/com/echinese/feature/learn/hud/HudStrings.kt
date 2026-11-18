package com.echinese.feature.learn.hud

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 学习 Tab 顶部 HUD 的界面文案（前缀 learn.hud.）。
 * 数值和课程名来自数据，这里只放图标与目标环的无障碍描述。
 */
object HudStrings : StringTable {
    override val prefix = "learn.hud."
    override val id = mapOf(
        "learn.hud.course" to "Pilih kursus",
        "learn.hud.streak" to "Hari beruntun",
        "learn.hud.xp" to "XP hari ini",
        "learn.hud.goal" to "Target harian {0} menit, {1} menit hari ini",
    )
    override val en = mapOf(
        "learn.hud.course" to "Choose course",
        "learn.hud.streak" to "Day streak",
        "learn.hud.xp" to "XP today",
        "learn.hud.goal" to "Daily goal {0} min, {1} min today",
    )
    override val zh = mapOf(
        "learn.hud.course" to "切换课程",
        "learn.hud.streak" to "连续天数",
        "learn.hud.xp" to "今日 XP",
        "learn.hud.goal" to "今日目标 {0} 分钟，已完成 {1} 分钟",
    )
}
