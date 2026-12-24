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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.CoverHeroCard
import com.echinese.core.designsystem.components.basic.CoverHeroTone
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.studyroom.ShelfKind

/**
 * 书房首页（Figma v6 统一瓷白视觉版）：
 * - 页头「书房」+ 副标题 + 搜索词典与通知铃铛；
 * - Style A 方案 1 书桌推荐 Hero 卡；
 * - 积累（2×2 瓷白资产卡 + 3 分钟微复习）→ 训练（16:9 Style A 水粉封面卡）→ 资料（2×2 瓷白书脊卡）。
 */
@Composable
internal fun StudyRoomScreen(
    state: StudyRoomUiState,
    onBook: (String) -> Unit,
    onDesk: (DeskTarget) -> Unit,
    onToggleShelf: (ShelfKind) -> Unit,
    onSearch: () -> Unit = {},
    onNotifications: () -> Unit = {},
    onMicroReview: () -> Unit = {},
) {
    val t = LocalTokens.current
    val orderedShelves = state.shelves.sortedBy { shelfDisplayOrder(it.kind) }
    Column(
        Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding(),
    ) {
        StudyRoomTopBar(onSearch = onSearch, onNotifications = onNotifications)
        if (!state.loaded) return@Column
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = t.spacing.page,
                end = t.spacing.page,
                top = t.spacing.xs,
                bottom = t.spacing.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val desk = state.desk
            if (desk != null) {
                item(key = DESK_KEY) { DeskSection(desk = desk, onDesk = onDesk) }
            }
            items(orderedShelves, key = { shelf -> shelf.kind.name }) { shelf ->
                ShelfPorcelainSection(
                    shelf = shelf,
                    onBook = onBook,
                    onToggleShelf = onToggleShelf,
                    onMicroReview = onMicroReview,
                )
            }
        }
    }
}

/** 页头：「书房」特粗宋体 + 轻副标题 + 右上搜索词典与通知铃铛。 */
@Composable
private fun StudyRoomTopBar(onSearch: () -> Unit, onNotifications: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            EText(
                text = s["studyroom.title"],
                style = TitleStyle,
                color = t.colors.ink,
                maxLines = 1,
            )
            EText(
                text = s["studyroom.subtitle"],
                style = TextStyles.Micro,
                color = t.colors.muted,
                maxLines = 1,
            )
        }
        IconButton(
            icon = EIcons.Search,
            contentDescription = s["ds.search"],
            onClick = onSearch,
        )
        IconButton(
            icon = EIcons.Bell,
            contentDescription = s["studyroom.notif"],
            onClick = onNotifications,
        )
    }
}

/** 书桌 Hero：采用 Figma v6 方案 1 渐变水粉封面卡，单卡聚焦一项推荐，底部附带轻透推荐理由入口。 */
@Composable
private fun DeskSection(desk: DeskUi, onDesk: (DeskTarget) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val explain = LocalExplainLang.current
    val target = desk.target
    val title: String
    val reason: String
    val tone: CoverHeroTone
    when (target) {
        is DeskTarget.Review -> {
            title = s.format("studyroom.desk.review_title", target.count)
            reason = s["studyroom.desk.review_reason"]
            tone = CoverHeroTone.Brand
        }

        is DeskTarget.Drills -> {
            val name = desk.qtypeName?.get(explain).orEmpty()
            title = name.ifBlank { s["studyroom.desk.drills_title"] }
            reason = if (name.isBlank()) {
                s["studyroom.desk.drills_generic_reason"]
            } else {
                s["studyroom.desk.drills_reason"]
            }
            tone = CoverHeroTone.Exam
        }

        is DeskTarget.Book -> {
            title = s["studyroom.desk.words_title"]
            reason = s["studyroom.desk.words_reason"]
            tone = CoverHeroTone.Warm
        }
    }
    CoverHeroCard(
        badge = s["studyroom.desk.kicker"],
        title = title,
        subtitle = reason,
        actionLabel = s["studyroom.desk.start"],
        onAction = { onDesk(target) },
        tone = tone,
        footer = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                EIcon(EIcons.Spark, t.colors.gold, size = 13.dp)
                EText(
                    text = s["studyroom.desk.ai"],
                    style = TextStyles.Micro,
                    color = t.colors.onBrand.copy(alpha = 0.85f),
                    maxLines = 1,
                )
            }
        },
    )
}

/** 按书架语义选择对应的 Figma v6 瓷白布局（积累 2×2 资产卡 / 训练 Style A 封面卡 / 资料 2×2 书脊卡）。 */
@Composable
private fun ShelfPorcelainSection(
    shelf: ShelfUi,
    onBook: (String) -> Unit,
    onToggleShelf: (ShelfKind) -> Unit,
    onMicroReview: () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PorcelainShelfHeader(shelf = shelf, onToggleShelf = onToggleShelf)
        when (shelf.kind) {
            ShelfKind.Accumulate -> AccumulatePorcelainGrid(
                shelf = shelf,
                onBook = onBook,
                onMicroReview = onMicroReview,
            )

            ShelfKind.Training -> TrainingStyleAList(
                shelf = shelf,
                onBook = onBook,
            )

            ShelfKind.Reference -> ReferenceSpineGrid(
                shelf = shelf,
                onBook = onBook,
            )
        }
    }
}

/** 展示顺序：积累（高频资产）→ 训练（模考与专项）→ 资料（工具查询）。 */
private fun shelfDisplayOrder(kind: ShelfKind): Int = when (kind) {
    ShelfKind.Accumulate -> 0
    ShelfKind.Training -> 1
    ShelfKind.Reference -> 2
}

/** 楼层标题的文案键（书架层的命名固定：积累 / 资料 / 训练）。 */
internal fun shelfTitleKey(kind: ShelfKind): String = when (kind) {
    ShelfKind.Accumulate -> "studyroom.shelf.accumulate"
    ShelfKind.Reference -> "studyroom.shelf.reference"
    ShelfKind.Training -> "studyroom.shelf.training"
}

private const val DESK_KEY = "desk"
private val TitleStyle = TextStyles.SerifDisplay.copy(fontSize = 22.sp, lineHeight = 28.sp)
