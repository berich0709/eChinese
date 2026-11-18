package com.echinese.feature.exam.run

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.engine.exam.runtime.ExamRuntime
import com.echinese.feature.exam.PAPER_MODE_PRACTICE
import com.echinese.feature.exam.sheet.AnswerSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlin.reflect.KClass

/**
 * 考试作答页宿主（[Route.PaperRoute]）：按 paperId 取试卷、按 mode 决定练习 / 考试模式，
 * 打开 [ExamRuntime] 的会话并驱动每秒 `tick`。关闭、交卷都先直接回上一页（返回拦截与交卷确认是 K-06，
 * 成绩报告是 K-07），答题卡面板是 K-05，本卡底部中间的「已答 / 总数」只预留回调。
 */
class ExamEntry(
    private val repos: Repositories,
    private val exams: ExamRuntime,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.PaperRoute::class
    override val fullScreen = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val paperRoute = route as Route.PaperRoute
        val scope = rememberCoroutineScope()
        val paper by produceState<Paper?>(initialValue = null, paperRoute.paperId) {
            value = loadPaper(repos, paperRoute.paperId)
        }
        val loaded = paper
        if (loaded == null) {
            Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg))
            return
        }
        val practice = paperRoute.mode == PAPER_MODE_PRACTICE
        val session = remember(loaded, practice, exams, scope) { exams.open(loaded, practice, scope) }
        LaunchedEffect(session) {
            while (!session.state.value.finished) {
                delay(1000)
                session.tick()
            }
        }
        var sheetOpen by remember(session) { mutableStateOf(false) }
        Box(Modifier.fillMaxSize()) {
            ExamRunScreen(
                session = session,
                catalog = exams.catalog,
                audio = exams.platform.audio,
                recorder = exams.platform.recorder,
                onClose = { nav.back() },
                onOpenSheet = { sheetOpen = true },
                onFinished = { nav.back() },
            )
            if (sheetOpen) {
                AnswerSheet(session = session, onDismiss = { sheetOpen = false })
            }
        }
    }
}

/** 取试卷；失败时返回 null，页面显示空背景而不是崩溃。 */
internal suspend fun loadPaper(repos: Repositories, paperId: String): Paper? = try {
    repos.papers.paper(paperId)
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
