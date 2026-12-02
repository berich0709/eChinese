package com.echinese.engine.step.stem.lookup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.LineButton
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.overlay.OverlayDefaults
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.play.DictEntry
import com.echinese.core.model.play.MediaRef
import com.echinese.engine.step.api.StepHost

/** 测试用的语义标记：面板本体、逐字格子、加入生词本按钮。 */
object LookupTags {
    const val Panel = "lookup.panel"
    const val AddWord = "lookup.add_word"

    fun char(index: Int): String = "lookup.char.$index"
}

private val CharTileStyle = TextStyles.HanziL.copy(fontSize = 46.sp, lineHeight = 52.sp)
private val PanelPinyinStyle = TextStyles.Question.copy(fontSize = 22.sp, lineHeight = 28.sp)

/**
 * 查词底部面板（原型 #s-l-sentence 的 .dict）：汉字方块、拼音、释义（讲解语言）、组词、
 * 发音、加入生词本。面板必须放在页面根部（[LookupPanelHost]），因为 [BottomSheet] 依赖全屏约束。
 *
 * 文案来自 [LookupStrings]；词条内容来自数据。面板高度通过 [onMeasuredHeight] 回写给题干做自动滚动。
 */
@Composable
fun LookupPanel(
    char: String,
    data: LookupPanelData?,
    loading: Boolean,
    added: Boolean,
    onDismiss: () -> Unit,
    onPlayAudio: (MediaRef) -> Unit,
    onAddWord: () -> Unit,
    modifier: Modifier = Modifier,
    onMeasuredHeight: (Dp) -> Unit = {},
) {
    val t = LocalTokens.current
    val density = LocalDensity.current
    // BottomSheet 自己的顶部 padding + 把手 + 与内容的间距 + 底部 padding。
    val chrome = t.spacing.md + OverlayDefaults.HandleHeight + t.spacing.lg + t.spacing.xxl
    BottomSheet(onDismiss = onDismiss, modifier = modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .testTag(LookupTags.Panel)
                .onGloballyPositioned { coords ->
                    onMeasuredHeight(with(density) { coords.size.height.toDp() } + chrome)
                },
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CharTile(char)
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
                ) {
                    if (data != null) {
                        EText(data.pinyin, style = PanelPinyinStyle, color = t.colors.brandInk, maxLines = 1)
                        EText(data.meaning, style = TextStyles.Body, color = t.colors.ink2)
                    } else {
                        EText(
                            text = str(if (loading) "lookup.loading" else "lookup.not_found"),
                            style = TextStyles.Body,
                            color = t.colors.muted,
                        )
                    }
                }
                if (data != null) {
                    IconButton(
                        icon = EIcons.Speaker,
                        contentDescription = str("lookup.play_audio"),
                        onClick = { data.audio?.let(onPlayAudio) },
                    )
                }
            }
            if (data != null && data.words.isNotEmpty()) {
                Spacer(Modifier.height(t.spacing.lg))
                EText(str("lookup.words"), style = TextStyles.Label, color = t.colors.muted)
                Spacer(Modifier.height(t.spacing.sm))
                Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                    data.words.forEach { word -> LookupWordRow(word) }
                }
            }
            if (data != null && data.pointId != null) {
                Spacer(Modifier.height(t.spacing.md))
                LineButton(
                    text = str(if (added) "lookup.added" else "lookup.add"),
                    onClick = { if (!added) onAddWord() },
                    modifier = Modifier.testTag(LookupTags.AddWord),
                    leadingIcon = EIcons.Cards,
                )
            }
        }
    }
}

@Composable
private fun CharTile(char: String) {
    val t = LocalTokens.current
    Box(
        Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(t.radii.xl))
            .background(t.colors.brandSoft),
        contentAlignment = Alignment.Center,
    ) {
        EText(char, style = CharTileStyle, color = t.colors.brandInk, align = TextAlign.Center, maxLines = 1)
    }
}

@Composable
private fun LookupWordRow(word: LookupWordUi) {
    val t = LocalTokens.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.md))
            .background(t.colors.bg)
            .padding(horizontal = t.spacing.md, vertical = t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EText(word.hanzi, style = TextStyles.H2, color = t.colors.ink, maxLines = 1)
        EText(
            text = word.pinyin,
            modifier = Modifier.padding(start = t.spacing.sm),
            style = TextStyles.Small,
            color = t.colors.brandInk,
            maxLines = 1,
        )
        EText(
            text = word.meaning,
            modifier = Modifier.weight(1f).padding(start = t.spacing.sm),
            style = TextStyles.Small,
            color = t.colors.muted,
            align = TextAlign.End,
            maxLines = 2,
        )
    }
}

/**
 * 把 [LookupController] 的状态渲染成底部面板。放在页面根部（与内容同级）：
 * 面板的遮罩能盖住整页，点空白才能关闭。
 */
@Composable
fun LookupPanelHost(
    controller: LookupController,
    host: StepHost,
    modifier: Modifier = Modifier,
    onAddWord: ((DictEntry) -> Unit)? = null,
) {
    val state = controller.state
    if (!state.isOpen) return
    val selection = state.selection ?: return
    val panel = remember(state.selection, state.entry, host.explainLang) { state.panel(host.explainLang) }
    LookupPanel(
        char = selection.char.text,
        data = panel,
        loading = state.loading,
        added = state.added,
        onDismiss = controller::dismiss,
        onPlayAudio = { ref -> host.audio.play(ref) },
        onAddWord = {
            val entry = state.entry
            val pointId = entry?.pointId
            if (entry != null && pointId != null) {
                controller.markAdded()
                if (onAddWord != null) {
                    onAddWord.invoke(entry)
                } else {
                    // 事件带上被查字的考点 id：AttemptRecorder 按它写收藏（步骤本身的 knowledge 不是这个词）。
                    host.event("add_word", mapOf("char" to entry.char, "pointId" to pointId))
                }
            }
        },
        modifier = modifier,
        onMeasuredHeight = controller::onPanelMeasured,
    )
}
