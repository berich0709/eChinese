package com.echinese.interactions.objective.charcompose

import com.echinese.core.model.LocalizedText

/**
 * 字框结构。槽位数由结构决定：左右、上下、包围都先按两个字框处理。
 * 本任务实现左右和上下；包围结构保留枚举和兜底布局，后续可以单独细化。
 */
enum class ComposeStructure(val key: String, val slotCount: Int) {
    LeftRight("left_right", 2),
    TopBottom("top_bottom", 2),
    Enclose("enclose", 2),
    ;

    companion object {
        fun fromKey(key: String): ComposeStructure? = entries.firstOrNull { it.key == key }
    }
}

/** 候选部件。id 用于判分，text 是展示的部件（如 氵、口、曷）。 */
data class ComposePart(val id: String, val text: String, val pinyin: String? = null)

/** 题目目标：拼音标签 + 按讲解语言显示的释义。没有 target 时插件不显示目标行。 */
data class ComposeTarget(val pinyin: String?, val meaning: LocalizedText)

/** 部首组字 payload：结构、拼成后的完整汉字、目标提示和候选部件。 */
data class CharComposePayload(
    val structure: ComposeStructure,
    val result: String,
    val target: ComposeTarget?,
    val parts: List<ComposePart>,
)

/** 作答：按槽位顺序放入的部件 id，编码为 {"order": [...]}，交给 order 规则判分。 */
data class CharComposeResponse(val order: List<String>)
