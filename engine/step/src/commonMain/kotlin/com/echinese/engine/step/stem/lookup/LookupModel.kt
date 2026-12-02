package com.echinese.engine.step.stem.lookup

import androidx.compose.runtime.Immutable
import com.echinese.core.model.LangCode
import com.echinese.core.model.play.DictEntry
import com.echinese.core.model.play.DictWord
import com.echinese.core.model.play.MediaRef
import com.echinese.engine.step.stem.text.HanziTextChar

/** 一个字在查词面板里显示的一组数据；释义、组词已经按讲解语言取好。 */
@Immutable
data class LookupPanelData(
    val char: String,
    val pinyin: String,
    val meaning: String,
    val words: List<LookupWordUi> = emptyList(),
    val audio: MediaRef? = null,
    /** 词条对应的考纲考点；为空时面板不显示「加入生词本」。 */
    val pointId: String? = null,
)

/** 面板「组词」里的一行。 */
@Immutable
data class LookupWordUi(
    val hanzi: String,
    val pinyin: String,
    val meaning: String,
)

/** 当前选中的字。index 用来高亮被点的那个格子（同一个字可能出现多次）。 */
@Immutable
data class LookupSelection(val index: Int, val char: HanziTextChar)

/**
 * 查词面板的界面状态：选中哪个字、词条是否回来了、是否已经加入生词本。
 * 不可变数据 + 单向数据流；异步查询由 [LookupController] 负责。
 */
@Immutable
data class LookupUiState(
    val selection: LookupSelection? = null,
    val entry: DictEntry? = null,
    val loading: Boolean = false,
    val added: Boolean = false,
    /** 查词面板是否打开。课文的小气泡只查词、不开面板时 selection 有值而它为 false。 */
    val panelOpen: Boolean = true,
) {
    val isOpen: Boolean get() = selection != null && panelOpen

    /** 把词条映射成面板要显示的数据；查不到或还没回来时返回 null。 */
    fun panel(explainLang: LangCode): LookupPanelData? {
        val selected = selection ?: return null
        val dict = entry ?: return null
        return dict.toLookupPanel(explainLang, fallbackPinyin = selected.char.pinyin)
    }
}

/**
 * 词条 → 面板数据。拼音缺失时回退到题干里这个字的拼音；
 * 释义、组词按讲解语言取，缺语言时由 [com.echinese.core.model.LocalizedText] 统一回退。
 */
fun DictEntry.toLookupPanel(explainLang: LangCode, fallbackPinyin: String? = null): LookupPanelData =
    LookupPanelData(
        char = char,
        pinyin = pinyin.trim().ifEmpty { fallbackPinyin?.trim().orEmpty() },
        meaning = meaning[explainLang].trim().ifEmpty { char },
        words = words.mapNotNull { it.toLookupWord(explainLang) },
        audio = audio,
        pointId = pointId?.takeIf { it.isNotBlank() },
    )

private fun DictWord.toLookupWord(explainLang: LangCode): LookupWordUi? {
    val word = hanzi.trim()
    if (word.isEmpty()) return null
    return LookupWordUi(
        hanzi = word,
        pinyin = pinyin.trim(),
        meaning = meaning[explainLang].trim(),
    )
}
