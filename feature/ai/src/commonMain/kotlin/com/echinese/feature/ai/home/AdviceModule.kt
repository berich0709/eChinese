package com.echinese.feature.ai.home

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.echinese.core.data.api.AiService
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.slot.HomeModule
import com.echinese.core.model.ext.Navigator
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonObject

/**
 * 学习页「AI 今日建议」首页模块（type = ai_advice）。
 * 课程取用户设置里的当前课程，讲解语言进 AiContext；建议按天缓存在 [AdviceCache] 里，
 * 完成一课让进度变化后重新请求。注册见 shell/Plugins.kt 的 homeModules(g)。
 */
class AdviceModule(
    private val ai: AiService,
    private val repos: Repositories,
    private val clock: Clock,
    private val online: StateFlow<Boolean>,
) : HomeModule {
    override val type: String = "ai_advice"

    /** 模块随 App 图存在，缓存也跟着保留：同一天切回学习页不再请求。 */
    private val cache = AdviceCache()

    @Composable
    override fun Content(config: JsonObject, nav: Navigator) {
        val model = remember(ai, repos, clock, online) {
            AdviceModel(ai, repos.learning, repos.settings, clock, online, cache)
        }
        LaunchedEffect(model) { model.observe() }
        val state by model.state.collectAsState()
        AdviceCard(
            state = state,
            onAction = { action -> nav.go(action.route) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
