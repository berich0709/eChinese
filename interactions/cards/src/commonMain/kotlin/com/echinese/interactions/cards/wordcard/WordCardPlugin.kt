package com.echinese.interactions.cards.wordcard

import androidx.compose.runtime.Composable
import com.echinese.core.model.EJson
import com.echinese.core.model.play.Word
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.interactions.cards.common.WordCardContent
import kotlinx.serialization.json.JsonObject

/** 词卡数据：直接复用协议里的 [Word]（词条、释义、词性、HSK 等级、音频、例句）。 */
data class WordCardPayload(val word: Word)

/**
 * 词卡（word_card）：展示类步骤，`answerable = false`，引擎底部直接显示「继续」。
 *
 * 插件只负责词卡本身：汉字、拼音、发音、释义（讲解语言）、词性、HSK 等级、例句。
 * 展示部分抽成公共组件 [WordCardContent]（XLG-CC-3：组合讲解卡的 entry 块复用同一份）。
 * 作答为空：展示类步骤不需要作答，`R = Unit` 只是接口占位。
 */
object WordCardPlugin : StepPlugin<WordCardPayload, Unit> {
    override val type = "word_card"
    override val answerable = false

    override fun decode(payload: JsonObject): WordCardPayload {
        val raw = payload["word"] as? JsonObject ?: throw PayloadException("missing word")
        val word = runCatching { EJson.decodeFromJsonElement(Word.serializer(), raw) }
            .getOrElse { throw PayloadException("invalid word: ${it.message}", it) }
        if (word.hanzi.isBlank()) throw PayloadException("word hanzi is blank")
        if (word.pinyin.isBlank()) throw PayloadException("word pinyin is blank")
        return WordCardPayload(word)
    }

    override fun encodeResponse(response: Unit): JsonObject = JsonObject(emptyMap())

    override fun decodeResponse(json: JsonObject) = Unit

    @Composable
    override fun Content(payload: WordCardPayload, state: StepUiState<Unit>, host: StepHost) {
        WordCardContent(word = payload.word, host = host)
    }
}
