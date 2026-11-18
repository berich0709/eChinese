package com.echinese.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.content.Lesson
import com.echinese.engine.lesson.LessonHost
import com.echinese.engine.lesson.LessonSession
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.ui.LessonScreen

/**
 * 应用根界面。M0 阶段直接打开演示课时（u3l3，覆盖 12 类题型），用来验证「后端下发课时 → 插件播放 → 判分 → 事件」整条链路。
 * 导航宿主（H-01）完成后，这里换成 Tab 与路由。
 */
@Composable
fun App(graph: AppGraph) {
    val settings by graph.repos.settings.settings.collectAsState()
    ETheme(tokens = Skins.byId(settings.skinId), strings = Strings(settings.uiLang, Plugins.strings)) {
        var round by remember { mutableIntStateOf(0) }
        var finished by remember { mutableStateOf<LessonState?>(null) }
        val lesson by produceState<Lesson?>(null, round) { value = graph.repos.courses.lesson("ls-u3l3") }
        val done = finished
        val current = lesson
        when {
            done != null -> DemoDone(done) { finished = null; round++ }
            current != null -> DemoLesson(graph, current, round, settings.explainLang, settings.pinyinDisplay) { finished = it }
            else -> Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg))
        }
    }
}

@Composable
private fun DemoLesson(graph: AppGraph, lesson: Lesson, round: Int, explainLang: String, pinyin: String, onFinished: (LessonState) -> Unit) {
    val scope = rememberCoroutineScope()
    val session = remember(lesson, round) {
        LessonSession(lesson, graph.catalog, graph.scoring, graph.repos.learning, graph.platform.clock, scope, pending = graph.pendingScores)
    }
    val host = remember(session) {
        LessonHost(session, graph.catalog, graph.repos.dictionary, explainLang, com.echinese.core.designsystem.motion.MotionLevel.Full,
            graph.platform.audio, graph.platform.recorder, pinyin)
    }
    LessonScreen(session, graph.catalog, host, onClose = { onFinished(session.state.value) }, onFinished = onFinished)
}

/** 临时完成页（E-07 会做正式的完成页）。 */
@Composable
private fun DemoDone(state: LessonState, onRestart: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(LocalTokens.current.colors.bg).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EText("★".repeat(state.stars), style = TextStyles.HanziL, color = LocalTokens.current.colors.gold)
        EText("${state.correct} / ${state.answered} · XP ${state.xp}", style = TextStyles.H1)
        PrimaryButton(com.echinese.core.designsystem.i18n.str("ds.continue"), onClick = onRestart)
    }
}
