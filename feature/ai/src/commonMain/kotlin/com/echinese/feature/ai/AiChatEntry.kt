package com.echinese.feature.ai

import com.echinese.feature.ai.scenario.ScenarioChat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.AiService
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlinx.coroutines.flow.StateFlow
import kotlin.reflect.KClass

/**
 * AI 老师对话页（[Route.AiChatRoute]）：自由问答 `free`、情景对话 `scenario/<id>`、课时讲解追问共用。
 * 顶栏在情景对话时显示情景标题与双方角色（目标清单由 AI-03 扩展）。
 *
 * 讲解语言取设置里的 explainLang（AI 回复的语言），界面文案取 LocalStrings（界面语言）。
 */
class AiChatEntry(
    private val repos: Repositories,
    private val ai: AiService,
    private val online: StateFlow<Boolean>,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.AiChatRoute::class
    override val fullScreen = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val chat = route as? Route.AiChatRoute ?: return
        val scope = rememberCoroutineScope()
        val settings by repos.settings.settings.collectAsState()
        val courseId = rememberCurrentCourseId(repos)
        val scenarios = rememberScenarios(ai, courseId)
        val scenario = remember(scenarios, chat.scenarioId) {
            chat.scenarioId?.let { id -> scenarios.firstOrNull { it.id == id } }
        }
        // 情景对话（AI-03）：角色、目标清单、提示句、完成卡；不创建自由问答的 model
        if (scenario != null) {
            ScenarioChat(
                scenario = scenario,
                ai = ai,
                online = online,
                lang = settings.explainLang,
                courseId = courseId,
                onBack = { nav.back() },
            )
            return
        }
        val model = remember(ai, scope, chat.thread, chat.scenarioId, settings.explainLang, courseId) {
            AiChatModel(
                ai = ai,
                online = online,
                scope = scope,
                threadId = chat.thread,
                scenarioId = chat.scenarioId,
                lang = settings.explainLang,
                courseId = courseId,
            )
        }
        val state by model.state.collectAsState()
        AiChatScreen(
            state = state,
            onSend = { text -> model.send(text) },
            onBack = { nav.back() },
            scenario = scenario,
            autoFocus = chat.scenarioId == null,
        )
    }
}
