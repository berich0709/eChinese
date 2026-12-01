package com.echinese.feature.practice.studyroom

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.shelf.BookCover
import com.echinese.core.designsystem.components.shelf.DeskCard
import com.echinese.core.designsystem.components.shelf.ShelfRow
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.studyroom.ShelfKind

/**
 * 书房首页（产品设计 v1，docs/sop/19 第 05 节左图）：页头「书房」+ 书桌（只推荐一件事）+
 * 三层书架（积累 / 资料 / 训练，每层最多 3 本，多的进「全部」——本卡同页展开）。
 *
 * 整页只读 [StudyRoomUiState]，点击只回调：点书交给壳层打开 [com.echinese.core.model.route.Route.BookRoute]，
 * 点书桌按钮按 [DeskTarget] 去复习 / 专项 / 书，点「全部」展开这一层。
 * 客户端没有注册书的层不出现（B-1 只有积累层的三本）。
 */
@Composable
internal fun StudyRoomScreen(
    state: StudyRoomUiState,
    onBook: (String) -> Unit,
    onDesk: (DeskTarget) -> Unit,
    onToggleShelf: (ShelfKind) -> Unit,
    onSearch: () -> Unit = {},
) {
    val t = LocalTokens.current
    Column(
        Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding(),
    ) {
        StudyRoomTopBar(onSearch = onSearch)
        if (!state.loaded) return@Column
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = t.spacing.page,
                end = t.spacing.page,
                top = t.spacing.xs,
                bottom = t.spacing.xl,
            ),
            verticalArrangement = Arrangement.spacedBy(t.spacing.lg),
        ) {
            val desk = state.desk
            if (desk != null) {
                item(key = DESK_KEY) { DeskSection(desk = desk, onDesk = onDesk) }
            }
            items(state.shelves, key = { shelf -> shelf.kind.name }) { shelf ->
                ShelfSectionRow(shelf = shelf, onBook = onBook, onToggleShelf = onToggleShelf)
            }
        }
    }
}

/** 页头：原型 .top 的「书房」（宋体 22dp 特粗）+ 右上搜索（打开资料层的词典书）。 */
@Composable
private fun StudyRoomTopBar(onSearch: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EText(
            text = s["studyroom.title"],
            modifier = Modifier.weight(1f),
            style = TitleStyle,
            color = t.colors.ink,
            maxLines = 1,
        )
        IconButton(
            icon = EIcons.Search,
            contentDescription = s["ds.search"],
            onClick = onSearch,
        )
    }
}

/** 书桌：一张卡片，只推荐一件事；「为什么推荐这个」是 AI 入口，本卡只显示入口文字。 */
@Composable
private fun DeskSection(desk: DeskUi, onDesk: (DeskTarget) -> Unit) {
    val s = LocalStrings.current
    val explain = LocalExplainLang.current
    val target = desk.target
    val title: String
    val reason: String
    when (target) {
        is DeskTarget.Review -> {
            title = s.format("studyroom.desk.review_title", target.count)
            reason = s["studyroom.desk.review_reason"]
        }

        is DeskTarget.Drills -> {
            val name = desk.qtypeName?.get(explain).orEmpty()
            title = name.ifBlank { s["studyroom.desk.drills_title"] }
            reason = if (name.isBlank()) {
                s["studyroom.desk.drills_generic_reason"]
            } else {
                s["studyroom.desk.drills_reason"]
            }
        }

        is DeskTarget.Book -> {
            title = s["studyroom.desk.words_title"]
            reason = s["studyroom.desk.words_reason"]
        }
    }
    DeskCard(
        kicker = s["studyroom.desk.kicker"],
        title = title,
        reason = reason,
        aiHint = s["studyroom.desk.ai"],
        actionLabel = s["studyroom.desk.start"],
        onAction = { onDesk(target) },
        onAiHint = null,
    )
}

/** 一层书架：标题行（有超过 3 本时才给「全部 n」）+ 最多一行三本书 + 书架横板。 */
@Composable
private fun ShelfSectionRow(
    shelf: ShelfUi,
    onBook: (String) -> Unit,
    onToggleShelf: (ShelfKind) -> Unit,
) {
    val s = LocalStrings.current
    val lang = s.lang
    val moreLabel = when {
        !shelf.canExpand -> null
        shelf.expanded -> s["studyroom.shelf.collapse"]
        else -> s.format("studyroom.shelf.more", shelf.books.size)
    }
    ShelfRow(
        title = s[shelfTitleKey(shelf.kind)],
        moreLabel = moreLabel,
        onMore = if (shelf.canExpand) ({ onToggleShelf(shelf.kind) }) else null,
        books = shelf.visible.map { card ->
            {
                BookCover(
                    title = card.title[lang],
                    caption = card.caption,
                    tone = card.tone,
                    progress = card.progress,
                    bookmark = card.bookmark,
                    onClick = { onBook(card.id) },
                )
            }
        },
    )
}

/** 楼层标题的文案键（书架层的顺序与命名固定：积累 / 资料 / 训练）。 */
internal fun shelfTitleKey(kind: ShelfKind): String = when (kind) {
    ShelfKind.Accumulate -> "studyroom.shelf.accumulate"
    ShelfKind.Reference -> "studyroom.shelf.reference"
    ShelfKind.Training -> "studyroom.shelf.training"
}

/** 书桌在 LazyColumn 里的 key（不会和书 id 冲突）。 */
private const val DESK_KEY = "desk"

/** 页头标题：原型 .top .t 的 22px 特粗宋体。 */
private val TitleStyle = TextStyles.SerifDisplay.copy(fontSize = 22.sp, lineHeight = 28.sp)
