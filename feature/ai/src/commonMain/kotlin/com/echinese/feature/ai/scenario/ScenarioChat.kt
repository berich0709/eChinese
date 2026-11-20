package com.echinese.feature.ai.scenario

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.echinese.core.data.api.AiService
import com.echinese.core.model.LangCode
import com.echinese.core.model.ai.AiScenario
import kotlinx.coroutines.flow.StateFlow

/**
 * 情景对话页的接入点：给定单元话题和 AI 角色，进入角色扮演。
 *
 * AI 老师对话页（AI-02 的 `AiChatEntry`）在 `Route.AiChatRoute.scenarioId` 不为空时，
 * 用已加载的 [AiScenario] 调这个 composable 替代自由问答界面即可；线程 id 固定为
 * `scenario/<scenarioId>`，与 AI 老师 Tab 的「最近对话」、AI-01 的脚本一致。
 *
 * @param lang 讲解语言（设置里的 explainLang），决定 Mock 回复用哪种语言；界面文案跟随 [com.echinese.core.designsystem.i18n.LocalStrings]
 * @param courseId 当前课程，作为 [com.echinese.core.model.ai.AiContext.courseId] 下发
 * @param onBack 「回到 AI 老师」/返回
 */
@Composable
fun ScenarioChat(
    scenario: AiScenario,
    ai: AiService,
    online: StateFlow<Boolean>,
    lang: LangCode,
    courseId: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val model = remember(scenario, ai, online, scope, lang, courseId) {
        ScenarioModel(
            scenario = scenario,
            ai = ai,
            online = online,
            scope = scope,
            lang = lang,
            courseId = courseId,
        )
    }
    val state by model.state.collectAsState()
    ScenarioScreen(
        state = state,
        onSend = { text -> model.send(text) },
        onRestart = { model.restart() },
        onBack = onBack,
        modifier = modifier,
    )
}
