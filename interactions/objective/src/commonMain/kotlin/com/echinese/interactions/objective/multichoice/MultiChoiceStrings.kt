package com.echinese.interactions.objective.multichoice

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 选择题（单选 / 多选）的界面文案。选项内容（汉字、拼音）来自题目数据；
 * 这里放字母徽章的无障碍状态说明与提交后的答案标签（「你的答案 / 正确答案」）。
 * 单选与多选共用这一张表（同级插件包不互相引用，只按 key 取文案）。三种语言的键必须一致，单测用 problems() 校验。
 */
object MultiChoiceStrings : StringTable {
    override val prefix = "multichoice."
    override val id = mapOf(
        "multichoice.checked" to "Dipilih",
        "multichoice.unchecked" to "Belum dipilih",
        "multichoice.your_answer" to "Jawabanmu",
        "multichoice.correct_answer" to "Jawaban benar",
    )
    override val en = mapOf(
        "multichoice.checked" to "Selected",
        "multichoice.unchecked" to "Not selected",
        "multichoice.your_answer" to "Your answer",
        "multichoice.correct_answer" to "Correct answer",
    )
    override val zh = mapOf(
        "multichoice.checked" to "已选择",
        "multichoice.unchecked" to "未选择",
        "multichoice.your_answer" to "你的答案",
        "multichoice.correct_answer" to "正确答案",
    )
}
