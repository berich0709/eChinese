package com.echinese.core.designsystem.components.shelf

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.MiniBar
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlin.math.roundToInt

/*
 * 书的统一模板（docs/sop/19 第 05 节右侧手机图）：书名 + 小封面 + 一句说明 + 进度条 → 章节 Tab（可无）→
 * 筛选胶囊 → 列表行（汉字、拼音 · 释义、第 n 课学过 / 会学、四点掌握度）→ 底部固定「练这些 · n」。
 * 纯界面：不取数、不带业务文案，只画调用方算好的 [BookPageUi]，feature:practice 和 feature:exam 的书共用。
 */
private val HeaderCoverWidth = 54.dp
private val HeaderCoverPadding = 6.dp
private val HeaderCoverRadius = 3.dp
private val HeaderCoverRadiusEnd = 7.dp
private val HeaderGap = 12.dp
private val HeaderBarHeight = 5.dp
private val HeaderBarGap = 4.dp
private val HeaderSpineWidth = 5.dp
private const val HEADER_SPINE_ALPHA = 0.18f
private val HeaderTitleStyle = TextStyles.SerifTitle
private val HeaderCaptionStyle = TextStyles.Small
private val MiniCoverTitleStyle = TextStyles.SerifSmall.copy(fontSize = 10.sp, lineHeight = 13.sp)

/** 章节 Tab（原型 .chap）：13sp，选中 ink 加粗 + 2dp 朱红下划线。 */
private val ChapterStyle = TextStyles.Small.copy(fontSize = 13.sp, lineHeight = 16.sp)
private val ChapterGap = 18.dp
private val ChapterPadding = 6.dp
private val ChapterUnderlineHeight = 2.dp

/** 筛选胶囊（原型 .fil）：12sp、1dp 描边、选中 ink 底 + 纸色字。 */
private val FilterLabelStyle = TextStyles.Small.copy(fontSize = 12.sp, lineHeight = 15.sp)
private val FilterGap = 6.dp
private val FilterPaddingHorizontal = 10.dp
private val FilterPaddingVertical = 2.dp
private val FilterBorderWidth = 1.dp

/** 列表行（原型 .li）：汉字列最少 46dp、最多 88dp（词、字一行，语法句型两行），20sp 宋体。 */
private val RowHanziWidth = 46.dp
private val RowHanziMaxWidth = 88.dp
private val RowGap = 10.dp
private val RowPaddingVertical = 8.dp
private val RowDividerHeight = 1.dp
private val RowHanziStyle = TextStyles.HanziS.copy(fontSize = 20.sp, lineHeight = 26.sp)
private val RowMetaStyle = TextStyles.Small
private val RowNoteStyle = TextStyles.Small.copy(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Normal)
private val MasteryDotSize = 7.dp
private val MasteryDotGap = 3.dp
private const val MASTERY_DOTS = 4

private val FooterBorderHeight = 1.dp
private val FooterPaddingHorizontal = 16.dp
private val FooterPaddingTop = 10.dp
private val FooterPaddingBottom = 14.dp

/** 章节 Tab：调用方先本地化，[selected] 的那一项画朱红下划线。 */
@Immutable
data class BookTabUi(val id: String, val label: String, val selected: Boolean = false)

/** 筛选胶囊：调用方先本地化，[selected] 的那一项是 ink 底。 */
@Immutable
data class BookFilterUi(val id: String, val label: String, val selected: Boolean = false)

/**
 * 列表的一行。词：[hanzi] 汉字、[meta]「拼音 · 释义」；语法：[hanzi] 句型、[meta] 标题。
 * [note] 是「第 n 课学过 / 会学」这类小字；[mastery] 0..1 画四点；[weak] 为 true 时实心点是朱红色。
 */
@Immutable
data class BookRowUi(
    val id: String,
    val hanzi: String,
    val meta: String,
    val note: String? = null,
    val mastery: Float = 0f,
    val weak: Boolean = false,
)

/** 一本书的整页数据（全部是调用方算好的、已本地化的字符串）。 */
@Immutable
data class BookPageUi(
    val title: String,
    /** 小封面上的书名（一般同 [title]；长的书名可以换行）。 */
    val coverTitle: String,
    val coverTone: CoverTone,
    /** 进度条上方的一句说明，如「词汇 600 · 已掌握 214 · 薄弱 31」。 */
    val caption: String,
    /** 0..1；null 不画进度条。 */
    val progress: Float? = null,
    val tabs: List<BookTabUi> = emptyList(),
    val filters: List<BookFilterUi> = emptyList(),
    val rows: List<BookRowUi> = emptyList(),
    val emptyText: String,
    /** 底部按钮文字，如「练这些 · 24」。 */
    val practiceText: String,
    val practiceEnabled: Boolean = false,
)

/**
 * 书的统一模板。点击只回调：返回 [onBack]、切章节 [onTab]、切筛选 [onFilter]、点行 [onRow]、
 * 底部按钮 [onPractice]；取数和导航由板块的实现负责。[backLabel] 是返回位置的名字（原型「‹ 书房」）。
 *
 * [search] 是书名头下方的搜索框槽位（词典）；[body] 不为 null 时替代默认的列表（拼音表、汉字表）；
 * [showPractice] 为 false 时不画底部「练这些」（只查不练的书）。三个参数都可选，已有的书不受影响。
 */
@Composable
fun BookTemplate(
    page: BookPageUi,
    backLabel: String,
    onBack: () -> Unit,
    onPractice: () -> Unit,
    onRow: (String) -> Unit,
    onTab: (String) -> Unit = {},
    onFilter: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    search: (@Composable () -> Unit)? = null,
    body: (@Composable () -> Unit)? = null,
    showPractice: Boolean = true,
) {
    val t = LocalTokens.current
    Column(
        modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding(),
    ) {
        BookTopBar(backLabel = backLabel, onBack = onBack)
        BookHeader(page = page)
        if (search != null) {
            Box(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = t.spacing.sm)) { search() }
        }
        if (page.tabs.isNotEmpty()) ChapterTabs(tabs = page.tabs, onTab = onTab)
        if (page.filters.isNotEmpty()) FilterChips(filters = page.filters, onFilter = onFilter)
        if (body != null) {
            Box(Modifier.weight(1f).fillMaxWidth()) { body() }
        } else if (page.rows.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                EText(
                    text = page.emptyText,
                    modifier = Modifier.padding(horizontal = t.spacing.page),
                    style = TextStyles.Body,
                    color = t.colors.muted,
                )
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = t.spacing.page),
                contentPadding = PaddingValues(bottom = t.spacing.sm),
            ) {
                itemsIndexed(page.rows, key = { _, row -> row.id }) { index, row ->
                    Column(Modifier.fillMaxWidth()) {
                        if (index > 0) {
                            Box(Modifier.fillMaxWidth().height(RowDividerHeight).background(t.colors.line))
                        }
                        BookRowItem(row = row, onClick = { onRow(row.id) })
                    }
                }
            }
        }
        if (showPractice) PracticeFooter(text = page.practiceText, enabled = page.practiceEnabled, onPractice = onPractice)
    }
}

/** 顶栏：返回（图标 + 上一页名字），原型 .top 的「‹ 书房」。 */
@Composable
private fun BookTopBar(backLabel: String, onBack: () -> Unit) {
    val t = LocalTokens.current
    Row(
        Modifier.fillMaxWidth().padding(start = t.spacing.xs, end = t.spacing.page, top = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(icon = EIcons.ChevL, contentDescription = backLabel, onClick = onBack)
        EText(backLabel, style = TextStyles.Small, color = t.colors.muted, maxLines = 1)
    }
}

/** 书名 + 小封面 + 一句说明 + 进度条（原型 .bk-head）；书内页与自定义主体共用。 */
@Composable
fun BookHeader(page: BookPageUi) {
    val t = LocalTokens.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HeaderGap),
    ) {
        // 书架上的 BookCover 内边距和字号是按整本书调的，54dp 宽放不下，这里按原型 .bk-head .book 另画小号。
        val shape = RoundedCornerShape(
            topStart = HeaderCoverRadius,
            bottomStart = HeaderCoverRadius,
            topEnd = HeaderCoverRadiusEnd,
            bottomEnd = HeaderCoverRadiusEnd,
        )
        Box(
            Modifier
                .width(HeaderCoverWidth)
                .aspectRatio(3f / 4f)
                .clip(shape)
                .background(coverBackground(page.coverTone, t.colors), shape)
                .drawBehind {
                    drawRect(
                        color = t.colors.ink.copy(alpha = HEADER_SPINE_ALPHA),
                        size = Size(HeaderSpineWidth.toPx(), size.height),
                    )
                },
        ) {
            Box(Modifier.fillMaxSize().padding(HeaderCoverPadding)) {
                EText(page.coverTitle, style = MiniCoverTitleStyle, color = t.colors.onCover, maxLines = 2)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(HeaderBarGap)) {
            EText(page.title, style = HeaderTitleStyle, color = t.colors.ink, maxLines = 2)
            EText(page.caption, style = HeaderCaptionStyle, color = t.colors.muted, maxLines = 2)
            if (page.progress != null) MiniBar(progress = page.progress, height = HeaderBarHeight)
        }
    }
}

/** 章节 Tab（原型 .chap）：横向可滚，选中项 ink 加粗 + 朱红下划线 + 底部 1dp 分隔线。 */
@Composable
private fun ChapterTabs(tabs: List<BookTabUi>, onTab: (String) -> Unit) {
    val t = LocalTokens.current
    Column(Modifier.fillMaxWidth()) {
        LazyRow(
            Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = t.spacing.page),
            horizontalArrangement = Arrangement.spacedBy(ChapterGap),
        ) {
            items(tabs, key = { tab -> tab.id }) { tab ->
                val source = remember { MutableInteractionSource() }
                Column(
                    Modifier
                        .pressable(source)
                        .clickable(interactionSource = source, indication = null, role = Role.Tab) { onTab(tab.id) }
                        .padding(top = ChapterPadding),
                ) {
                    EText(
                        text = tab.label,
                        style = if (tab.selected) ChapterStyle.copy(fontWeight = FontWeight.Bold) else ChapterStyle,
                        color = if (tab.selected) t.colors.ink else t.colors.muted,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(t.spacing.xs))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(ChapterUnderlineHeight)
                            .background(if (tab.selected) t.colors.bad else Color.Transparent),
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(RowDividerHeight).background(t.colors.line))
    }
}

/** 筛选胶囊（原型 .fil）：可换行；选中项 ink 底 + 纸色字。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterChips(filters: List<BookFilterUi>, onFilter: (String) -> Unit) {
    val t = LocalTokens.current
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(FilterGap),
        verticalArrangement = Arrangement.spacedBy(FilterGap),
    ) {
        filters.forEach { filter ->
            val source = remember { MutableInteractionSource() }
            val shape = RoundedCornerShape(t.radii.pill)
            Row(
                Modifier
                    .pressable(source)
                    .clip(shape)
                    .background(if (filter.selected) t.colors.ink else Color.Transparent, shape)
                    .border(FilterBorderWidth, t.colors.line, shape)
                    .clickable(interactionSource = source, indication = null, role = Role.Button) {
                        onFilter(filter.id)
                    }
                    .padding(horizontal = FilterPaddingHorizontal, vertical = FilterPaddingVertical),
            ) {
                EText(
                    text = filter.label,
                    style = FilterLabelStyle,
                    color = if (filter.selected) t.colors.card else t.colors.muted,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 一行（原型 .li）：宋体汉字、拼音 · 释义、第 n 课小字、右侧四点掌握度。 */
@Composable
private fun BookRowItem(row: BookRowUi, onClick: () -> Unit) {
    val t = LocalTokens.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = RowPaddingVertical),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        EText(
            text = row.hanzi,
            modifier = Modifier.widthIn(min = RowHanziWidth, max = RowHanziMaxWidth),
            style = RowHanziStyle,
            color = t.colors.ink,
            maxLines = 2,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            EText(row.meta, style = RowMetaStyle, color = t.colors.ink, maxLines = 1)
            if (row.note != null) EText(row.note, style = RowNoteStyle, color = t.colors.muted, maxLines = 1)
        }
        // 四点掌握度（原型 .dots）：实心点数按 0..1 折算，薄弱时实心点用朱红。
        val filled = masteryDots(row.mastery)
        val fillColor = if (row.weak) t.colors.bad else t.colors.ok
        Row(horizontalArrangement = Arrangement.spacedBy(MasteryDotGap)) {
            repeat(MASTERY_DOTS) { index ->
                Box(
                    Modifier
                        .size(MasteryDotSize)
                        .clip(CircleShape)
                        .background(if (index < filled) fillColor else t.colors.line),
                )
            }
        }
    }
}

/** 底部固定条（原型 .footbar）：一条分隔线 + 「练这些 · n」。 */
@Composable
private fun PracticeFooter(text: String, enabled: Boolean, onPractice: () -> Unit) {
    val c = LocalTokens.current.colors
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(FooterBorderHeight).background(c.line))
        Box(
            Modifier.fillMaxWidth().padding(
                start = FooterPaddingHorizontal,
                end = FooterPaddingHorizontal,
                top = FooterPaddingTop,
                bottom = FooterPaddingBottom,
            ),
        ) {
            PrimaryButton(text = text, onClick = onPractice, enabled = enabled)
        }
    }
}

/** 掌握度 → 四点里实心的个数（0..4，四舍五入，越界和 NaN 收敛）。 */
internal fun masteryDots(mastery: Float): Int =
    if (mastery.isNaN()) 0 else (mastery.coerceIn(0f, 1f) * MASTERY_DOTS).roundToInt()
