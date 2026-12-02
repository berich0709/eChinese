package com.echinese.feature.practice.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.DictionaryRepository
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.play.DictEntry
import com.echinese.engine.step.stem.lookup.LookupPanel
import com.echinese.engine.step.stem.lookup.toLookupPanel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/*
 * 长按查词（sop/21 第 06 节「全局查词」）：AI 回复、内容详情、AI 课文里的汉字长按 → 现有查词面板
 * （engine:step 的 LookupPanel，与课文点字查词同一个组件、同一份 LookupStrings），可「加入生词本」。
 *
 * 正文仍然是普通段落排版：连续的汉字各自成一个可长按的格，拉丁字符 / 标点按一段整体排，
 * 这样 FlowRow 换行后的阅读顺序与原文一致，也不会把英文拆成一个个字母。
 *
 * 数据只通过 [DictionaryRepository]（repos.lookup）取；查不到时面板显示「未找到」，不崩。
 * 加入生词本通过 [onFavorite] 直接写学习仓库（没有 StepHost，不走学习事件）。
 */

/** 测试定位用的语义标记：第 [index] 个汉字（按原文的字符下标）。 */
object LookupTextTags {
    fun char(index: Int): String = "discover.lookup.char.$index"
}

/** 长按选中的汉字：同时记住原文下标，同一个字出现多次时只高亮被长按的那一个。 */
internal data class LookupWord(val index: Int, val char: String)

/**
 * 长按查词的状态：选中字、词条、加载与「已加入生词本」。
 * 页面 `remember` 一份，正文和面板共享；异步查询在 [scope] 上跑，dismiss 会取消在途请求。
 */
@Stable
internal class LongPressLookupState(
    private val scope: CoroutineScope,
    private val lookup: DictionaryRepository,
    private val onFavorite: suspend (String) -> Unit = {},
) {
    var selected by mutableStateOf<LookupWord?>(null)
        private set

    var entry by mutableStateOf<DictEntry?>(null)
        private set

    var loading by mutableStateOf(false)
        private set

    var added by mutableStateOf(false)
        private set

    private var job: Job? = null
    private var favoriteJob: Job? = null

    fun onLongPress(index: Int, char: String) {
        if (char.isEmpty() || char.length != 1 || !isHanzi(char[0])) return
        job?.cancel()
        favoriteJob?.cancel()
        selected = LookupWord(index, char)
        entry = null
        loading = true
        added = false
        job = scope.launch {
            val result = try {
                lookup.lookup(char)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            if (selected == LookupWord(index, char)) {
                entry = result
                loading = false
            }
        }
    }

    fun dismiss() {
        job?.cancel()
        job = null
        favoriteJob?.cancel()
        favoriteJob = null
        selected = null
        entry = null
        loading = false
        added = false
    }

    /** 加入生词本：直接收藏词条的考纲考点；没有考点 id（考纲外的字）时面板不显示按钮。 */
    fun markAdded() {
        val pointId = entry?.pointId?.takeIf { it.isNotBlank() } ?: return
        if (added) return
        favoriteJob?.cancel()
        favoriteJob = scope.launch {
            val saved = try {
                onFavorite(pointId)
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
            if (saved && entry?.pointId == pointId) added = true
        }
    }
}

/** 页面级 remember：同一个页面里的所有正文共用一个查词状态。 */
@Composable
internal fun rememberLongPressLookup(
    lookup: DictionaryRepository,
    onFavorite: suspend (String) -> Unit = {},
): LongPressLookupState {
    val scope = rememberCoroutineScope()
    // 回调可能随重组变化（Entry 里是 lambda）；用最新的一份，避免因此重建状态。
    val latestFavorite = rememberUpdatedState(onFavorite)
    return remember(scope, lookup) {
        LongPressLookupState(scope, lookup) { pointId -> latestFavorite.value(pointId) }
    }
}

/**
 * 正文里的长按查词文本。汉字逐字可长按；非汉字按连续片段整体排。
 * [onClick] 非空时，点汉字也调用它（AI 课文的「点句看拼音」仍然可用）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LookupText(
    text: String,
    lookup: LongPressLookupState,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyles.Body,
    color: Color = LocalTokens.current.colors.ink,
    onClick: (() -> Unit)? = null,
) {
    LookupText(
        text = AnnotatedString(text),
        lookup = lookup,
        modifier = modifier,
        style = style,
        color = color,
        onClick = onClick,
    )
}

/** [LookupText] 的富文本版本：保留 AI 课文的新词金线等局部样式。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LookupText(
    text: AnnotatedString,
    lookup: LongPressLookupState,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyles.Body,
    color: Color = LocalTokens.current.colors.ink,
    onClick: (() -> Unit)? = null,
) {
    val runs = remember(text.text) { textRuns(text.text) }
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalArrangement = Arrangement.Top,
    ) {
        runs.forEach { run ->
            when (run) {
                is TextRun.Plain -> EText(
                    text = text.subSequence(run.start, run.end),
                    style = style,
                    color = color,
                    maxLines = Int.MAX_VALUE,
                )

                is TextRun.Hanzi -> LookupChar(
                    text = text,
                    run = run,
                    lookup = lookup,
                    style = style,
                    color = color,
                    onClick = onClick,
                )
            }
        }
    }
}

@Composable
private fun LookupChar(
    text: AnnotatedString,
    run: TextRun.Hanzi,
    lookup: LongPressLookupState,
    style: TextStyle,
    color: Color,
    onClick: (() -> Unit)?,
) {
    val t = LocalTokens.current
    val selected = lookup.selected?.index == run.index
    val shape = RoundedCornerShape(t.radii.xs)
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .testTag(LookupTextTags.char(run.index))
            .clip(shape)
            .then(if (selected) Modifier.background(t.colors.brandSoft) else Modifier)
            .combinedClickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onLongClick = { lookup.onLongPress(run.index, run.char) },
                onClick = { onClick?.invoke() },
            )
            .padding(horizontal = 1.dp),
    ) {
        EText(
            text = text.subSequence(run.index, run.end),
            style = style,
            color = color,
            maxLines = 1,
        )
    }
}

/** 查词面板：由页面根部渲染（与正文同级），面板自带全屏遮罩。 */
@Composable
internal fun LongPressLookupPanel(lookup: LongPressLookupState) {
    val selected = lookup.selected ?: return
    val explainLang = LocalExplainLang.current
    val data = remember(lookup.entry, explainLang, selected.char) {
        lookup.entry?.toLookupPanel(explainLang)
    }
    LookupPanel(
        char = selected.char,
        data = data,
        loading = lookup.loading,
        added = lookup.added,
        onDismiss = lookup::dismiss,
        onPlayAudio = {},
        onAddWord = lookup::markAdded,
    )
}

private sealed interface TextRun {
    data class Plain(val start: Int, val end: Int) : TextRun

    /** [end] 是 char 后面紧跟的收尾标点的位置（避免「？」单独换到下一行）；默认只含一个字。 */
    data class Hanzi(val index: Int, val char: String, val end: Int = index + 1) : TextRun
}

/** 把正文切成「连续非汉字片段」与「单个汉字」；下标按原文字符位置，交给 AnnotatedString 取回局部样式。 */
private fun textRuns(text: String): List<TextRun> {
    val runs = mutableListOf<TextRun>()
    var plainStart = -1
    text.forEachIndexed { index, char ->
        if (isHanzi(char)) {
            if (plainStart >= 0) {
                runs += TextRun.Plain(plainStart, index)
                plainStart = -1
            }
            runs += TextRun.Hanzi(index, char.toString())
        } else if (plainStart < 0 && isClosingPunctuation(char) && runs.lastOrNull() is TextRun.Hanzi) {
            // 句号 / 问号 / 逗号跟着前一个字走，FlowRow 换行时不会让标点单独占一行。
            val last = runs.last() as TextRun.Hanzi
            runs[runs.lastIndex] = last.copy(end = index + 1)
        } else if (plainStart < 0) {
            plainStart = index
        }
    }
    if (plainStart >= 0) runs += TextRun.Plain(plainStart, text.length)
    return runs
}

/** 中文正文里的收尾标点。 */
private fun isClosingPunctuation(char: Char): Boolean =
    char in "，。！？、；：）》」』…—,.!?;:"

/** 基本汉字区与扩展 A 区（这两种覆盖教材和 AI 课文的常用字）。 */
private fun isHanzi(char: Char): Boolean =
    char.code in 0x4E00..0x9FFF || char.code in 0x3400..0x4DBF
