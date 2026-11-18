package com.echinese.feature.exam.run

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.engine.exam.runtime.ExamRuntime
import com.echinese.feature.exam.PAPER_MODE_PRACTICE
import com.echinese.feature.exam.result.ExamResultScreen
import com.echinese.feature.exam.result.ResultRecorder
import com.echinese.feature.exam.sheet.AnswerSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlin.reflect.KClass

/**
 * 考试作答页宿主（[Route.PaperRoute]）：按 paperId 取试卷、按 mode 决定练习 / 考试模式，
 * 打开 [ExamRuntime] 的会话并驱动每秒 `tick`。系统返回键由 [InterceptBack] 交给本页，
 * 与左上角关闭、底部 / 答题卡的交卷一起弹确认（逻辑在 [ConfirmLogic.kt]）；确认后退出直接 nav.back()。
 * 计时到点由引擎自动交卷，不经过这里的确认。交卷后 [session.result] 不为空时在同一路由内
 * 切换到 [ExamResultScreen]（成绩报告不另开路由），成绩回写只调用一次。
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
        var confirm by remember(session) { mutableStateOf<ConfirmSpec?>(null) }
        val state by session.state.collectAsState()
        val result by session.result.collectAsState()
        val recorder = remember(session, repos) { ResultRecorder(repos.papers) }
        LaunchedEffect(result) { result?.let { recorder.record(it) } }
        val answered = state.responses.keys
        InterceptBack(enabled = interceptBack(state.finished)) {
            // 确认面板已经打开时，返回键先关面板；否则弹退出确认。
            confirm = if (confirm != null) null else backConfirmation(state.finished, practice)
        }
        Box(Modifier.fillMaxSize()) {
            val examResult = result
            if (examResult != null) {
                ExamResultScreen(
                    result = examResult,
                    paper = loaded,
                    sheet = remember(examResult) { session.sheet() },
                    onBack = { nav.back() },
                )
            } else {
                ExamRunScreen(
                    session = session,
                    catalog = exams.catalog,
                    audio = exams.platform.audio,
                    recorder = exams.platform.recorder,
                    onClose = { confirm = backConfirmation(state.finished, practice) },
                    onOpenSheet = { sheetOpen = true },
                    onFinished = {},
                    onSubmitSection = {
                        confirm = sectionConfirmation(loaded, answered, state.position.section)
                    },
                    onSubmit = { confirm = submitConfirmation(loaded, answered) },
                )
                if (sheetOpen) {
                    AnswerSheet(
                        session = session,
                        onDismiss = { sheetOpen = false },
                        onSubmitSection = {
                            confirm = sectionConfirmation(loaded, answered, state.position.section)
                        },
                        onSubmit = { confirm = submitConfirmation(loaded, answered) },
                    )
                }
                confirm?.let { spec ->
                    ExamConfirmSheet(
                        spec = spec,
                        onDismiss = { confirm = null },
                        onConfirm = {
                            confirm = null
                            sheetOpen = false
                            when (spec.kind) {
                                ConfirmKind.Exit -> nav.back()
                                ConfirmKind.SubmitSection -> session.submitSection()
                                ConfirmKind.Submit -> session.submit()
                            }
                        },
                    )
                }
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
