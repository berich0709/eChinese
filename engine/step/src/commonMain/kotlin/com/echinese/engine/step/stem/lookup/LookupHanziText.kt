package com.echinese.engine.step.stem.lookup

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.kit.PinyinLabel
import com.echinese.engine.step.kit.PinyinTextRules
import com.echinese.engine.step.stem.text.HanziTextChar
import com.echinese.engine.step.stem.text.HanziTextData
import com.echinese.engine.step.stem.text.HanziTextSize
import com.echinese.engine.step.stem.text.PinyinMode
import com.echinese.engine.step.stem.text.groupKinsokuClusters
import com.echinese.engine.step.stem.text.pinyinFor
import com.echinese.engine.step.stem.text.reservesPinyinLine

/** 与 T-01 的 hanzi_text 排版保持同一组字号；查词版本只额外画出 .tc.on 选中态。 */
private val HanziStyle = TextStyles.HanziM.copy(fontSize = 36.sp, lineHeight = 43.sp)
private val HanziLargeStyle = TextStyles.HanziL.copy(fontSize = 54.sp, lineHeight = 60.sp)
private val PinyinStyle = PinyinTextRules.style(HanziStyle)
private val PinyinRowHeight = PinyinStyle.lineHeight.value.dp
private val HanziSmallStyle = TextStyles.HanziS.copy(fontSize = 18.sp, lineHeight = 24.sp)
private val SmallPinyinStyle = PinyinTextRules.style(HanziSmallStyle)
private val SmallPinyinRowHeight = SmallPinyinStyle.lineHeight.value.dp
private val LargePinyinStyle = PinyinTextRules.style(HanziLargeStyle)
private val LargePinyinRowHeight = LargePinyinStyle.lineHeight.value.dp

/**
 * 带点字查词的文本题干内容：复用 T-01 的 [HanziTextData] / [PinyinMode] / 字号规则，
 * 每个汉字可点；被点的字用 `.tc.on`（brandSoft 底 + brandInk 字）高亮。
 *
 * 面板不在这里渲染：查词面板是整页遮罩，必须由页面根部的 [LookupPanelHost] 承载。
 * 打开面板后，题干会在自身下方留出面板高度的空间，并用 bringIntoView 让被点的字滚到面板上方。
 *
 * 用法（页面根部）：
 * ```
 * val controller = rememberLookupController()
 * // 文本位置：
 * LookupHanziText(data, pinyinMode, host, controller)
 * // 页面根 Box 里：
 * LookupPanelHost(controller, host)
 * ```
 */
@Composable
fun LookupHanziText(
    data: HanziTextData,
    pinyinMode: PinyinMode,
    host: StepHost,
    controller: LookupController,
    modifier: Modifier = Modifier,
    explainLang: LangCode = host.explainLang,
) {
    val t = LocalTokens.current
    val state = controller.state
    val selectedIndex = state.selection?.index
    val open = state.isOpen
    val revealer = remember { BringIntoViewRequester() }

    Column(modifier.fillMaxWidth()) {
        if (data.size == HanziTextSize.Large) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                LookupHanziRow(
                    data = data,
                    pinyinMode = pinyinMode,
                    selectedIndex = selectedIndex,
                    onCharTap = { index, char -> controller.onCharTap(host, index, char) },
                )
                TranslationLine(data, explainLang)
            }
        } else {
            ECard(
                modifier = Modifier.fillMaxWidth(),
                raised = true,
                radius = t.radii.xxl,
                padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.lg),
            ) {
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    LookupHanziRow(
                        data = data,
                        pinyinMode = pinyinMode,
                        selectedIndex = selectedIndex,
                        onCharTap = { index, char -> controller.onCharTap(host, index, char) },
                    )
                    TranslationLine(data, explainLang)
                }
            }
        }
        if (open) {
            // 面板盖住屏幕底部：在内容下方留出面板高度，bringIntoView 才能把字滚到面板上方。
            Spacer(Modifier.height(controller.panelHeight + t.spacing.sm))
            Box(Modifier.fillMaxWidth().height(1.dp).bringIntoViewRequester(revealer))
        }
    }

    if (open) {
        LaunchedEffect(open, controller.panelHeight, state.loading) {
            // 等两帧：第一帧组合出占位空间，第二帧父级滚动容器完成测量。
            withFrameNanos { }
            withFrameNanos { }
            runCatching { revealer.bringIntoView() }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LookupHanziRow(
    data: HanziTextData,
    pinyinMode: PinyinMode,
    selectedIndex: Int?,
    onCharTap: (Int, HanziTextChar) -> Unit,
) {
    val size = data.size
    val gap = if (size == HanziTextSize.Small) 0.dp else 2.dp
    val indexedClusters = remember(data.chars) {
        val raw = groupKinsokuClusters(data.chars)
        var cursor = 0
        raw.map { group ->
            group.map { ch ->
                val idx = cursor
                cursor++
                idx to ch
            }
        }
    }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.Bottom,
    ) {
        indexedClusters.forEach { cluster ->
            if (cluster.size == 1) {
                val (index, char) = cluster.first()
                LookupCharCell(
                    char = char,
                    index = index,
                    pinyinMode = pinyinMode,
                    size = size,
                    selected = selectedIndex == index,
                    onCharTap = onCharTap,
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    cluster.forEach { (index, char) ->
                        LookupCharCell(
                            char = char,
                            index = index,
                            pinyinMode = pinyinMode,
                            size = size,
                            selected = selectedIndex == index,
                            onCharTap = onCharTap,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LookupCharCell(
    char: HanziTextChar,
    index: Int,
    pinyinMode: PinyinMode,
    size: HanziTextSize,
    selected: Boolean,
    onCharTap: (Int, HanziTextChar) -> Unit,
) {
    val t = LocalTokens.current
    val pinyin = pinyinFor(char, pinyinMode)
    val reserve = reservesPinyinLine(char, pinyinMode)
    val pinyinStyle = when (size) {
        HanziTextSize.Large -> LargePinyinStyle
        HanziTextSize.Small -> SmallPinyinStyle
        HanziTextSize.Normal -> PinyinStyle
    }
    val pinyinRowHeight = when (size) {
        HanziTextSize.Large -> LargePinyinRowHeight
        HanziTextSize.Small -> SmallPinyinRowHeight
        HanziTextSize.Normal -> PinyinRowHeight
    }
    val clickable = !char.isPunctuation
    // 汉字格宽度固定，拼音只能借用相邻空白绘制，不能反过来把字距撑开。
    val cellWidth = when {
        char.isPunctuation -> null
        size == HanziTextSize.Large -> 56.dp
        size == HanziTextSize.Small -> 20.dp
        else -> 38.dp
    }
    val fitWidth = (cellWidth ?: 0.dp) + if (size == HanziTextSize.Small) 0.dp else 2.dp
    val highlight = if (selected) {
        Modifier.clip(RoundedCornerShape(t.radii.sm)).background(t.colors.brandSoft)
    } else {
        Modifier
    }
    Column(
        modifier = Modifier
            .then(if (cellWidth != null) Modifier.width(cellWidth) else Modifier)
            .then(highlight)
            .semantics {
                this.selected = selected
                if (clickable) role = Role.Button
            }
            .testTag(LookupTags.char(index))
            .then(
                if (clickable) {
                    Modifier.clickable(role = Role.Button) { onCharTap(index, char) }
                } else {
                    Modifier
                },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (reserve) {
            Box(Modifier.height(pinyinRowHeight), contentAlignment = Alignment.BottomCenter) {
                if (pinyin != null) {
                    PinyinLabel(
                        text = pinyin,
                        style = pinyinStyle,
                        color = if (selected) t.colors.brandInk else t.colors.muted,
                        fitWidth = fitWidth,
                    )
                }
            }
        }
        EText(
            text = char.text,
            style = when (size) {
                HanziTextSize.Large -> HanziLargeStyle
                HanziTextSize.Small -> HanziSmallStyle
                HanziTextSize.Normal -> HanziStyle
            },
            color = if (selected) t.colors.brandInk else t.colors.ink,
            align = TextAlign.Center,
            maxLines = 1,
        )
    }
}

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
