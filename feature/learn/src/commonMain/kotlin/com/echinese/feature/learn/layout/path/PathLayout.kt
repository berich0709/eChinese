package com.echinese.feature.learn.layout.path

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.slot.CourseLayout
import com.echinese.core.designsystem.slot.NodePlugin
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Registry
import com.echinese.core.model.content.Course
import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.content.NodeTree

private val BannerShadowDepth = 5.dp

/** 固定横幅连同投影的总高度；列表的顶部 contentPadding 用同一个值，第一个节点不会被挡住。 */
private val BannerBlockHeight = 104.dp

private val ListBottomInset = 140.dp

/**
 * 路径地图布局（原型 #s-learn）：固定单元横幅覆盖在列表顶部，节点左右交错，单元之间一条分隔。
 * 横幅内容跟随 LazyListState.firstVisibleItemIndex（当前可见的第一个节点所属单元），不写在列表里。
 * 只负责摆放和调用 NodePlugin；锁定提示、解锁面板、去哪个页面都由 LearnScreen 处理。
 */
object PathLayout : CourseLayout {
    override val type: String = "path"

    @Composable
    override fun Layout(
        course: Course,
        tree: NodeTree,
        nodes: Registry<NodePlugin>,
        onNode: (Node) -> Unit,
    ) {
        val t = LocalTokens.current
        val strings = LocalStrings.current
        val items = remember(course.id, tree, nodes.types) {
            pathItems(tree) { type -> type in nodes }
        }
        val initialIndex = remember(items, tree) { initialItemIndex(items) { id -> tree.stateOf(id) } }
        val listState = rememberLazyListState()
        val topOffset = with(LocalDensity.current) { BannerBlockHeight.roundToPx() }
        // 节点行底部有留白（NodeSlot 的 bottom padding），横幅切换时只看到留白不应该算「上一单元还可见」。
        val nodeRowInset = with(LocalDensity.current) { t.spacing.md.roundToPx() }

        // 只在横幅下沿所属单元真正变化时更新横幅，避免滚动过程中每帧重组。
        // firstVisibleItemIndex 会把被横幅盖住的 padding 区也算进来，因此按行的 offset 找横幅下方的第一行。
        val bannerUnit by remember(items, listState, topOffset, nodeRowInset) {
            derivedStateOf {
                val info = listState.layoutInfo
                val visible = info.visibleItemsInfo.map { row ->
                    val inset = if (items.getOrNull(row.index) is PathItem.NodeRow) nodeRowInset else 0
                    VisibleRow(row.index, row.offset, (row.size - inset).coerceAtLeast(0))
                }
                val bannerBottom = info.viewportStartOffset + topOffset
                bannerRowIndex(visible, bannerBottom)?.let { bannerUnitFor(items, it) }
            }
        }

        LaunchedEffect(course.id) {
            if (items.isNotEmpty()) {
                listState.scrollToItem(initialIndex.coerceIn(0, items.lastIndex), scrollOffset = -topOffset)
            }
        }

        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = BannerBlockHeight, bottom = ListBottomInset),
            ) {
                items.forEach { item ->
                    when (item) {
                        is PathItem.NodeRow -> item(key = "node-${item.node.id}") {
                            NodeSlot(item, tree.stateOf(item.node.id), nodes, onNode)
                        }
                        is PathItem.Separator -> item(key = "separator-${item.next.id}") {
                            UnitSeparator(item.next, strings.lang)
                        }
                    }
                }
            }
            bannerUnit?.let { unit ->
                UnitBanner(unit, strings.lang, Modifier.align(Alignment.TopCenter))
            }
        }
    }
}

@Composable
private fun UnitBanner(unit: PathUnit, lang: String, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val shape = RoundedCornerShape(t.radii.xl)
    val title = unitTitle(unit, lang)
    Box(
        modifier
            .fillMaxWidth()
            .background(t.colors.bg)
            .padding(horizontal = t.spacing.page, vertical = t.spacing.md),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(bottom = BannerShadowDepth)
                .drawBehind {
                    drawRoundRect(
                        color = t.colors.brandDark,
                        topLeft = Offset(0f, BannerShadowDepth.toPx()),
                        size = size,
                        cornerRadius = CornerRadius(t.radii.xl.toPx()),
                    )
                }
                .clip(shape)
                .background(t.colors.brand)
                .padding(horizontal = 18.dp, vertical = t.spacing.lg),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                EText(
                    text = strings.format("learn.path.unit.banner", unit.section, unit.unitNo),
                    style = TextStyles.Label,
                    color = t.colors.onBrand.copy(alpha = 0.8f),
                    maxLines = 1,
                )
                EText(
                    text = title,
                    style = TextStyles.H2,
                    color = t.colors.onBrand,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun NodeSlot(item: PathItem.NodeRow, state: NodeState, nodes: Registry<NodePlugin>, onNode: (Node) -> Unit) {
    val t = LocalTokens.current
    val plugin = nodes[item.node.type] ?: return
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = if (item.indexInUnit == 0) t.spacing.lg else t.spacing.sm, bottom = t.spacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.offset(x = offsetFor(item.indexInUnit))) {
            plugin.PathNode(item.node, state = state) { onNode(item.node) }
        }
    }
}

@Composable
private fun UnitSeparator(next: PathUnit, lang: String) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = t.spacing.page, vertical = t.spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        Box(Modifier.weight(1f).height(2.dp).background(t.colors.line))
        EText(
            text = strings.format("learn.path.unit.separator", next.unitNo, next.title[lang]),
            style = TextStyles.Small,
            color = t.colors.muted,
            maxLines = 1,
        )
        Box(Modifier.weight(1f).height(2.dp).background(t.colors.line))
    }
}

/** 横幅标题：数据里的汉字 + 当前语言标题（原型「在饭馆 · Di restoran」）。 */
private fun unitTitle(unit: PathUnit, lang: String): String {
    val localized = unit.title[lang].trim()
    val hanzi = unit.hanzi?.trim().orEmpty()
    return when {
        hanzi.isEmpty() -> localized
        localized.isEmpty() || localized == hanzi -> hanzi
        else -> "$hanzi · $localized"
    }
}
