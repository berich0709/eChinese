package com.echinese.core.data.ai

import com.echinese.core.model.ai.AiCapabilities
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.ai.AiSlots
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/*
 * 演示用的 AI 插槽回复（核心概念见 sop/19 第 08 节、sop/21 第 06 节）：
 * - explain / correct：固定三栏「对的地方 / 错的地方 / 例句」，讲解语言跟随 context.lang；
 * - summary：两三句小结（课 / 情景两种口吻）；
 * - similar / examples / reason：各一句到两句。
 * 文字是内容数据，不是界面文案；MockAiService 只负责按 quota / offline 决定是否发出。
 */

/** 一次插槽请求的预设回复。能力不认识时按 explain（三栏）处理。 */
internal fun slotReply(slot: String, capability: String, context: AiContext, payload: JsonObject): String {
    val lang = context.lang.asAiLang()
    val text = when (capability) {
        AiCapabilities.SUMMARY -> summaryReply(lang, payload)
        AiCapabilities.SIMILAR -> similarReply(lang, payload)
        AiCapabilities.EXAMPLES -> examplesReply(lang, payload)
        AiCapabilities.REASON -> reasonReply(lang, payload)
        else -> threeColumnReply(lang, payload, sentenceMode = slot == AiSlots.TEXT_SENTENCE)
    }
    return fitReply(text)
}

/** 三栏的标题；AI 生成的内容，跟随讲解语言。 */
private data class SlotLabels(val right: String, val wrong: String, val example: String)

private fun labels(lang: AiLang): SlotLabels = when (lang) {
    AiLang.Id -> SlotLabels("Yang benar", "Yang salah", "Contoh")
    AiLang.En -> SlotLabels("What's right", "What's wrong", "Example")
    AiLang.Zh -> SlotLabels("对的地方", "错的地方", "例句")
}

private fun line(lang: AiLang, label: String, body: String): String =
    if (lang == AiLang.Zh) "$label：$body" else "$label: $body"

/**
 * 三栏讲解：答错讲「对的地方 / 错的地方」并给例句；课文句子只讲语序和声调。
 * 用户答案与标准答案都来自 payload，过长时截断，保证整条不超过 120 字。
 */
private fun threeColumnReply(lang: AiLang, payload: JsonObject, sentenceMode: Boolean): String {
    val l = labels(lang)
    val sentence = payload.text("sentence")
    if (sentenceMode && sentence.isNotBlank()) {
        val right = when (lang) {
            AiLang.Id -> "Susunan kalimat «${clip(sentence, 14)}» sudah lengkap."
            AiLang.En -> "The sentence “${clip(sentence, 14)}” is complete."
            AiLang.Zh -> "这句「${clip(sentence, 14)}」语序完整。"
        }
        val wrong = when (lang) {
            AiLang.Id -> "Perhatikan nada setiap kata."
            AiLang.En -> "Watch the tone of each word."
            AiLang.Zh -> "注意每个字的声调。"
        }
        return listOf(line(lang, l.right, right), line(lang, l.wrong, wrong), line(lang, l.example, exampleFor(sentence)))
            .joinToString("\n")
    }
    val expected = payload.text("expected").ifBlank { payload.text("hanzi") }
    val answer = payload.text("answer")
    val word = clip(expected.ifBlank { answer }.ifBlank { "这句话" }, 16)
    val correct = payload.bool("correct") == true
    val right = when {
        correct -> when (lang) {
            AiLang.Id -> "Jawaban «$word» tepat."
            AiLang.En -> "“$word” is correct."
            AiLang.Zh -> "答案「$word」是对的。"
        }
        payload.text("hanzi").isNotBlank() -> when (lang) {
            AiLang.Id -> "Kata «$word» adalah inti soal ini."
            AiLang.En -> "“$word” is the key idea here."
            AiLang.Zh -> "这道题考的是「$word」。"
        }
        else -> when (lang) {
            AiLang.Id -> "Kata kunci «$word»."
            AiLang.En -> "Key word “$word”."
            AiLang.Zh -> "你抓住了关键词「$word」。"
        }
    }
    val wrong = when {
        correct -> when (lang) {
            AiLang.Id -> "Tidak ada kesalahan."
            AiLang.En -> "No mistakes."
            AiLang.Zh -> "没有错，继续保持。"
        }
        answer.isBlank() -> when (lang) {
            AiLang.Id -> "Jawaban yang benar adalah «$word»."
            AiLang.En -> "The correct answer is “$word”."
            AiLang.Zh -> "正确答案是「$word」。"
        }
        else -> when (lang) {
            AiLang.Id -> "Seharusnya «$word», bukan «${clip(answer, 14)}»."
            AiLang.En -> "It's “$word”, not “${clip(answer, 14)}”."
            AiLang.Zh -> "正确答案是「$word」，不是「${clip(answer, 14)}」。"
        }
    }
    return listOf(line(lang, l.right, right), line(lang, l.wrong, wrong), line(lang, l.example, exampleFor(expected)))
        .joinToString("\n")
}

/** 小结：情景对话说目标与轮次，课 / 练习说答题数与下一步；都是两三句。 */
private fun summaryReply(lang: AiLang, payload: JsonObject): String {
    val goals = payload.int("goals")
    val done = payload.int("done") ?: 0
    if (goals != null && goals > 0) {
        val turns = payload.int("turns") ?: 0
        return when (lang) {
            AiLang.Id -> "Dialog selesai: $done/$goals tujuan dalam $turns giliran. Nada bahasamu sudah wajar. Lain kali coba jawab lebih panjang."
            AiLang.En -> "Done: $done/$goals goals in $turns turns. Your tone sounds natural. Next time try longer answers."
            AiLang.Zh -> "这次对话完成了 $done/$goals 个目标，聊了 $turns 轮。语气很自然，继续保持。下次试着答得更长。"
        }
    }
    val answered = payload.int("answered") ?: 0
    val correct = payload.int("correct") ?: 0
    return when (lang) {
        AiLang.Id -> "Kamu menjawab $answered soal, benar $correct. Ulangi soal yang salah. Besok latihan 10 menit lagi."
        AiLang.En -> "You answered $answered questions, $correct correct. Redo the wrong ones. Practise 10 minutes tomorrow."
        AiLang.Zh -> "你答了 $answered 题，答对 $correct 题。先把错的题再做一遍。明天再来练 10 分钟。"
    }
}

private fun similarReply(lang: AiLang, payload: JsonObject): String {
    val word = clip(payload.text("expected").ifBlank { payload.text("hanzi") }.ifBlank { payload.text("sentence") }, 12)
            .ifBlank { "这个词" }
    val example = exampleFor(word)
    return when (lang) {
        AiLang.Id -> "Soal serupa: buat satu kalimat dengan «$word». Contoh: $example"
        AiLang.En -> "Similar question: make a sentence with “$word”. Example: $example"
        AiLang.Zh -> "再出一道类似的：用「$word」说一句完整的话。\n例句：$example"
    }
}

private fun examplesReply(lang: AiLang, payload: JsonObject): String {
    val word = clip(payload.text("expected").ifBlank { payload.text("hanzi") }, 12)
    val first = exampleFor(word)
    val second = "我每天学中文。Wǒ měitiān xué Zhōngwén."
    return when (lang) {
        AiLang.Id -> "Contoh: $first\nContoh lain: $second"
        AiLang.En -> "Example: $first\nAnother one: $second"
        AiLang.Zh -> "例句：$first\n再一句：$second"
    }
}

private fun reasonReply(lang: AiLang, payload: JsonObject): String {
    val word = clip(payload.text("hanzi").ifBlank { payload.text("expected") }, 12)
    return when (lang) {
        AiLang.Id -> "Alasan: «$word» termasuk titik lemah terakhirmu, satu putaran lagi akan membantu."
        AiLang.En -> "Why: “$word” is one of your recent weak spots — one more round helps."
        AiLang.Zh -> "推荐理由：「$word」是你最近的薄弱点，再练一遍就能记住。"
    }
}

/** 例句按关键词挑一条；没有匹配时给通用短句。 */
private fun exampleFor(word: String): String = when {
    word.contains("茶") -> "请给我一杯茶。Qǐng gěi wǒ yì bēi chá."
    word.contains("菜单") -> "请给我菜单。Qǐng gěi wǒ càidān."
    word.contains("衣服") -> "我想买一件衣服。Wǒ xiǎng mǎi yí jiàn yīfu."
    word.contains("车站") -> "请问车站在哪里？Qǐngwèn chēzhàn zài nǎlǐ?"
    word.contains("谢谢") -> "谢谢你！Xièxie nǐ!"
    word.isBlank() -> "我每天学中文。Wǒ měitiān xué Zhōngwén."
    else -> "我学中文。Wǒ xué Zhōngwén."
}

private fun clip(value: String, max: Int): String =
    if (value.length <= max) value else value.take(max - 1) + "…"

private fun JsonObject.text(key: String): String =
    (this[key] as? JsonPrimitive)
        ?.takeIf { it.isString }
        ?.contentOrNull
        ?.trim()
        .orEmpty()

private fun JsonObject.int(key: String): Int? =
    (this[key] as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull

private fun JsonObject.bool(key: String): Boolean? =
    (this[key] as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull
