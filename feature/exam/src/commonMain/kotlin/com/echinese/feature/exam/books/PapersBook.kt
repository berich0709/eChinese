package com.echinese.feature.exam.books

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.shelf.BookPageUi
import com.echinese.core.designsystem.components.shelf.BookRowUi
import com.echinese.core.designsystem.components.shelf.BookTemplate
import com.echinese.core.designsystem.components.overlay.Toast
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.BookStatus
import com.echinese.core.designsystem.slot.BookType
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.studyroom.BookSpec
import com.echinese.feature.exam.prep.MockPaperUi
import com.echinese.feature.exam.prep.PAPER_KIND_MOCK
import com.echinese.feature.exam.prep.PrepGoalGuide
import com.echinese.feature.exam.prep.formatScore
import com.echinese.feature.exam.prep.loadOrNull
import com.echinese.feature.exam.prep.mockRows
import com.echinese.feature.exam.prep.showReport
import com.echinese.feature.exam.run.PAPER_MODE_EXAM
import com.echinese.feature.exam.run.PaperModeSheet
import com.echinese.feature.exam.run.paperModeOf
import com.echinese.feature.exam.run.paperRoute
import com.echinese.feature.exam.run.syncPendingPaperResults
import kotlinx.coroutines.flow.first

/*
 * 书房训练层的第二本书「模考」（BookSpec.type = papers，B-3）。
 *
 * 数据与旧的备考首页（P20）一致：repos.courses.papers(level, mock) 给每套试卷与最近成绩，
 * repos.study.scoreEstimate() 给预计分数（从书名头的「预计 n / 300 ›」进 ScoreRoute）。
 * 每行一套卷：做过显示「上次 138 分 · 85 分钟」并带「报告」入口；没做过显示题数与时长。
 */

/** 模考书的不可变状态；[goalMissing] 时整页一张设定目标的引导卡。 */
internal data class PapersBookUiState(
    val loaded: Boolean = false,
    val goalMissing: Boolean = false,
    val level: Int = 0,
    val estimate: ScoreEstimate? = null,
    val papers: List<MockPaperUi> = emptyList(),
    /** 后端正式考试（未登录 / 未部署 / 离线时为空列表，静默降级只展示本地演示卷）。 */
    val onlineExams: List<OnlineExamRowUi> = emptyList(),
    /** 打开本页时补写成功的待提交成绩条数（>0 时提示一次）。 */
    val pendingSynced: Int = 0,
)

/** 读取模考书需要的数据：目标级别决定试卷，预计分数取当前值；已登录时并行拉后端正式考试。 */
internal class PapersBookModel(private val repos: Repositories) {
    suspend fun load(): PapersBookUiState {
        // RB-5（P0-5）：打开备考页先补写上次交卷失败的待提交成绩，成功后从待提交里删掉。
        val synced = syncPendingPaperResults(repos)
        val online = loadOnlineExamRows(repos.examApi, repos.account.session.value)
        val level = repos.study.goal().value?.level
            ?: return PapersBookUiState(loaded = true, goalMissing = true, onlineExams = online, pendingSynced = synced)
        val papers = loadOrNull { repos.courses.papers(level, PAPER_KIND_MOCK) }.orEmpty()
        val estimate = loadOrNull { repos.study.scoreEstimate().first() }
        return PapersBookUiState(
            loaded = true,
            level = level,
            estimate = estimate,
            papers = mockRows(papers),
            onlineExams = online,
            pendingSynced = synced,
        )
    }
}

/** 封面 / 书名头的说明：做过就写「n 套 · 最高 m」，一套都没做时写「n 套 · 还没考过」。 */
internal fun papersCaption(papers: List<MockPaperUi>, strings: Strings): String {
    val best = papers.mapNotNull { it.lastScore }.maxOrNull()
    return if (best == null) {
        strings.format("exam.books.papers.caption_empty", papers.size)
    } else {
        strings.format("exam.books.papers.caption", papers.size, formatScore(best))
    }
}

/** 一行试卷的说明：做过「上次 138 分 · 85 分钟」，没做过「70 题 · 约 85 分钟」。 */
internal fun paperRowMeta(paper: MockPaperUi, strings: Strings): String {
    val minutes = minutesOf(paper.durationSec)
    val score = paper.lastScore
    return when {
        score != null && minutes != null -> strings.format("exam.books.papers.row_last", formatScore(score), minutes)
        score != null -> strings.format("exam.prep.mock_last_short", formatScore(score))
        minutes != null -> strings.format("exam.prep.mock_meta", paper.questionCount, minutes)
        else -> strings.format("exam.prep.mock_meta_questions", paper.questionCount)
    }
}

/** 书名头的预计分数行：「预计 142 / 300」；没有估算时只写「预计分数」。 */
internal fun papersScoreText(estimate: ScoreEstimate?, strings: Strings): String =
    if (estimate == null) {
        strings["exam.books.papers.score_empty"]
    } else {
        strings.format("exam.books.papers.score", formatScore(estimate.total), formatScore(estimate.totalMax))
    }

/** 把模考书的状态拼成书的统一模板（纯函数，单测直接调用）。 */
internal fun papersBookPage(book: BookSpec, state: PapersBookUiState, strings: Strings): BookPageUi {
    val title = bookTitle(book, strings)
    return BookPageUi(
        title = title,
        coverTitle = strings["exam.books.papers.cover_title"],
        coverTone = bookCoverTone(book.tone),
        caption = if (!state.loaded || state.goalMissing) "" else papersCaption(state.papers, strings),
        progress = null,
        rows = state.papers.map { paper -> paperRow(paper, strings) },
        emptyText = if (!state.loaded || state.goalMissing) "" else strings["exam.books.papers.empty"],
        practiceText = "",
        practiceEnabled = false,
    )
}

/** 一套试卷 → 一行：试卷名当标题，做过才有「报告」动作。 */
private fun paperRow(paper: MockPaperUi, strings: Strings): BookRowUi = BookRowUi(
    id = paper.id,
    hanzi = paper.title[strings.lang].ifBlank { paper.id },
    meta = paperRowMeta(paper, strings),
    wide = true,
    action = if (showReport(paper)) strings["exam.prep.mock_report"] else null,
)

/**
 * 模考书的页面：书的统一模板 + 书名头下的预计分数入口；点行先选模式（练习 / 正式），行尾「报告」看成绩。
 */
@Composable
internal fun PapersBookPage(book: BookSpec, state: PapersBookUiState, nav: Navigator) {
    val s = LocalStrings.current
    // 点开的试卷 id；非 null 时显示模式选择面板。
    var pickingPaperId by remember(book.id) { mutableStateOf<String?>(null) }
    var showPendingToast by remember(state.pendingSynced) { mutableStateOf(state.pendingSynced > 0) }
    val guide: (@Composable () -> Unit)? = if (state.goalMissing) {
        { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { PrepGoalGuide(Modifier, nav) } }
    } else {
        null
    }
    val scoreEntry: (@Composable () -> Unit)? = if (state.loaded && (!state.goalMissing || state.onlineExams.isNotEmpty())) {
        {
            Column(Modifier.fillMaxWidth()) {
                if (!state.goalMissing) {
                    ScoreEntryRow(text = papersScoreText(state.estimate, s), onClick = { nav.go(Route.ScoreRoute) })
                }
                if (state.onlineExams.isNotEmpty()) {
                    PapersOnlineSection(
                        exams = state.onlineExams,
                        onOpenExam = { examId, attemptId -> nav.go(Route.OnlineExamRoute(examId, attemptId)) },
                        onRequireLogin = { nav.go(Route.LoginRoute("exam")) },
                    )
                }
            }
        }
    } else {
        null
    }
    Box(Modifier.fillMaxSize()) {
        BookTemplate(
            page = papersBookPage(book, state, s),
            backLabel = s["exam.books.back"],
            onBack = nav::back,
            onPractice = {},
            onRow = { paperId -> pickingPaperId = paperId },
            headerExtra = scoreEntry,
            body = guide,
            showPractice = false,
            onRowAction = { paperId -> nav.go(Route.PaperReportRoute(paperId)) },
        )
        val pickedId = pickingPaperId
        if (pickedId != null) {
            val paperTitle = state.papers.firstOrNull { it.id == pickedId }?.title?.get(s.lang).orEmpty()
            PaperModeSheet(
                paperTitle = paperTitle,
                onPick = { mode ->
                    pickingPaperId = null
                    if (paperModeOf(mode) == PAPER_MODE_EXAM) {
                        nav.go(Route.ExamPrepRoute(pickedId, PAPER_MODE_EXAM))
                    } else {
                        nav.go(paperRoute(pickedId, mode))
                    }
                },
                onDismiss = { pickingPaperId = null },
            )
        }
        if (showPendingToast) {
            Toast(
                message = s["exam.result.pending_saved"],
                visible = true,
                onDismiss = { showPendingToast = false },
            )
        }
    }
}

/** 书名头下的「预计 142 / 300 ›」一行：整行可点，右侧一个单色箭头。 */
@Composable
private fun ScoreEntryRow(text: String, onClick: () -> Unit) {
    val t = LocalTokens.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = t.spacing.page, vertical = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        EText(
            text = text,
            modifier = Modifier.weight(1f),
            style = TextStyles.Small,
            color = t.colors.ink,
            maxLines = 1,
        )
        EIcon(EIcons.ChevR, t.colors.muted, size = 16.dp)
    }
}

/** 训练层的「模考」插件：封面写「n 套 · 最高 m」，点开的页面由 [PapersBookPage] 画。 */
class PapersBook(private val repos: Repositories) : BookType {
    override val type = PAPERS_BOOK_TYPE

    override suspend fun status(book: BookSpec): BookStatus {
        val s = booksStrings(repos)
        val level = repos.study.goal().value?.level
        val papers = if (level == null) {
            emptyList()
        } else {
            mockRows(loadOrNull { repos.courses.papers(level, PAPER_KIND_MOCK) }.orEmpty())
        }
        return BookStatus(caption = papersCaption(papers, s))
    }

    @Composable
    override fun Content(book: BookSpec, nav: Navigator) {
        val session by repos.account.session.collectAsState()
        val model = remember(repos, book.id) { PapersBookModel(repos) }
        val state by produceState(
            initialValue = PapersBookUiState(),
            key1 = model,
            key2 = session?.userId,
            key3 = session?.guest,
        ) {
            value = model.load()
        }
        PapersBookPage(book = book, state = state, nav = nav)
    }
}

/** 试卷时长（秒）→ 分钟，向上取整；缺失或非正数时为 null。 */
private fun minutesOf(durationSec: Int?): Int? = durationSec?.takeIf { it > 0 }?.let { (it + 59) / 60 }
