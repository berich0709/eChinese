package com.echinese.interactions.cards.explaincard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LocalizedText
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.stem.lookup.LocalLookupController
import com.echinese.engine.step.stem.text.HanziTextRow
import com.echinese.engine.step.stem.text.HanziTextSize
import com.echinese.engine.step.stem.text.PinyinMode

/**
 * 讲解卡：白卡片里依次是标题（H2）、段落正文、灰底例句块和主色浅底强调条。
 * 例句的逐字排版、拼音档位和点字查词都复用 engine:step 的公共能力。
 */
@Composable
internal fun ExplainCard(payload: ExplainCardPayload, host: StepHost) {
    val t = LocalTokens.current
    val title = payload.title[host.explainLang].trim()
    ECard(
        modifier = Modifier.fillMaxWidth(),
        raised = true,
        radius = t.radii.card,
        padding = PaddingValues(horizontal = t.spacing.xl, vertical = t.spacing.xxl),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            if (title.isNotEmpty()) {
                EText(
                    text = title,
                    style = TextStyles.H2,
                    color = t.colors.ink,
                )
            }
            payload.blocks.forEach { block ->
                when (block) {
                    is ExplainBlock.Paragraph -> Paragraph(block.text, host)
                    is ExplainBlock.Example -> Example(block, host)
                    is ExplainBlock.Emphasis -> Emphasis(block.text, host)
                }
            }
        }
    }
}

/** 段落：正文用 ink2，比标题轻一档。 */
@Composable
private fun Paragraph(text: LocalizedText, host: StepHost) {
    val t = LocalTokens.current
    val value = text[host.explainLang].trim()
    if (value.isNotEmpty()) {
        EText(
            text = value,
            style = TextStyles.Body,
            color = t.colors.ink2,
        )
    }
}

/** 强调条（原型 .explain 的主色浅底条）：brandSoft 底 + brandInk 字。 */
@Composable
private fun Emphasis(text: LocalizedText, host: StepHost) {
    val t = LocalTokens.current
    val value = text[host.explainLang].trim()
    if (value.isEmpty()) return
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.lg))
            .background(t.colors.brandSoft)
            .padding(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        EText(
            text = value,
            style = TextStyles.Body,
            color = t.colors.brandInk,
        )
    }
}

/** 例句块（原型 .explain 的灰底圆角块）：逐字拼音跟随 host.pinyinDisplay，下面是讲解语言译文。 */
@Composable
private fun Example(block: ExplainBlock.Example, host: StepHost) {
    val t = LocalTokens.current
    val lookup = LocalLookupController.current
    val translation = block.translation?.get(host.explainLang)?.trim().orEmpty()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.lg))
            .background(t.colors.bg)
            .padding(horizontal = t.spacing.lg, vertical = t.spacing.md),
        verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        HanziTextRow(
            chars = block.chars,
            pinyinMode = PinyinMode.from(host.pinyinDisplay),
            onCharTap = { char ->
                val index = block.chars.indexOf(char)
                if (lookup != null) {
                    lookup.onCharTap(host, index, char)
                } else {
                    host.event("lookup", mapOf("char" to char.text))
                }
            },
            size = HanziTextSize.Small,
            align = Alignment.Start,
        )
        if (translation.isNotEmpty()) {
            EText(
                text = translation,
                style = TextStyles.Small,
                color = t.colors.ink2,
            )
        }
    }
}
