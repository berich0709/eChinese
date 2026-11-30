package com.echinese.feature.practice.studyroom

import com.echinese.core.data.api.Repositories
import com.echinese.core.data.study.ReviewItemSource
import com.echinese.core.designsystem.components.shelf.CoverTone
import com.echinese.core.designsystem.slot.BookType
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.studyroom.BookSpec
import com.echinese.core.model.studyroom.ShelfKind
import com.echinese.core.model.studyroom.StudyRoomConfig
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.update

/*
 * 书房首页（书桌 + 三层书架）的状态与数据。
 *
 * 数据只来自 Repositories：studyRoom.config() 提供书架（按目的和级别过滤后 booksFor），
 * 每本书的封面说明由它自己的 BookType.status() 取；书桌推荐用 reviewItems（到期 / 错题的题数）、
 * study.goal()（学习目的与级别）、study.scoreEstimate()（题型正确率，找最弱题型）。
 *
 * 一层书架最多 3 本，超出的进「全部」——本卡「全部」是同页展开（[StudyRoomModel.toggleShelf]）。
 * 界面只读 [StudyRoomUiState]，不在组合函数里取数。
 */

/** 同步显示的一层书架：[visible] 是当前要画的 3 本（展开时全部），[canExpand] 表示有「全部」可点。 */
internal data class ShelfUi(
    val kind: ShelfKind,
    val books: List<BookCardUi>,
    val expanded: Boolean = false,
) {
    val visible: List<BookCardUi> get() = if (expanded) books else books.take(BOOKS_PER_SHELF)

    /** 超过一行才有「全部」；展开后变成「收起」。 */
    val canExpand: Boolean get() = books.size > BOOKS_PER_SHELF
}

/** 书架上的一本书：书名是内容（LocalizedText），封面说明由 BookType.status 拼好。 */
internal data class BookCardUi(
    val id: String,
    val title: LocalizedText,
    val tone: CoverTone,
    val caption: String? = null,
    val progress: Float? = null,
    val bookmark: Boolean = false,
)

/** 书桌：推荐去哪儿 + 最弱题型的名字（内容，没有预计分数时为 null，界面用兜底标题）。 */
internal data class DeskUi(
    val target: DeskTarget,
    val qtypeName: LocalizedText? = null,
)

/** 书房首页的不可变状态；[loaded] 为 false 时只显示页头，不渲染假数字。 */
internal data class StudyRoomUiState(
    val loaded: Boolean = false,
    val desk: DeskUi? = null,
    val shelves: List<ShelfUi> = emptyList(),
)

internal class StudyRoomModel(
    private val repos: Repositories,
    private val reviewItems: ReviewItemSource,
    private val books: List<BookType>,
) {
    /** 正在「全部」展开的层；同一时间只展开一层。 */
    private val expanded = MutableStateFlow<ShelfKind?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<StudyRoomUiState> = flow {
        emit(StudyRoomUiState())
        combine(repos.study.goal(), expanded) { goal, shelf -> goal to shelf }
            .mapLatest { (goal, shelf) -> build(goal, shelf) }
            .distinctUntilChanged()
            .collect { emit(it) }
    }

    /** 点「全部 / 收起」：同一层再点一次收起，点别的层换展开目标。 */
    fun toggleShelf(kind: ShelfKind) {
        expanded.update { current -> if (current == kind) null else kind }
    }

    private suspend fun build(goal: Goal?, expandedShelf: ShelfKind?): StudyRoomUiState {
        val purpose = goal?.let { Purpose.primary(it.purposes) } ?: Purpose.EXAM
        val level = goal?.level ?: studyLevel(repos)
        val config = loadStudyRoomOrNull { repos.studyRoom.config() } ?: StudyRoomConfig.DEFAULT
        val specs = config.booksFor(purpose, level)
        val typeOf = books.associateBy { it.type }
        val shelves = shelfSections(specs, typeOf.keys).map { section ->
            ShelfUi(
                kind = section.kind,
                books = section.books.map { spec -> cardOf(spec, typeOf) },
                expanded = expandedShelf == section.kind,
            )
        }
        val due = loadStudyRoomOrNull { reviewItems.itemIds(REVIEW_SOURCE_DUE) }.orEmpty()
        val wrong = loadStudyRoomOrNull { reviewItems.itemIds(REVIEW_SOURCE_WRONG) }.orEmpty()
        val reviewCount = (due + wrong).distinct().size
        val target = deskTarget(reviewCount, purpose, level)
        return StudyRoomUiState(
            loaded = true,
            desk = DeskUi(
                target = target,
                qtypeName = if (target is DeskTarget.Drills) weakestQtypeName(level) else null,
            ),
            shelves = shelves,
        )
    }

    /** 一本书的封面：status 失败按无状态显示（不阻塞整层书架）。 */
    private suspend fun cardOf(spec: BookSpec, typeOf: Map<String, BookType>): BookCardUi {
        val type = typeOf[spec.type]
        val status = type?.let { loadStudyRoomOrNull { it.status(spec) } }
        return BookCardUi(
            id = spec.id,
            title = spec.title,
            tone = coverTone(spec.tone),
            caption = status?.caption,
            progress = status?.progress,
            bookmark = status?.bookmark == true,
        )
    }

    /** 最弱的题型：预计分数里正确率最低的一项，用考纲里的题型名显示；取不到时为 null。 */
    private suspend fun weakestQtypeName(level: Int): LocalizedText? {
        val estimate = loadStudyRoomOrNull { repos.study.scoreEstimate().first() } ?: return null
        val weakestId = estimate.qtypes.minByOrNull { it.rate }?.qtypeId ?: return null
        val types = loadStudyRoomOrNull { repos.syllabus.questionTypes(level) }.orEmpty()
        return types.firstOrNull { it.id == weakestId }?.name
    }
}

/** 复习题来源（与学习记录的回放同一口径）；feature:learn 的首页用同样的两个值。 */
internal const val REVIEW_SOURCE_DUE = "due"
internal const val REVIEW_SOURCE_WRONG = "wrong"
