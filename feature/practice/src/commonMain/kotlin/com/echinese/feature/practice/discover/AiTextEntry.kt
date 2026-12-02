package com.echinese.feature.practice.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.AiService
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.AudioPlayer
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * AI 课文（[Route.AiTextRoute]，docs/sop/19 第 06 节第 3 张图）。
 *
 * 进入时按目标和讲解语言生成一篇：标签、宋体正文、新词金线、点句看拼音和翻译、朗读 / 逐句跟读 /
 * 显示拼音、读后单选与结果；右上角「换一篇」重新生成。离线或 AI 不可用时显示联网提示与精选课文入口。
 *
 * 只依赖 [Repositories] 的 study / syllabus 与 [AiService]、[AudioPlayer]；状态由 [AiTextModel] 汇总，
 * 本类只订阅、处理返回与各按钮。全屏页，不显示底部 Tab 栏。
 *
 * 注：[Route.AiTextRoute.textId] 的约定是「打开已保存的那篇」，但当前没有保存课文的仓库 / 契约，
 * 本卡不处理这个字段；探索页进入时也不带 id，每次进入按目标与学过的词生成一篇。
 */
class AiTextEntry(
    private val ai: AiService,
    private val repos: Repositories,
    private val audio: AudioPlayer,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.AiTextRoute::class
    override val fullScreen: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        if (route !is Route.AiTextRoute) return
        val model = remember(ai, repos, audio) {
            AiTextModel(
                ai = ai,
                study = repos.study,
                syllabus = repos.syllabus,
                goal = repos.study.goal(),
                settings = repos.settings.settings,
                audio = audio,
            )
        }
        val state by model.state.collectAsState()
        val scope = rememberCoroutineScope()
        LaunchedEffect(model) {
            model.load()
            model.observeAudio()
        }
        // 离开页面时停掉这一页的朗读，避免 TTS 在别的页面继续说话。
        DisposableEffect(model) {
            onDispose { audio.stop() }
        }
        AiTextScreen(
            state = state,
            onBack = { nav.back() },
            onSwap = { scope.launch { model.swap() } },
            onUseFeatured = model::useFeatured,
            onStartQuiz = model::startQuiz,
            onTogglePinyin = model::togglePinyin,
            onToggleFollow = model::toggleFollow,
            onPlayAll = model::playAll,
            onSentenceClick = model::toggleSentence,
            onSelectAnswer = model::selectAnswer,
            onNextQuestion = model::nextQuestion,
            onBackToReading = model::backToReading,
            dictionary = repos.lookup,
            onFavorite = { pointId -> repos.study.setFavorite(pointId, true) },
        )
    }
}
