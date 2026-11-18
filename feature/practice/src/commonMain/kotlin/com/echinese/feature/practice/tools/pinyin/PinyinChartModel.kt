package com.echinese.feature.practice.tools.pinyin

import com.echinese.core.model.content.MediaRef
import com.echinese.core.platform.api.AudioPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 拼音表界面状态（不可变）：当前分段 + 正在高亮的格子 id（null 表示没有）。 */
data class PinyinChartUiState(
    val section: PinyinSection = PinyinSection.Tone,
    val activeId: String? = null,
)

/**
 * 拼音表状态：只负责「选分段 / 点读 / 高亮」；播放交给平台 [AudioPlayer]，
 * 页面只读 [state]，事件由页面通过回调传进来（单向数据流）。
 */
class PinyinChartModel(private val audio: AudioPlayer) {
    private val _state = MutableStateFlow(PinyinChartUiState())
    val state: StateFlow<PinyinChartUiState> = _state.asStateFlow()

    /** 切换分段；上一段的高亮不跨段保留。 */
    fun select(section: PinyinSection) {
        _state.update { it.copy(section = section, activeId = null) }
    }

    /** 点读一格：先播放该格音轨，再把它标成高亮。 */
    fun play(cell: PinyinCell) {
        audio.play(MediaRef(cell.audioUrl))
        _state.update { it.copy(activeId = cell.id) }
    }

    /** 高亮到时自动回落；只清除仍是同一格的高亮，避免快速连点时误清后一次。 */
    fun clearHighlight(id: String) {
        _state.update { if (it.activeId == id) it.copy(activeId = null) else it }
    }
}
