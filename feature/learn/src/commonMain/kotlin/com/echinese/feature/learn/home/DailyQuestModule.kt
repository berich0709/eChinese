package com.echinese.feature.learn.home

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.slot.HomeModule
import com.echinese.core.model.ext.Navigator
import com.echinese.feature.learn.LearnModel
import com.echinese.feature.learn.LearnUiState
import kotlinx.serialization.json.JsonObject

/**
 * 学习页底部「今日任务」模块（type = daily_quest）。
 * 复用 [LearnModel] 的当前课程选择与进度流，只读展示；卡片本身不可点。
 */
class DailyQuestModule(private val repos: Repositories) : HomeModule {
    override val type: String = "daily_quest"

    @Composable
    override fun Content(config: JsonObject, nav: Navigator) {
        val model = remember(repos) { LearnModel(repos) }
        val state by model.state.collectAsState(initial = LearnUiState())
        DailyQuestCard(state.progress, Modifier.fillMaxWidth())
    }
}
