package com.echinese.feature.practice.discover

import com.echinese.core.designsystem.components.video.VideoController
import com.echinese.core.designsystem.components.video.VideoOverlayInfo
import com.echinese.core.designsystem.slot.VideoState
import com.echinese.core.model.play.MediaRef
import com.echinese.core.platform.api.AudioPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 视频下方的学习页签：本句讲解 / 视频总结 / 生词本。 */
internal enum class DemoTab { Explain, Summary, Words }

/** 浮层：查词卡；全屏时右侧栏也用来显示讲解 / 总结 / 生词本。 */
internal enum class DemoPanel { None, Word, Explain, Summary, Words }

internal data class VideoDemoUiState(
    val positionMs: Long = 0L,
    val playing: Boolean = false,
    /** 当前句下标；第一句之前为 -1（字幕不显示，讲解默认显示第 1 句）。 */
    val sentence: Int = -1,
    /** 当前句里的第几个小句（字幕一次只显示一个小句）。 */
    val clause: Int = 0,
    /** 播放器是否全屏（由播放器的叠加层回报）。 */
    val fullscreen: Boolean = false,
    val tab: DemoTab = DemoTab.Explain,
    val panel: DemoPanel = DemoPanel.None,
    /** 查词卡里的词。 */
    val word: String? = null,
    /** 生词本（本次打开有效，按收藏顺序）。 */
    val saved: List<String> = emptyList(),
    /** 单句循环：播到当前句结尾跳回句首。 */
    val loop: Boolean = false,
    val pinyin: Boolean = true,
    val translation: Boolean = true,
) {
    /** 讲解区显示的句子：第一句之前显示第 1 句。 */
    val explainIndex: Int get() = sentence.coerceAtLeast(0)
}

/**
 * 视频 Demo 的状态与操作。播放、倍速、全屏都由 designsystem 的 VideoPlayer 负责；
 * 这里只根据叠加层回报的播放状态算当前句 / 小句，并通过 [VideoController] 暂停、跳转。
 *
 * - 点字幕或讲解里的词：暂停，打开查词卡（拼音、朗读、HSK、词性、印尼语用法、提示、搭配、例句、收藏）；
 * - 单句循环、重播这句、上一句 / 下一句；拼音 / 翻译开关；
 * - 全屏时讲解 / 总结 / 生词本在右侧栏打开（页面下方的页签在全屏层下面看不到）。
 *
 * [controller] / [audio] 为 null 时（截图测试）只维护界面状态。
 */
internal class VideoDemoModel(
    val content: VideoDemoContent,
    private val controller: VideoController?,
    private val audio: AudioPlayer?,
) {
    private val _state = MutableStateFlow(VideoDemoUiState())
    val state: StateFlow<VideoDemoUiState> = _state.asStateFlow()

    private val sentences get() = content.sentences

    /** 叠加层每次重组回报一次（播放器约 200ms 更新一次位置）。 */
    fun onOverlay(info: VideoOverlayInfo) = onVideoState(info.state, info.fullscreen)

    fun onVideoState(video: VideoState, fullscreen: Boolean = _state.value.fullscreen) {
        val before = _state.value
        if (before.loop && before.sentence in sentences.indices) {
            val current = sentences[before.sentence]
            val pastEnd = video.phase == VideoState.Phase.Playing && video.positionMs >= current.endMs
            if (pastEnd || video.phase == VideoState.Phase.Ended) {
                controller?.seekTo(current.startMs)
                if (video.phase == VideoState.Phase.Ended) controller?.play()
                return
            }
        }
        val index = demoSentenceAt(sentences, video.positionMs)
        _state.update {
            it.copy(
                positionMs = video.positionMs,
                playing = video.phase == VideoState.Phase.Playing || video.phase == VideoState.Phase.Buffering,
                sentence = index,
                clause = if (index >= 0) demoClauseAt(sentences[index], video.positionMs) else 0,
                fullscreen = fullscreen,
                // 退出全屏时收起右侧栏（查词卡保留，竖屏用底部面板继续显示）。
                panel = if (!fullscreen && it.fullscreen && it.panel != DemoPanel.Word) DemoPanel.None else it.panel,
            )
        }
    }

    fun pause() {
        controller?.pause()
        _state.update { it.copy(playing = false) }
    }

    fun play() {
        audio?.stop()
        _state.update { it.copy(panel = DemoPanel.None, word = null) }
        controller?.play()
    }

    /** 点词：词典里有才打开查词卡，同时暂停视频。 */
    fun tapWord(word: String) {
        if (word !in content.dict) return
        pause()
        _state.update { it.copy(panel = DemoPanel.Word, word = word) }
    }

    fun selectTab(tab: DemoTab) {
        _state.update { it.copy(tab = tab) }
    }

    /** 全屏右侧栏：再点同一个就收起。 */
    fun togglePanel(panel: DemoPanel) {
        if (_state.value.panel == panel) {
            closePanel()
        } else {
            pause()
            _state.update { it.copy(panel = panel, word = null) }
        }
    }

    fun closePanel() {
        _state.update { it.copy(panel = DemoPanel.None, word = null) }
    }

    /** 跳到第 [index] 句开头并播放。 */
    fun seekToSentence(index: Int, autoPlay: Boolean = true) {
        val target = sentences.getOrNull(index) ?: return
        controller?.seekTo(target.startMs)
        _state.update { it.copy(positionMs = target.startMs, sentence = index, clause = 0) }
        if (autoPlay) play()
    }

    fun replaySentence() = seekToSentence(_state.value.explainIndex)

    fun previousSentence() = seekToSentence((_state.value.sentence - 1).coerceAtLeast(0))

    fun nextSentence() {
        val next = _state.value.sentence + 1
        if (next in sentences.indices) seekToSentence(next)
    }

    fun toggleLoop() {
        _state.update { it.copy(loop = !it.loop) }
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
