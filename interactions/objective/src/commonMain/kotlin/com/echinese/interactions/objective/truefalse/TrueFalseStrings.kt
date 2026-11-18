package com.echinese.interactions.objective.truefalse

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 判断题的两个大按钮文案。题目内容（音频、题干）来自数据，不在这里。
 * 三种语言的键必须一致，单测用 problems() 校验。
 */
object TrueFalseStrings : StringTable {
    override val prefix = "objective.tf."
    override val id = mapOf(
        "objective.tf.true" to "Benar",
        "objective.tf.false" to "Salah",
    )
    override val en = mapOf(
        "objective.tf.true" to "True",
        "objective.tf.false" to "False",
    )
    override val zh = mapOf(
        "objective.tf.true" to "对",
        "objective.tf.false" to "错",
    )
}
