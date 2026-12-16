package com.echinese.feature.practice.discover

import com.echinese.core.designsystem.slot.VideoSession
import com.echinese.core.designsystem.slot.VideoState
import com.echinese.core.model.play.MediaRef
import com.echinese.core.platform.api.AudioPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 竖屏视频下方的学习页签：本句讲解 / 视频总结 / 生词本。 */
internal enum class DemoTab { Explain, Summary, Words }

/** 浮层面板：竖屏用于查词（Word），全屏横屏右侧栏还可用于讲解 / 总结 / 生词本。 */
internal enum class DemoSheet { None, Explain, Summary, Words, Word }

internal data class VideoDemoUiState(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playing: Boolean = false,
    val failed: Boolean = false,
    /** 当前句下标；第一句之前为 -1（字幕不显示，下方讲解默认展示第 1 句）。 */
    val sentence: Int = -1,
    /** 当前句里的第几个小句（字幕层只显示这一小句）。 */
    val clause: Int = 0,
    /** 竖屏下方当前页签。 */
    val tab: DemoTab = DemoTab.Explain,
    /** 查词面板（竖屏底部弹窗 / 全屏右侧栏）及全屏右侧讲解栏。 */
    val sheet: DemoSheet = DemoSheet.None,
    /** 查词面板里的词。 */
    val word: String? = null,
    /** 生词本（本次打开有效，按收藏顺序）。 */
    val saved: List<String> = emptyList(),
    /** 横屏全屏模式。 */
    val fullscreen: Boolean = false,
    /** 单句循环：播到当前句结尾跳回句首。 */
    val loop: Boolean = false,
    val speed: Float = 1f,
    val pinyin: Boolean = true,
    val translation: Boolean = true,
) {
    /** 讲解区展示的句子下标：播到第一句之前默认显示第 1 句，避免空白。 */
    val explainIndex: Int get() = sentence.coerceAtLeast(0)
}

/**
 * 视频 Demo 的状态与操作：
 * - 播放器每 ~200ms 报一次位置 → 算出当前句 / 当前小句，画面字幕和下方本句讲解同步跟着走；
 * - 点字幕或讲解里的词：暂停，打开查词卡（拼音、朗读、HSK、词性、印尼语释义、用法说明、拼音例句、收藏）；
 * - 支持横屏全屏（不重载播放器），全屏时右侧抽屉可继续看讲解 / 查词 / 总结 / 生词本；
 * - 单句循环、重播这句、上一句 / 下一句、倍速、拼音 / 翻译开关。
 *
 * [session] 为 null（截图测试 / 没有视频引擎）时只维护界面状态。
 */
internal class VideoDemoModel(
    val content: VideoDemoContent,
    private val session: VideoSession?,
    private val audio: AudioPlayer?,
) {
    private val _state = MutableStateFlow(VideoDemoUiState())
    val state: StateFlow<VideoDemoUiState> = _state.asStateFlow()

    private val sentences get() = content.sentences

    /** 播放器状态 → 当前句 / 小句；单句循环在这里跳回句首。 */
    fun onVideoState(video: VideoState) {
        val before = _state.value
        val looping = before.loop && before.sentence in sentences.indices
        if (looping) {
            val current = sentences[before.sentence]
            val pastEnd = video.phase == VideoState.Phase.Playing && video.positionMs >= current.endMs
            if (pastEnd || video.phase == VideoState.Phase.Ended) {
                session?.seekTo(current.startMs)
                if (video.phase == VideoState.Phase.Ended) session?.play()
                return
            }
        }
        val index = demoSentenceAt(sentences, video.positionMs)
        _state.update {
            it.copy(
                positionMs = video.positionMs,
                durationMs = if (video.durationMs > 0L) video.durationMs else it.durationMs,
                playing = video.phase == VideoState.Phase.Playing || video.phase == VideoState.Phase.Buffering,
                failed = video.phase == VideoState.Phase.Failed,
                sentence = index,
                clause = if (index >= 0) demoClauseAt(sentences[index], video.positionMs) else 0,
                speed = video.speed,
            )
        }
    }

    /** 点画面：播放中暂停，暂停中继续播。 */
    fun tapVideo() = togglePlay()

    fun play() {
        audio?.stop()
        _state.update { it.copy(sheet = DemoSheet.None, word = null) }
        session?.play()
    }

    fun pause() {
        session?.pause()
        _state.update { it.copy(playing = false) }
    }

    fun togglePlay() {
        if (_state.value.playing) pause() else play()
    }

    fun selectTab(tab: DemoTab) {
        _state.update { it.copy(tab = tab) }
    }

    /** 全屏右侧栏开关（点已打开的同一个面板则收起）；竖屏切页签。 */
    fun toggleSideSheet(sheet: DemoSheet) {
        if (_state.value.fullscreen) {
            if (_state.value.sheet == sheet) {
                closeSheet()
            } else {
                pause()
                _state.update { it.copy(sheet = sheet, word = null) }
            }
        } else {
            val target = when (sheet) {
                DemoSheet.Summary -> DemoTab.Summary
                DemoSheet.Words -> DemoTab.Words
                else -> DemoTab.Explain
            }
            selectTab(target)
        }
    }

    fun closeSheet() {
        _state.update { it.copy(sheet = DemoSheet.None, word = null) }
    }

    /** 点词：词典里有才打开查词卡，同时暂停视频。 */
    fun tapWord(word: String) {
        if (word !in content.dict) return
        pause()
        _state.update { it.copy(sheet = DemoSheet.Word, word = word) }
    }

    fun enterFullscreen() {
        _state.update { it.copy(fullscreen = true) }
    }

    fun exitFullscreen() {
        _state.update {
            // 退回竖屏时，非查词的侧边栏切回对应页签，不留弹窗。
            val tab = when (it.sheet) {
                DemoSheet.Summary -> DemoTab.Summary
                DemoSheet.Words -> DemoTab.Words
                DemoSheet.Explain -> DemoTab.Explain
                else -> it.tab
            }
            val sheet = if (it.sheet == DemoSheet.Word) DemoSheet.Word else DemoSheet.None
            it.copy(fullscreen = false, tab = tab, sheet = sheet)
        }
    }

    fun toggleFullscreen() {
        if (_state.value.fullscreen) exitFullscreen() else enterFullscreen()
    }

    /** 跳到第 [index] 句开头；默认接着播放。 */
    fun seekToSentence(index: Int, autoPlay: Boolean = true) {
        val target = sentences.getOrNull(index) ?: return
        session?.seekTo(target.startMs)
        _state.update {
            it.copy(positionMs = target.startMs, sentence = index, clause = 0, sheet = DemoSheet.None, word = null)
        }
        if (autoPlay) play()
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        session?.seekTo(clamped)
        val index = demoSentenceAt(sentences, clamped)
        _state.update {
            it.copy(
                positionMs = clamped,
                sentence = index,
                clause = if (index >= 0) demoClauseAt(sentences[index], clamped) else 0,
            )
        }
    }

    fun replaySentence() = seekToSentence(_state.value.sentence.coerceAtLeast(0))

    fun previousSentence() = seekToSentence((_state.value.sentence - 1).coerceAtLeast(0))

    fun nextSentence() {
        val next = _state.value.sentence + 1
        if (next in sentences.indices) seekToSentence(next)
    }

    fun toggleLoop() {
        _state.update { it.copy(loop = !it.loop) }
    }

    /** 倍速 0.75 → 1 → 1.25 → 0.75。 */
    fun cycleSpeed() {
        val next = nextDemoSpeed(_state.value.speed)
        session?.setSpeed(next)
        _state.update { it.copy(speed = next) }
    }

    fun togglePinyin() {
        _state.update { it.copy(pinyin = !it.pinyin) }
    }

    fun toggleTranslation() {
        _state.update { it.copy(translation = !it.translation) }
    }

    fun toggleSaved(word: String) {
        _state.update { it.copy(saved = if (word in it.saved) it.saved - word else it.saved + word) }
    }

    /** 朗读一个词或一句（TTS），视频先暂停。 */
    fun speak(text: String) {
        if (text.isBlank()) return
        pause()
        audio?.play(MediaRef(TTS_URL_PREFIX + text))
    }
}

internal val DEMO_SPEEDS = listOf(0.75f, 1f, 1.25f)

internal fun nextDemoSpeed(speed: Float): Float {
    val index = DEMO_SPEEDS.indexOfFirst { kotlin.math.abs(it - speed) < 0.01f }
    return DEMO_SPEEDS[(index + 1).mod(DEMO_SPEEDS.size)]
}

/** mm:ss。 */
internal fun demoTimeLabel(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val m = total / 60L
    val s = total % 60L
    return "$m:" + if (s < 10L) "0$s" else "$s"
}
