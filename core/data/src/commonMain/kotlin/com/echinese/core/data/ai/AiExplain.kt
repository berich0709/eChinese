package com.echinese.core.data.ai

import com.echinese.core.model.LangCode
import com.echinese.core.model.content.Step

/**
 * 讲解一道题：为什么对 / 错（step.explanation）+ 一个类似例句。
 * 没有 explanation 时用通用模板；答案文字为空时用「这个答案」兜底。
 */
internal fun explainText(step: Step, answerText: String?, lang: LangCode): String {
    val l = lang.asAiLang()
    val explanation = step.explanation?.get(lang)?.trim()?.trimExplanation().orEmpty()
    val answer = answerText?.trim()?.takeIf { it.isNotEmpty() } ?: defaultAnswer(l)
    val example = exampleFor(step, answerText)
    val text = if (explanation.isEmpty()) {
        when (l) {
            AiLang.Id -> "Soal ini menguji «$answer». Perhatikan kata kunci dan posisinya. Contoh: $example"
            AiLang.En -> "This question tests “$answer”. Look at the key word and its position. Example: $example"
            AiLang.Zh -> "这道题考的是「$answer」的用法。先看关键词和它在句中的位置。例句：$example"
        }
    } else {
        when (l) {
            AiLang.Id -> "«$answer» benar karena $explanation. Contoh: $example"
            AiLang.En -> "“$answer” is correct because $explanation. Example: $example"
            AiLang.Zh -> "「$answer」是对的，因为$explanation。例句：$example"
        }
    }
    return fitReply(text)
}

private fun String.trimExplanation(): String = trimEnd('。', '.', '!', '！', '?', '？', ';', '；', ' ')

private fun defaultAnswer(l: AiLang): String = when (l) {
    AiLang.Id -> "jawaban itu"
    AiLang.En -> "that answer"
    AiLang.Zh -> "这个答案"
}

/** 优先用题目知识点 / 正确答案里认识的词，给一个同类短例句；否则给通用例句。 */
private fun exampleFor(step: Step, answerText: String?): String {
    val haystack = (step.knowledge + listOfNotNull(answerText)).joinToString(" ")
    val word = aiWords.firstOrNull { haystack.contains(it.word) }
    return word?.shortExample ?: "我学中文。Wǒ xué Zhōngwén."
}
