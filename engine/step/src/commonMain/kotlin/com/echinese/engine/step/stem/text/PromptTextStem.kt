package com.echinese.engine.step.stem.text

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.play.StemBlock
import com.echinese.engine.step.api.StemRenderer
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.stem.LocalAutoplayAudio
import com.echinese.engine.step.stem.autoplayAudioOnce

/** 原句字号：原型 .bubble 的 16px / 700。 */
private val PromptStyle = TextStyles.Title

/**
 * text 题干块（原型 #L01 的 S13 排序题题干）：一句学习语言的原句，
 * 翻译 / 排序题用它说明要翻译什么——以前没有渲染器，这种题干被静默丢掉。
 *
 * - 取文：[PromptTextData.textFor]（讲解语言 → id → en，永远不取 zh）；
 * - `bubble = true` 用品牌浅底的说话气泡，否则普通段落；
 * - data 里有 audio 时左侧显示可点的喇叭。
 *
 * data.text 缺失 / 只有 zh 时整块不渲染，不崩页面。
 */
object PromptTextStem : StemRenderer {
    override val type = "text"

    @Composable
    override fun Render(block: StemBlock, host: StepHost) {
        // 同一份 block 数据只解析一次；换讲解语言时只重新取文，不重新解析。
        val data = remember(block.data) { PromptTextData.from(block.data) } ?: return
        val text = data.textFor(host.explainLang) ?: return
        PromptTextContent(text = text, host = host, audio = data.audio, bubble = data.bubble)
    }
}

/** 单独的内容组件：渲染器已经做好取文与容错，宿主 / 截图测试可以直接传展示文本。 */
@Composable
fun PromptTextContent(
    text: String,
    host: StepHost,
    modifier: Modifier = Modifier,
    audio: MediaRef? = null,
    bubble: Boolean = false,
) {
    val t = LocalTokens.current
    val autoplay = LocalAutoplayAudio.current
    LaunchedEffect(audio) { autoplayAudioOnce(autoplay, host.audio, audio) }
    if (bubble) {
        // 说话气泡（repos 原型 .bubble.r）：品牌浅底 + 圆角；宽度跟随原句，最长到一行可用的宽度。
        ECard(
            modifier = modifier,
            background = t.colors.brandSoft,
            borderColor = t.colors.brand.copy(alpha = 0.25f),
            radius = t.radii.lg,
            padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.sm),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (audio != null) SpeakerButton(audio, host)
                EText(text, style = PromptStyle, color = t.colors.ink)
            }
        }
    } else {
        // 普通段落：不加底色，只把原句和喇叭并排。
        Row(
            modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (audio != null) SpeakerButton(audio, host)
            EText(text, Modifier.weight(1f), style = PromptStyle, color = t.colors.ink)
        }
    }
}

/** 原句朗读按钮：40dp 热区、品牌色喇叭（原型 .bubble 的 svg 用品牌色），没有音频时不显示。 */
@Composable
private fun SpeakerButton(audio: MediaRef, host: StepHost) {
    IconButton(
        icon = EIcons.Speaker,
        contentDescription = null,
        onClick = { host.audio.play(audio, 1f) },
        tint = LocalTokens.current.colors.brand,
    )
}
