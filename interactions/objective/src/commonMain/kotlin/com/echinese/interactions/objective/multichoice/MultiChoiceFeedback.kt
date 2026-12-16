package com.echinese.interactions.objective.multichoice

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.EJson
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import kotlinx.serialization.json.JsonObject

/**
 * 选项级 feedback（CC-6）：后端 choice 选项的 feedback（translatable + solution）。
 * 适配器把 LocalizedText 原样透传进选项 JSON，这里按讲解语言取文字；坏数据 / 空文本返回 null。
 */
internal fun optionFeedbackText(option: JsonObject, explainLang: LangCode): String? {
    val json = option["feedback"] as? JsonObject ?: return null
    val text = runCatching { EJson.decodeFromJsonElement(LocalizedText.serializer(), json) }.getOrNull()
        ?: return null
    return text[explainLang]?.trim()?.takeIf { it.isNotEmpty() }
}

/** 已检查后显示在选中的选项下方；没有 feedback（或不在检查后）时不占位。 */
@Composable
internal fun OptionFeedback(
    option: JsonObject,
    show: Boolean,
    explainLang: LangCode,
    modifier: Modifier = Modifier,
) {
    if (!show) return
    val text = remember(option, explainLang) { optionFeedbackText(option, explainLang) } ?: return
    EText(
        text = text,
        modifier = modifier.fillMaxWidth(),
        style = TextStyles.Small,
        color = LocalTokens.current.colors.ink2,
    )
}
