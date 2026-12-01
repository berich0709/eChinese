package com.echinese.feature.exam.books

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.shelf.BookPageUi
import com.echinese.core.designsystem.components.shelf.BookRowUi
import com.echinese.core.designsystem.components.shelf.BookTabUi
import com.echinese.core.designsystem.components.shelf.BookTemplate
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.slot.BookStatus
import com.echinese.core.designsystem.slot.BookType
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.studyroom.BookSpec
import com.echinese.feature.exam.prep.DrillPartUi
import com.echinese.feature.exam.prep.DrillQtypeUi
import com.echinese.feature.exam.prep.DrillsModel
import com.echinese.feature.exam.prep.DrillsUiState
import com.echinese.feature.exam.prep.PART_ORDER
import com.echinese.feature.exam.prep.PrepGoalGuide
import com.echinese.feature.exam.prep.drillPlayId
import com.echinese.feature.exam.prep.drillQtypeMeta
import com.echinese.feature.exam.prep.drillWholePlayId
import com.echinese.feature.exam.prep.partLabel

/*
 * 书房训练层的第一本书「题型专项」（BookSpec.type = drills，B-3）。
 *
 * 数据与旧的分项练习页（P22）同一套：DrillsModel 汇总考纲题型、分项卷里的题、预计分数里的正确率，
 * 这里只按部分（听 / 读 / 写）切成章节，把题型名、正确率和「最弱」标记摆进书的统一模板。
 * 练法沿用 DrillsScreen：点题型 → LessonRoute(courseId, PlayIds.NODE, drillPlayId(...))；
 * 底部「练这些 · n」→ 当前部分的整套练习（drillWholePlayId）。
 */

/** 题型专项书的不可变状态；[goalMissing] 时整页一张设定目标的引导卡。 */
internal data class DrillsBookUiState(
    val loaded: Boolean = false,
    val goalMissing: Boolean = false,
    val level: Int = 0,
    val drills: DrillsUiState = DrillsUiState(),
)

/** 读取题型专项书需要的数据：目标级别决定考纲题型（与旧备考首页一致）。 */
internal class DrillsBookModel(private val repos: Repositories) {
    suspend fun load(): DrillsBookUiState {
        val level = repos.study.goal().value?.level
            ?: return DrillsBookUiState(loaded = true, goalMissing = true)
        return DrillsBookUiState(
            loaded = true,
            level = level,
            drills = DrillsModel(repos).load(level),
        )
    }
}

/** 当前的章节（[selectedTab] 为 null 或不存在时取第一部分，默认听）。 */
internal fun drillsBookPart(state: DrillsBookUiState, selectedTab: String?): DrillPartUi? =
    state.drills.parts.firstOrNull { it.part == selectedTab } ?: state.drills.parts.firstOrNull()

/**
 * 把训练书的状态拼成书的统一模板（纯函数，单测直接调用）。
 * 章节 = 听 / 读 / 写；每行一个题型（题型名、可练题数 · 正确率、「最弱」小字与朱红点）；
 * 底部按钮对当前部分可练的题计数。
 */
internal fun drillsBookPage(
    book: BookSpec,
    state: DrillsBookUiState,
    selectedTab: String?,
    strings: Strings,
): BookPageUi {
    val title = bookTitle(book, strings)
    val selected = drillsBookPart(state, selectedTab)
    val qtypeCount = state.drills.parts.sumOf { it.qtypes.size }
    return BookPageUi(
        title = title,
        coverTitle = strings["exam.books.drills.cover_title"],
        coverTone = bookCoverTone(book.tone),
        caption = if (!state.loaded || state.goalMissing) {
            ""
        } else {
            strings.format("exam.books.drills.caption", state.level, qtypeCount)
        },
        progress = null,
        tabs = state.drills.parts.map { part ->
            BookTabUi(
                id = part.part,
                label = partLabel(part.part, strings),
                selected = part.part == selected?.part,
            )
        },
        rows = selected?.qtypes?.map { qtype -> qtypeRow(qtype, strings) }.orEmpty(),
        emptyText = if (!state.loaded || state.goalMissing) "" else strings["exam.books.drills.empty"],
        practiceText = strings.format("exam.books.practice", selected?.questionCount ?: 0),
        practiceEnabled = (selected?.questionCount ?: 0) > 0,
    )
}

/** 一个题型 → 一行：题型名当标题、题数与正确率当说明，最弱题型的说明用朱红色「最弱」。 */
private fun qtypeRow(qtype: DrillQtypeUi, strings: Strings): BookRowUi = BookRowUi(
    id = qtype.qtypeId,
    hanzi = qtype.name[strings.lang].ifBlank { qtype.qtypeId },
    meta = drillQtypeMeta(qtype, strings),
    note = if (qtype.weakest) strings["exam.prep.drill_weakest"] else null,
    mastery = (qtype.ratePercent ?: 0) / 100f,
    weak = qtype.weakest,
    wide = true,
)

/** 题型专项书的页面：书的统一模板 + 章节切换；点题型 / 底部按钮都走现有的课时播放路径。 */
@Composable
internal fun DrillsBookPage(book: BookSpec, state: DrillsBookUiState, nav: Navigator) {
    val s = LocalStrings.current
    var selectedTab by remember(book.id) { mutableStateOf<String?>(null) }
    val part = drillsBookPart(state, selectedTab)
    val guide: (@Composable () -> Unit)? = if (state.goalMissing) {
        { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { PrepGoalGuide(Modifier, nav) } }
    } else {
        null
    }
    BookTemplate(
        page = drillsBookPage(book, state, selectedTab, s),
        backLabel = s["exam.books.back"],
        onBack = nav::back,
        onPractice = {
            val playId = part?.let { drillWholePlayId(state.drills.courseId, it) }
            if (playId != null) nav.go(Route.LessonRoute(state.drills.courseId, PlayIds.NODE, playId))
        },
        onRow = { id ->
            val qtype = part?.qtypes?.firstOrNull { it.qtypeId == id }
            val playId = qtype?.let { drillPlayId(state.drills.courseId, it) }
            if (playId != null) nav.go(Route.LessonRoute(state.drills.courseId, PlayIds.NODE, playId))
        },
        onTab = { selectedTab = it },
        body = guide,
        showPractice = !state.goalMissing,
    )
}

/** 训练层的「题型专项」插件：书架封面写听 / 读 / 写，点开的页面由 [DrillsBookPage] 画。 */
class DrillsBook(private val repos: Repositories) : BookType {
    override val type = DRILLS_BOOK_TYPE

    override suspend fun status(book: BookSpec): BookStatus {
        val s = booksStrings(repos)
        val caption = PART_ORDER.map { partLabel(it, s) }.joinToString(s["exam.prep.separator"])
        return BookStatus(caption = caption)
    }

    @Composable
    override fun Content(book: BookSpec, nav: Navigator) {
        val model = remember(repos, book.id) { DrillsBookModel(repos) }
        val state by produceState(initialValue = DrillsBookUiState(), key1 = model, key2 = book.id) {
            value = model.load()
        }
        DrillsBookPage(book = book, state = state, nav = nav)
    }
}
