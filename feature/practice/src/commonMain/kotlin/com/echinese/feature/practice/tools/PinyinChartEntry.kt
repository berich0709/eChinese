package com.echinese.feature.practice.tools

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.feature.practice.tools.pinyin.PinyinChartModel
import com.echinese.feature.practice.tools.pinyin.PinyinChartScreen
import kotlin.reflect.KClass

/**
 * 拼音表页（[Route.PinyinChartRoute]）：声调 / 声母 / 韵母三段，点读走平台 [AudioPlayer]。
 * 普通二级页，不经过课时播放器，所以直接用 host 外的音频服务。
 */
class PinyinChartEntry(private val audio: AudioPlayer) : ScreenEntry {
    override val route: KClass<out Route> = Route.PinyinChartRoute::class
    override val fullScreen = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val model = remember(audio) { PinyinChartModel(audio) }
        val state by model.state.collectAsState()
        PinyinChartScreen(
            state = state,
            onSection = model::select,
            onPlay = model::play,
            onHighlightEnd = model::clearHighlight,
            onBack = { nav.back() },
        )
    }
}
