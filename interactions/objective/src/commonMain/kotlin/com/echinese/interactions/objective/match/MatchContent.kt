package com.echinese.interactions.objective.match

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.kit.OptionMediaContent
import com.echinese.engine.step.kit.OptionMediaStyle
import com.echinese.engine.step.kit.OptionMediaView

/**
 * 配对单元 / 候选 / 行的内容：带图片或音频的内容项（后端 ContentItem）走多模态内容组件；
 * 声调等特殊渲染类型仍交给选项渲染器；纯文字用配对卡片自己的紧凑字号。
 */
@Composable
internal fun MatchItemContent(
    item: MatchItem,
    visual: OptionVisual,
    host: StepHost,
    imageSize: Dp = 44.dp,
) {
    val render = item.render
    if (render != "text" && render != "image") {
        val renderer = host.optionRenderer(render)
        if (renderer != null) {
            renderer.Render(item.raw, visual, host)
            return
        }
    }
    val content = remember(item.raw) { OptionMediaContent.from(item.raw) }
    if (content.isEmpty) {
        if (render != "text") {
            val renderer = host.optionRenderer(render)
            if (renderer != null) {
                renderer.Render(item.raw, visual, host)
                return
            }
        }
        item.text?.let {
            EText(it, style = TextStyles.Title, color = LocalTokens.current.colors.ink, maxLines = 2)
        }
        return
    }
    val withPinyin = content.pinyin != null
    OptionMediaView(
        content = content,
        host = host,
        style = OptionMediaStyle(
            textStyle = if (withPinyin) TextStyles.HanziS else TextStyles.Title,
            pinyinStyle = TextStyles.Micro,
            maxLines = if (withPinyin) 1 else 2,
            imageSize = imageSize,
            audioButtonSize = 28.dp,
            dividerHeight = 20.dp,
            spacing = 6.dp,
        ),
    )
}
