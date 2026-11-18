package com.echinese.engine.step.stem.text

import com.echinese.engine.step.stem.lookup.LocalLookupController
import com.echinese.engine.step.stem.lookup.LookupHanziText

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.content.StemBlock
import com.echinese.engine.step.api.StemRenderer
import com.echinese.engine.step.api.StepHost

/**
 * hanzi_text 题干块：句子 / 词卡上的逐字拼音排版。
 *
 * 拼音档位来自 [StepHost.pinyinDisplay]（all / new_words / off）；同一份组件也接受
 * [PinyinMode] 参数，题干宿主可以临时覆盖（T-06 的 .pytoggle 用）。
 * 页面提供了 [LocalLookupController] 时汉字可点、弹出查词面板（T-02）；也可以显式传 [onCharTap] 覆盖。
 */
class HanziTextStem(
    private val onCharTap: ((HanziTextChar) -> Unit)? = null,
) : StemRenderer {
    override val type = "hanzi_text"

    @Composable
    override fun Render(block: StemBlock, host: StepHost) {
        val data = HanziTextData.from(block.data) ?: return
        val lookup = LocalLookupController.current
        if (lookup != null && onCharTap == null) {
            // 页面提供了查词能力：汉字可点，面板由页面根部的 LookupPanelHost 渲染
            LookupHanziText(data, PinyinMode.from(host.pinyinDisplay), host, lookup)
        } else {
            HanziTextContent(
                data = data,
                pinyinMode = PinyinMode.from(host.pinyinDisplay),
                explainLang = host.explainLang,
                onCharTap = onCharTap,
            )
        }
    }
}

/**
 * 题干内容：普通句子放进描边卡片（原型 .vcard .fsent-card）并带译文；
 * 单词（size = large）不加卡片，保持原型 #s-l-image 的居中大字。
 */
@Composable
fun HanziTextContent(
    data: HanziTextData,
    pinyinMode: PinyinMode,
    explainLang: LangCode,
    modifier: Modifier = Modifier,
    onCharTap: ((HanziTextChar) -> Unit)? = null,
) {
    val t = LocalTokens.current
    if (data.size == HanziTextSize.Large) {
        Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            HanziTextRow(data.chars, pinyinMode, onCharTap = onCharTap, size = data.size)
            TranslationLine(data, explainLang)
        }
    } else {
        ECard(
            modifier = modifier.fillMaxWidth(),
            raised = true,
            radius = t.radii.xxl,
            padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.lg),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                HanziTextRow(data.chars, pinyinMode, onCharTap = onCharTap, size = data.size)
                TranslationLine(data, explainLang)
            }
        }
    }
}

/** 译文是内容数据（跟随讲解语言），不是界面文案。 */
@Composable
private fun TranslationLine(data: HanziTextData, explainLang: LangCode) {
    val text = data.translation?.get(explainLang)?.trim().orEmpty()
    if (text.isEmpty()) return
    val t = LocalTokens.current
    Spacer(Modifier.height(t.spacing.md))
    EText(
        text = text,
        style = TextStyles.Body,
        color = t.colors.muted,
        align = TextAlign.Center,
    )
}
