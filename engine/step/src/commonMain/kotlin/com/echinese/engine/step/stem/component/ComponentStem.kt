package com.echinese.engine.step.stem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.content.StemBlock
import com.echinese.engine.step.api.StemRenderer
import com.echinese.engine.step.api.StepHost

/** 部件方块的边长（原型 .part 72px）。 */
private val PartSize = 72.dp

/** 部件大字 44sp（原型 .part 44px）。 */
private val PartStyle = TextStyles.HanziL.copy(fontSize = 44.sp, lineHeight = 48.sp)

/** 释义 14sp（原型 .part-stem 内联 14px / 600）。 */
private val MeaningStyle = TextStyles.Small.copy(fontSize = 14.sp, lineHeight = 20.sp)

/**
 * component 题干块（原型 .part-stem）：部件大字 + 名称拼音 + 释义。
 *
 * 卡片、颜色、圆角、间距全部来自 designsystem；名称和释义是题目数据，不走 LocalStrings。
 * 数据缺名称或释义时只显示已有的部分；缺部件字时整块跳过。
 */
object ComponentStem : StemRenderer {
    override val type = "component"

    @Composable
    override fun Render(block: StemBlock, host: StepHost) {
        val data = ComponentStemData.from(block.data) ?: return
        ComponentStemContent(data = data, explainLang = host.explainLang)
    }
}

/** 单独的题干内容，便于截图测试和后续复用。 */
@Composable
fun ComponentStemContent(
    data: ComponentStemData,
    explainLang: LangCode,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val meaning = data.meaning?.get(explainLang)?.trim().orEmpty()
    ECard(
        modifier = modifier.fillMaxWidth(),
        radius = t.radii.xxl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(PartSize)
                    .clip(RoundedCornerShape(t.radii.xl))
                    .background(t.colors.brandSoft),
                contentAlignment = Alignment.Center,
            ) {
                EText(
                    text = data.component,
                    style = PartStyle,
                    color = t.colors.brandInk,
                    align = TextAlign.Center,
                    maxLines = 1,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (data.name != null) {
                    EText(
                        text = data.name,
                        style = TextStyles.Title,
                        color = t.colors.ink,
                    )
                }
                if (meaning.isNotEmpty()) {
                    EText(
                        text = meaning,
                        style = MeaningStyle,
                        color = t.colors.muted,
                    )
                }
            }
        }
    }
}
