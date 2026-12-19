package com.echinese.engine.step.kit

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import com.echinese.core.designsystem.components.text.TextStyles

/**
 * 拼音排版的统一规则（后端 C 端规范第 4 节）：
 * - 一字一音：逐字排版由 [com.echinese.engine.step.stem.text.HanziTextRow] 负责，每个汉字一个音节；
 * - 全小写：句首、人名也小写；
 * - 字号 0.55em：相对所在汉字 / 选项文字的字号（题面 22px → 12px，选项 18px → 10px）；
 * - 默认颜色是 muted（由调用方统一取 `LocalTokens.current.colors.muted`）。
 *
 * 四声调柔和色标是课程学习的可选辅助开关，本期不做。
 */
object PinyinTextRules {
    /** 拼音字号占所在汉字 / 选项文字字号的比例。 */
    const val SIZE_RATIO = 0.55f

    /** 行高与拼音字号的比例：与原先 12sp / 15sp 的层级一致。 */
    private const val LINE_HEIGHT_RATIO = 1.2f

    /** 显示用拼音文本：去掉首尾空白并全小写；空串按没有拼音处理。 */
    fun display(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }?.lowercase()

    /**
     * 按所在文字样式 [hanziStyle] 的字号算拼音样式：字号 0.55em、行高随字号缩放。
     * [base] 只提供字重 / 字距等其它排版属性（默认 [TextStyles.Pinyin]）。
     */
    fun style(hanziStyle: TextStyle, base: TextStyle = TextStyles.Pinyin): TextStyle {
        val hanziSize = hanziStyle.fontSize
        if (hanziSize == TextUnit.Unspecified) return base
        val size = hanziSize * SIZE_RATIO
        return base.copy(fontSize = size, lineHeight = size * LINE_HEIGHT_RATIO)
    }
}
