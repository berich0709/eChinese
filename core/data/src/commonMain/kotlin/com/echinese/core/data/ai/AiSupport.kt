package com.echinese.core.data.ai

import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText

/** AI 老师（演示 Mock）支持的讲解语言；未知语言按印尼语处理（与 App 默认一致）。 */
internal enum class AiLang(val code: LangCode) {
    Id(Langs.ID),
    En(Langs.EN),
    Zh(Langs.ZH),
}

internal fun LangCode.asAiLang(): AiLang = when (this) {
    Langs.ZH -> AiLang.Zh
    Langs.EN -> AiLang.En
    else -> AiLang.Id
}

/** 人设要求「每条回复 ≤ 120 字」；同时作为 Mock 流式输出的安全上限。 */
internal const val MAX_REPLY_CHARS = 120

/**
 * 超长时截断并加省略号：优先在句末标点处截断，避免把一句话切成两半。
 * 正常内容都在 120 字以内，这里只兜底。
 */
internal fun fitReply(text: String): String {
    if (text.length <= MAX_REPLY_CHARS) return text
    val cut = text.take(MAX_REPLY_CHARS - 1)
    val at = cut.indexOfLast { it in "。！？.!?;；,， " }
    val body = if (at >= MAX_REPLY_CHARS / 2) cut.substring(0, at + 1).trimEnd() else cut.trimEnd()
    return body + "…"
}

/** 三语文案（id / en / zh）的简写；AI 内容数据，不是界面文案。 */
internal fun localized(id: String, en: String, zh: String): LocalizedText =
    LocalizedText.of(Langs.ID to id, Langs.EN to en, Langs.ZH to zh)
