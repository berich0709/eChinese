package com.echinese.feature.practice.studyroom

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.study.ReviewItemSource
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.BookType
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

/**
 * 书房 Tab（产品设计 v1，docs/sop/19 第 05 节；type = studyroom）：书桌 + 积累 / 资料 / 训练三层书架。
 *
 * 只依赖 [Repositories]、复习题源和注册进来的 [books]（BookType 插件）；数据由 [StudyRoomModel] 汇总，
 * 本类只订阅状态、处理导航。点书去 [Route.BookRoute]；书桌按 [DeskTarget] 去复习页 / 题型专项 / 生词本。
 *
 * 图标用 [EIcons.Book]：图标集里没有「书架」图标（原型 #i-study）。
 */
class StudyRoomTab(
    private val repos: Repositories,
    private val reviewItems: ReviewItemSource,
    internal val books: List<BookType>,
) : TabEntry {
    override val type = "studyroom"
    override val labelKey = "studyroom.tab"

    @Composable
    override fun Icon(selected: Boolean) {
        val colors = LocalTokens.current.colors
        EIcon(EIcons.Book, if (selected) colors.brand else colors.muted)
    }

    @Composable
    override fun Root(nav: Navigator) {
        val model = remember(repos, reviewItems, books) { StudyRoomModel(repos, reviewItems, books) }
        val state by model.state.collectAsState(StudyRoomUiState())
        StudyRoomScreen(
            state = state,
            onBook = { bookId -> nav.go(Route.BookRoute(bookId)) },
            onDesk = { target -> nav.go(target.route()) },
            onToggleShelf = model::toggleShelf,
            onSearch = { nav.go(Route.BookRoute(DICTIONARY_BOOK_ID)) },
            onNotifications = { nav.go(Route.NotificationsRoute) },
            onMicroReview = { nav.go(Route.MicroReviewRoute(REVIEW_SOURCE_DUE)) },
        )
    }
}

/** 书桌推荐 → 路由：复习进复习页（到期），专项进分项练习，书进统一的书页。 */
internal fun DeskTarget.route(): Route = when (this) {
    is DeskTarget.Review -> Route.ReviewRoute(source)
    is DeskTarget.Drills -> Route.DrillsRoute(level)
    is DeskTarget.Book -> Route.BookRoute(bookId)
}
