package com.echinese.feature.learn.layout.path

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.content.NodeTree
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/** 一个单元及其直接子节点（顺序已按 order 排好）。 */
internal data class PathUnit(
    val id: String,
    val section: Int,
    val unitNo: Int,
    val hanzi: String?,
    val title: LocalizedText,
    val nodes: List<Node>,
)

/** LazyColumn 的一行：节点 / 单元分隔。单元横幅固定覆盖在列表顶部，不再占列表 item。 */
internal sealed interface PathItem {
    data class NodeRow(val unit: PathUnit, val node: Node, val indexInUnit: Int) : PathItem
    data class Separator(val next: PathUnit) : PathItem
}

/** 单元之间的横向交错：0 → 右 → 更右 → 右 → 0 → 左 → 更左 → 左，然后循环（原型 px 即 dp）。 */
internal fun offsetFor(index: Int): Dp = when (((index % 8) + 8) % 8) {
    0 -> 0.dp
    1 -> 56.dp
    2 -> 84.dp
    3 -> 56.dp
    4 -> 0.dp
    5 -> -56.dp
    6 -> -84.dp
    else -> -56.dp
}

/** 顶层 group 节点即单元；payload 缺字段时用 order / 1 兜底，不崩溃。 */
internal fun pathUnits(tree: NodeTree): List<PathUnit> =
    tree.children(null)
        .filter { it.type == UNIT_TYPE }
        .map { unit ->
            PathUnit(
                id = unit.id,
                section = unit.payload.int("section") ?: 1,
                unitNo = unit.payload.int("unitNo") ?: unit.order,
                hanzi = unit.payload.string("hanzi"),
                title = unit.title,
                nodes = tree.children(unit.id),
            )
        }

/**
 * 打平成 LazyColumn 的行。[isRegistered] 用来跳过没有 NodePlugin 的节点：
 * 跳过发生在计算 [PathItem.NodeRow.indexInUnit] 之前，所以偏移只按真正渲染的节点连续计算。
 */
internal fun pathItems(tree: NodeTree, isRegistered: (String) -> Boolean = { true }): List<PathItem> =
    buildList {
        pathUnits(tree).forEachIndexed { unitIndex, unit ->
            if (unitIndex > 0) add(PathItem.Separator(unit))
            unit.nodes.filter { isRegistered(it.type) }.forEachIndexed { index, node ->
                add(PathItem.NodeRow(unit, node, index))
            }
        }
    }

/** 第一个 Available 或 InProgress 的节点在打平列表里的下标；没有时回到列表顶部。 */
internal fun currentItemIndex(items: List<PathItem>, stateOf: (String) -> NodeState): Int {
    val index = items.indexOfFirst { item ->
        item is PathItem.NodeRow && isCurrent(stateOf(item.node.id))
    }
    return if (index >= 0) index else 0
}

/** 首次进入的落点：当前节点往前 2 个（不小于 0），让已完成的节点也在首屏。 */
internal fun initialItemIndex(items: List<PathItem>, stateOf: (String) -> NodeState): Int =
    (currentItemIndex(items, stateOf) - INITIAL_LOOK_BEHIND).coerceAtLeast(0)

/** 固定横幅显示「当前可见的第一个节点所属的单元」；首行是分隔线时取它后面那个单元。 */
internal fun bannerUnitFor(items: List<PathItem>, firstVisibleItemIndex: Int): PathUnit? =
    when (val item = items.getOrNull(firstVisibleItemIndex)) {
        is PathItem.NodeRow -> item.unit
        is PathItem.Separator -> item.next
        null -> null
    }

internal fun isCurrent(state: NodeState): Boolean = state is NodeState.Available || state is NodeState.InProgress

/**
 * LazyList 可见行在主轴上的位置（像素）。[offset] 与 LazyListState 的 item offset 同一坐标系：
 * 0 是列表内容区的起点，顶部 contentPadding 区域在坐标里是负值。[size] 是有效高度：
 * 节点行会去掉底部的留白，只看到留白时不再算这一行还可见。
 */
internal data class VisibleRow(val index: Int, val offset: Int, val size: Int)

/**
 * 吸顶横幅下沿往下的第一个可见行。列表顶部留了与横幅等高的 contentPadding，
 * 所以不能直接用 firstVisibleItemIndex：它把被横幅挡住的 padding 区也算可见，
 * 会导致滚到第 2 单元后横幅仍停在上一单元。
 *
 * [bannerBottom] 是横幅下沿在该坐标系里的位置（viewportStartOffset + 横幅高度）；
 * 行只要还有一部分在横幅下方就算可见。全部被挡住时退回第一行。
 */
internal fun bannerRowIndex(visible: List<VisibleRow>, bannerBottom: Int): Int? =
    visible.firstOrNull { it.offset + it.size > bannerBottom }?.index ?: visible.firstOrNull()?.index

private const val UNIT_TYPE = "group"

/** 首屏在当前位置之前多露出的节点数。 */
private const val INITIAL_LOOK_BEHIND = 2

private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull

private fun JsonObject.string(key: String): String? =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
