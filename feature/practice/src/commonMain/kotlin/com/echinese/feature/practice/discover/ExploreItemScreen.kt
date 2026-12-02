package com.echinese.feature.practice.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.api.DictionaryRepository
import com.echinese.core.data.api.NoLookup
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.explore.ExploreItem
import com.echinese.core.model.explore.ExploreKind

/**
 * 探索内容详情（docs/sop/19 第 06 节内容流）：书名头式标题 + 作者 · 分钟 + 正文段落；
 * 视频先显示封面占位与「联网后观看」（播放器以后接）；可排课的条目显示置灰的「加入课程表」。
 *
 * 整页只读 [ExploreItemUiState]，返回只回调；找不到条目时显示占位页而不是崩溃。
 */
@Composable
internal fun ExploreItemScreen(
    state: ExploreItemUiState,
    onBack: () -> Unit,
    dictionary: DictionaryRepository = NoLookup,
    onFavorite: suspend (String) -> Unit = {},
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val item = state.item
    val lookup = rememberLongPressLookup(dictionary, onFavorite)
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(icon = EIcons.ChevL, contentDescription = s["discover.item.back"], onClick = onBack)
            Spacer(Modifier.weight(1f))
            item?.let { Chip(text = s[exploreKindLabelKey(it.kind)], tone = ChipTone.Grey) }
        }
        when {
            !state.loaded -> Unit
            item == null -> MissingItem(onBack = onBack)
            else -> ItemBody(item = item, lookup = lookup, modifier = Modifier.weight(1f).fillMaxWidth())
        }
    }
    LongPressLookupPanel(lookup)
    }
}

@Composable
private fun ItemBody(item: ExploreItem, lookup: LongPressLookupState, modifier: Modifier) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val lang = s.lang
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = t.spacing.page,
            end = t.spacing.page,
            top = t.spacing.xs,
            bottom = t.spacing.xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        item(key = "head") {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                EText(
                    text = item.title[lang],
                    style = TextStyles.SerifDisplay,
                    color = t.colors.ink,
                    maxLines = 4,
                )
                itemMeta(item, s)?.let { meta ->
                    EText(text = meta, style = TextStyles.Small, color = t.colors.muted, maxLines = 1)
                }
            }
        }
        if (item.kind == ExploreKind.Video) {
            item(key = "cover") { VideoCover(item = item) }
        }
        itemsIndexed(item.body, key = { index, _ -> "body-$index" }) { _, paragraph ->
            LookupText(
                text = paragraph[lang],
                lookup = lookup,
                style = TextStyles.SerifSmall.copy(fontSize = 17.sp, lineHeight = 30.sp),
                color = t.colors.ink,
            )
        }
        if (item.schedulable) {
            item(key = "schedule") {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                    PrimaryButton(
                        text = s["discover.item.add_schedule"],
                        onClick = {},
                        enabled = false,
                    )
                    EText(
                        text = s["discover.item.schedule_soon"],
                        modifier = Modifier.fillMaxWidth(),
                        style = TextStyles.Small,
                        color = t.colors.muted,
                        align = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** 视频封面占位：封面色块 + 居中「联网后观看」+ 左下类型 · 分钟。 */
@Composable
private fun VideoCover(item: ExploreItem) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Box(
        Modifier
            .fillMaxWidth()
            .height(160.dp)
            .clip(RoundedCornerShape(t.radii.md))
            .background(exploreCoverColor(item.kind, t.colors)),
    ) {
        EText(
            text = s["discover.item.offline_video"],
            modifier = Modifier.align(Alignment.Center),
            style = TextStyles.Title,
            color = t.colors.onCover,
            align = TextAlign.Center,
            maxLines = 1,
        )
        EText(
            text = exploreCoverLabel(item, s),
            modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 10.dp, vertical = 8.dp),
            style = TextStyles.Micro,
            color = t.colors.onCover,
            maxLines = 1,
        )
    }
}

@Composable
private fun MissingItem(onBack: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Box(
        Modifier.fillMaxSize().padding(t.spacing.page),
        contentAlignment = Alignment.Center,
    ) {
        ECard(
            modifier = Modifier.fillMaxWidth(),
            raised = true,
            padding = PaddingValues(t.spacing.xxl),
        ) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                EText(
                    text = s["discover.item.not_found.title"],
                    style = TextStyles.H1,
                    color = t.colors.ink,
                    align = TextAlign.Center,
                )
                EText(
                    text = s["discover.item.not_found.body"],
                    style = TextStyles.Body,
                    color = t.colors.muted,
                    align = TextAlign.Center,
                )
                GhostButton(text = s["discover.item.back"], onClick = onBack, modifier = Modifier.padding(top = t.spacing.md))
            }
        }
    }
}

/** 作者 · 分钟：有作者时有作者，有分钟时加分钟，都没有时不显示这一行。 */
private fun itemMeta(item: ExploreItem, strings: Strings): String? {
    val author = item.author[strings.lang]
    val minutes = if (item.minutes > 0) strings.format("discover.minutes", item.minutes) else null
    return when {
        author.isNotBlank() && minutes != null -> strings.format("discover.item.meta", author, minutes)
        author.isNotBlank() -> author
        else -> minutes
    }
}
