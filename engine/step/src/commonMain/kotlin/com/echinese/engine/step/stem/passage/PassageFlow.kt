package com.echinese.engine.step.stem.passage

import com.echinese.engine.step.stem.text.HanziTextChar

/** 段落里的一个字，带上它所属的句子下标（点句朗读时用）。 */
internal data class PassageChar(
    val char: HanziTextChar,
    val sentenceIndex: Int,
)

/** 把一篇短文按句子顺序摊平成一段连续的文字。 */
internal fun PassageData.flatChars(): List<PassageChar> = buildList {
    sentences.forEachIndexed { sentenceIndex, sentence ->
        sentence.chars.forEach { char -> add(PassageChar(char, sentenceIndex)) }
    }
}

/** 排版前的一个字格：宽度由汉字和拼音中较宽的那个决定（与 HanziTextRow 的 CharCell 一致）。 */
internal data class PassageCell(
    val charIndex: Int,
    val sentenceIndex: Int,
    val widthPx: Float,
)

/** 已经按 FlowRow 规则排好位置的字格。 */
internal data class PlacedPassageCell(
    val charIndex: Int,
    val sentenceIndex: Int,
    val line: Int,
    val leftPx: Float,
    val widthPx: Float,
)

/**
 * 连续段落的位置表：只用它把「点标点 / 行尾空白」的坐标换算成句子下标。
 * 汉字本身的点击仍由 HanziTextRow 按字处理，不会走到这里。
 */
internal data class PassageFlowLayout(
    val cells: List<PlacedPassageCell>,
    val lineStepPx: Float,
) {
    /** 返回坐标处（或该行末尾空白处）的字格；y 落在行间隙时归到上一行。 */
    fun cellAt(x: Float, y: Float): PlacedPassageCell? {
        if (cells.isEmpty()) return null
        val lastLine = cells.maxOf { it.line }
        val line = if (lineStepPx <= 0f) 0 else (y / lineStepPx).toInt().coerceIn(0, lastLine)
        val onLine = cells.filter { it.line == line }
        if (onLine.isEmpty()) return null
        return onLine.firstOrNull { x < it.leftPx + it.widthPx } ?: onLine.last()
    }
}

/**
 * 按 HanziTextRow（FlowRow，横向 0 间距、纵向 6dp）的规则模拟换行。
 * 只用于命中测试，不参与绘制。
 */
internal fun layoutPassage(
    cells: List<PassageCell>,
    maxWidthPx: Float,
    lineStepPx: Float,
    /** 字与字之间的水平间距（与 HanziTextRow 的 Small 档一致）。 */
    gapPx: Float = 0f,
): PassageFlowLayout {
    var x = 0f
    var line = 0
    val placed = cells.map { cell ->
        if (x > 0f && x + cell.widthPx > maxWidthPx + 0.5f) {
            x = 0f
            line += 1
        }
        val result = PlacedPassageCell(
            charIndex = cell.charIndex,
            sentenceIndex = cell.sentenceIndex,
            line = line,
            leftPx = x,
            widthPx = cell.widthPx,
        )
        x += cell.widthPx + gapPx
        result
    }
    return PassageFlowLayout(placed, lineStepPx)
}
