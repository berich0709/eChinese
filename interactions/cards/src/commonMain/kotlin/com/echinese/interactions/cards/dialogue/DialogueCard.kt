package com.echinese.interactions.cards.dialogue

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.ai.AiSlotSheetRequest
import com.echinese.core.designsystem.components.ai.LocalAiSlotSheet
import com.echinese.core.designsystem.slot.LocalAiSlotHost
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ai.AiSlots
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.course.Material
import com.echinese.core.platform.api.AudioState
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.stem.lookup.LocalLookupController
import com.echinese.engine.step.stem.lookup.LookupController
import com.echinese.engine.step.stem.text.HanziTextChar
import com.echinese.engine.step.stem.text.PinyinMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** 慢速档位：原型和 S1 规格的 0.6×。 */
internal const val DialogueSlowSpeed = 0.6f

/** 整句音频异常时停留一下再继续下一句，避免整段播放一闪而过。 */
private const val StartTimeoutMs = 5_000L
private const val LineTimeoutMs = 60_000L
private const val FailedHoldMs = 1_200L

/** 测试用的语义标记：顶部开关、每句气泡、说话人发音按钮、点字小气泡。 */
object DialogueTags {
    const val PinyinToggle = "dialogue.pinyin"
    const val TranslationToggle = "dialogue.translation"
    const val PlayAll = "dialogue.play_all"
    const val Slow = "dialogue.slow"
    const val LookupBubble = "dialogue.lookup"

    fun line(index: Int): String = "dialogue.line.$index"
    fun speaker(index: Int): String = "dialogue.speaker.$index"
}

/**
 * 本步内的开关与播放状态。不可变数据 + 单向数据流；只在本步可见，换题即重置。
 * 拼音 / 翻译默认打开；慢速默认关闭。
 */
@Immutable
internal data class DialogueUiState(
    val pinyinVisible: Boolean = true,
    val translationVisible: Boolean = true,
    val slow: Boolean = false,
    /** 当前高亮（正在播放或刚点过）的句子序号，null 表示没有。 */
    val playingLine: Int? = null,
    val playingAll: Boolean = false,
    /** 点字小气泡选中的句子与字序号；null 表示气泡收起。 */
    val selectedLine: Int? = null,
    val selectedChar: Int? = null,
)

/** 拼音开关初值跟随宿主设置：off 关闭，all / new_words 都从打开开始。 */
internal fun initialPinyinVisible(pinyinDisplay: String): Boolean =
    PinyinMode.from(pinyinDisplay) != PinyinMode.Off

/** 慢速开关对应的播放倍率。 */
internal fun playbackSpeed(slow: Boolean): Float = if (slow) DialogueSlowSpeed else 1f

/** 没有 url 的音频视作缺失，🔊 置灰。 */
internal fun MediaRef?.playable(): MediaRef? = this?.takeIf { it.url.isNotBlank() }

/**
 * 情景对话卡片：顶部开关行 + 左右交替的对话气泡。
 *
 * 第一句在左（index 偶数），第二句在右，以此类推；气泡可点播放，当前句用品牌色描边。
 * 点字查词复用页面提供的 [LocalLookupController]：有 pointId 的字可点，弹出「字 拼音 · 释义」小气泡；
 * 只查询不开面板（B-1），点气泡里的「更多 ›」才打开查词面板；点气泡外的空白处收起。
 * 小气泡的 pop 和按压都走设计系统的动效分级。
 */
@Composable
internal fun DialogueCard(payload: Material, host: StepHost) {
    val t = LocalTokens.current
    val lookup = LocalLookupController.current
    val uiState = remember(payload) {
        mutableStateOf(DialogueUiState(pinyinVisible = initialPinyinVisible(host.pinyinDisplay)))
    }
    // 长按气泡 → 「解释这句」底部面板；面板由页面根部画（插件自己画会被题干滚动裁剪）。
    val aiSheet = LocalAiSlotSheet.current
    val aiSlotHost = LocalAiSlotHost.current
    val explainLabel = str("cards.dialogue.explain")
    fun explainLine(index: Int) {
        val controller = aiSheet ?: return
        if (aiSlotHost == null) return
        val line = payload.lines.getOrNull(index) ?: return
        val sentence = line.sentence.chars.joinToString("") { it.c }
        controller.open(
            AiSlotSheetRequest(
                slot = AiSlots.TEXT_SENTENCE,
                payload = buildJsonObject {
                    put("sentence", sentence)
                    put("pinyin", line.sentence.chars.joinToString(" ") { it.pinyin })
                    put("translation", line.sentence.translation[host.explainLang].trim())
                    put("speaker", line.speaker[host.explainLang].trim())
                },
                title = explainLabel,
                caption = sentence,
            ),
        )
    }
    val ui = uiState.value
    val scope = rememberCoroutineScope()
    val playJob = remember(payload) { mutableStateOf<Job?>(null) }
    val dismissSource = remember { MutableInteractionSource() }
    val offsets = remember(payload) {
        var sum = 0
        payload.lines.map { line -> sum.also { sum += line.sentence.chars.size } }
    }

    fun dismissLookup() {
        if (uiState.value.selectedLine != null) {
            uiState.value = uiState.value.copy(selectedLine = null, selectedChar = null)
        }
        lookup?.dismiss()
    }

    fun playLine(index: Int) {
        val audio = payload.lines.getOrNull(index)?.sentence?.audio.playable() ?: return
        playJob.value?.cancel()
        dismissLookup()
        val speed = playbackSpeed(uiState.value.slow)
        uiState.value = uiState.value.copy(playingLine = index, playingAll = false)
        host.audio.play(audio, speed)
        playJob.value = scope.launch {
            awaitPlayback(host)
            if (!uiState.value.playingAll && uiState.value.playingLine == index) {
                uiState.value = uiState.value.copy(playingLine = null)
            }
        }
    }

    fun togglePlayAll() {
        if (uiState.value.playingAll) {
            playJob.value?.cancel()
            host.audio.stop()
            uiState.value = uiState.value.copy(playingAll = false, playingLine = null)
            return
        }
        if (payload.lines.none { it.sentence.audio.playable() != null }) return
        playJob.value?.cancel()
        dismissLookup()
        uiState.value = uiState.value.copy(playingAll = true)
        playJob.value = scope.launch {
            payload.lines.forEachIndexed { index, line ->
                val audio = line.sentence.audio.playable() ?: return@forEachIndexed
                uiState.value = uiState.value.copy(playingLine = index)
                runCatching { host.audio.play(audio, playbackSpeed(uiState.value.slow)) }
                awaitPlayback(host)
            }
            uiState.value = uiState.value.copy(playingAll = false, playingLine = null)
        }
    }

    val lookupOpen = lookup?.state?.isOpen ?: false
    LaunchedEffect(lookupOpen) {
        // 页面根部的查词面板被遮罩关闭时，本插件的小气泡也一起收起。
        if (lookup != null && !lookupOpen && uiState.value.selectedLine != null) {
            uiState.value = uiState.value.copy(selectedLine = null, selectedChar = null)
        }
    }

    DisposableEffect(payload) {
        onDispose {
            playJob.value?.cancel()
            host.audio.stop()
        }
    }

    Box(
        Modifier
            .fillMaxWidth()
            .clickable(interactionSource = dismissSource, indication = null, onClick = ::dismissLookup),
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.md)) {
            DialogueToggles(
                state = ui,
                hasAudio = payload.lines.any { it.sentence.audio.playable() != null },
                onTogglePinyin = {
                    uiState.value = uiState.value.copy(pinyinVisible = !uiState.value.pinyinVisible)
                },
                onToggleTranslation = {
                    uiState.value = uiState.value.copy(translationVisible = !uiState.value.translationVisible)
                },
                onTogglePlayAll = ::togglePlayAll,
                onToggleSlow = { uiState.value = uiState.value.copy(slow = !uiState.value.slow) },
            )
            payload.lines.forEachIndexed { index, line ->
                val selectedIndex = if (ui.selectedLine == index) ui.selectedChar else null
                DialogueBubble(
                    line = line,
                    index = index,
                    right = index % 2 == 1,
                    host = host,
                    pinyinMode = if (ui.pinyinVisible) PinyinMode.All else PinyinMode.Off,
                    translationVisible = ui.translationVisible,
                    playing = ui.playingLine == index,
                    selectedChar = selectedIndex?.let { line.sentence.chars.getOrNull(it) },
                    selectedMeaning = selectedIndex?.let {
                        lookupMeaning(lookup, host, ui, offsets, payload, index, it)
                    }.orEmpty(),
                    onPlay = { playLine(index) },
                    onExplain = { explainLine(index) },
                    onCharTap = { charIndex ->
                        val source = line.sentence.chars.getOrNull(charIndex)
                        if (source?.pointId == null) {
                            // 非查词字落在气泡里：等同点这一句，播发音。
                            playLine(index)
                        } else {
                            val alreadySelected = uiState.value.selectedLine == index &&
                                uiState.value.selectedChar == charIndex
                            if (!alreadySelected) {
                                uiState.value = uiState.value.copy(selectedLine = index, selectedChar = charIndex)
                                // 课文先只出小气泡；面板等用户点气泡里的「更多」再打开（B-1）。
                                lookup?.onCharTapOnly(
                                    host = host,
                                    index = offsets[index] + charIndex,
                                    char = HanziTextChar(source.c, source.pinyin.takeIf { it.isNotBlank() }),
                                )
                            }
                        }
                    },
                    onLookupMore = lookup?.let { controller -> { controller.openPanel() } },
                    onDismissLookup = ::dismissLookup,
                )
            }
        }
    }
}

/**
 * 当前选中的字是否有对应词条：只有控制器仍选中这个字（同一句、同一个全局字序号）才显示释义。
 * 查不到词条时返回空串，小气泡只显示字和拼音。
 */
private fun lookupMeaning(
    lookup: LookupController?,
    host: StepHost,
    state: DialogueUiState,
    offsets: List<Int>,
    payload: Material,
    lineIndex: Int,
    charIndex: Int,
): String {
    val controller = lookup ?: return ""
    val selection = controller.state.selection ?: return ""
    val entry = controller.state.entry ?: return ""
    if (state.selectedLine != lineIndex || state.selectedChar != charIndex) return ""
    if (selection.index != offsets.getOrElse(lineIndex) { 0 } + charIndex) return ""
    val source = payload.lines.getOrNull(lineIndex)?.sentence?.chars?.getOrNull(charIndex) ?: return ""
    if (selection.char.text != source.c) return ""
    return entry.meaning[host.explainLang].trim()
}

/**
 * 等一句音频播完：先等播放器进入 Playing（或 Failed），再等它离开 Playing。
 * 播放器状态不变化时用超时兜底，整段连播不会卡死。
 */
private suspend fun awaitPlayback(host: StepHost) {
    val started = withTimeoutOrNull(StartTimeoutMs) {
        host.audio.state.first { it is AudioState.Playing || it is AudioState.Failed }
    }
    if (started !is AudioState.Playing) {
        delay(FailedHoldMs)
        return
    }
    withTimeoutOrNull(LineTimeoutMs) {
        host.audio.state.first { it !is AudioState.Playing }
    }
}
