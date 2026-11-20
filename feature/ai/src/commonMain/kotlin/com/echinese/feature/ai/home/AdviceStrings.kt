package com.echinese.feature.ai.home

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 学习页「AI 今日建议」卡片的界面文案（前缀 ai.home.）。
 * 建议正文和动作按钮的文字来自 AiService（内容），老师名字复用 [com.echinese.feature.ai.AiStrings] 的 ai.teacher.name。
 */
object AdviceStrings : StringTable {
    override val prefix = "ai.home."
    override val id = mapOf(
        "ai.home.avatar" to "林",
        "ai.home.badge" to "AI",
    )
    override val en = mapOf(
        "ai.home.avatar" to "林",
        "ai.home.badge" to "AI",
    )
    override val zh = mapOf(
        "ai.home.avatar" to "林",
        "ai.home.badge" to "AI",
    )
}
