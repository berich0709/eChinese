package com.echinese.feature.learn.layout.path

import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.content.NodeTree
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PathLayoutTest {
    private fun unit(id: String, order: Int, unitNo: Int, section: Int = 1, hanzi: String? = null) = Node(
        id = id,
        type = "group",
        order = order,
        title = LocalizedText.of("id" to "Unit $unitNo", "en" to "Unit $unitNo", "zh" to "第 $unitNo 单元"),
        payload = buildJsonObject {
            put("unitNo", unitNo)
            put("section", section)
            if (hanzi != null) put("hanzi", hanzi)
        },
    )

    private fun node(id: String, parentId: String, order: Int, type: String = "lesson") =
        Node(id = id, type = type, parentId = parentId, order = order, title = LocalizedText.of("id" to id))

    @Test
    fun 交错偏移按原型循环() {
        assertEquals(
            listOf(0.dp, 56.dp, 84.dp, 56.dp, 0.dp, -56.dp, -84.dp, -56.dp, 0.dp),
            (0..8).map(::offsetFor),
        )
    }

    @Test
    fun 当前节点是第一个可用或进行中() {
        val tree = NodeTree(
            courseId = "c",
            nodes = listOf(
                unit("u3", 3, 3),
                node("a", "u3", 0),
                node("b", "u3", 1),
                node("c", "u3", 2),
                node("d", "u3", 3),
            ),
            states = mapOf(
                "a" to NodeState.Done(3),
                "b" to NodeState.Available,
                "c" to NodeState.InProgress(0.4f),
                "d" to NodeState.Locked(com.echinese.core.model.content.LockReason.Prerequisite),
            ),
        )
        val items = pathItems(tree)
        assertEquals(1, currentItemIndex(items) { tree.stateOf(it) })
        assertEquals("b", (items[1] as PathItem.NodeRow).node.id)
    }

    @Test
    fun 初次落点是当前节点往前两个且不小于零() {
        val tree = NodeTree(
            courseId = "c",
            nodes = listOf(
                unit("u3", 3, 3),
                node("a", "u3", 0),
                node("b", "u3", 1),
                node("c", "u3", 2),
                node("d", "u3", 3),
                node("e", "u3", 4),
            ),
            states = mapOf(
                "a" to NodeState.Done(3),
                "b" to NodeState.Done(2),
                "c" to NodeState.Done(1),
                "d" to NodeState.Done(3),
                "e" to NodeState.InProgress(0.5f),
            ),
        )
        val items = pathItems(tree)
        assertEquals(4, currentItemIndex(items) { tree.stateOf(it) })
        assertEquals(2, initialItemIndex(items) { tree.stateOf(it) })
        assertEquals("c", (items[2] as PathItem.NodeRow).node.id)
    }

    @Test
    fun 当前节点太靠前时初次落点为零() {
        val tree = NodeTree(
            courseId = "c",
            nodes = listOf(unit("u3", 3, 3), node("a", "u3", 0), node("b", "u3", 1)),
            states = mapOf("a" to NodeState.Available),
        )
        val items = pathItems(tree)
        assertEquals(0, currentItemIndex(items) { tree.stateOf(it) })
        assertEquals(0, initialItemIndex(items) { tree.stateOf(it) })
    }

    @Test
    fun 没有当前节点时回到列表顶部() {
        val tree = NodeTree(
            courseId = "c",
            nodes = listOf(unit("u1", 1, 1), node("a", "u1", 0)),
            states = mapOf("a" to NodeState.Locked(com.echinese.core.model.content.LockReason.Prerequisite)),
        )
        assertEquals(0, currentItemIndex(pathItems(tree)) { tree.stateOf(it) })
    }

    @Test
    fun 未注册节点跳过且偏移按可见节点连续() {
        val tree = NodeTree(
            courseId = "c",
            nodes = listOf(
                unit("u1", 1, 1),
                node("a", "u1", 0),
                node("future", "u1", 1, type = "future_node_type"),
                node("b", "u1", 2),
            ),
        )
        val items = pathItems(tree) { it != "future_node_type" }
        val rows = items.filterIsInstance<PathItem.NodeRow>()
        assertEquals(listOf("a", "b"), rows.map { it.node.id })
        assertEquals(listOf(0, 1), rows.map { it.indexInUnit })
        assertEquals(offsetFor(0), offsetFor(rows[0].indexInUnit))
        assertEquals(offsetFor(1), offsetFor(rows[1].indexInUnit))
    }

    @Test
    fun 单元按order排列且单元间有分隔() {
        val tree = NodeTree(
            courseId = "c",
            nodes = listOf(
                unit("u4", 4, 4, section = 2),
                unit("u3", 3, 3, hanzi = "在饭馆"),
                node("b", "u3", 0),
            ),
        )
        val units = pathUnits(tree)
        assertEquals(listOf("u3", "u4"), units.map { it.id })
        assertEquals("在饭馆", units.first().hanzi)
        val items = pathItems(tree)
        val separatorIndex = items.indexOfFirst { it is PathItem.Separator }
        assertEquals(1, items.count { it is PathItem.Separator })
        assertEquals("u3", bannerUnitFor(items, 0)?.id)
        assertEquals("u4", bannerUnitFor(items, separatorIndex)?.id)
        assertTrue(separatorIndex > items.indexOfFirst { it is PathItem.NodeRow })
    }

    @Test
    fun 单元payload缺字段时用兜底值() {
        val unit = Node(id = "u9", type = "group", order = 9, title = LocalizedText.Empty)
        val tree = NodeTree(courseId = "c", nodes = listOf(unit))
        val parsed = pathUnits(tree).single()
        assertEquals(9, parsed.unitNo)
        assertEquals(1, parsed.section)
        assertEquals(null, parsed.hanzi)
    }

    @Test
    fun 横幅单元按首个可见行推导() {
        val tree = NodeTree(
            courseId = "c",
            nodes = listOf(unit("u3", 3, 3), node("a", "u3", 0), unit("u4", 4, 4), node("b", "u4", 0)),
        )
        val items = pathItems(tree)
        assertEquals("u3", bannerUnitFor(items, 0)?.id)
        assertEquals("u4", bannerUnitFor(items, items.size - 1)?.id)
        assertEquals(null, bannerUnitFor(items, items.size + 3))
        assertEquals(null, bannerUnitFor(emptyList(), 0))
    }

    @Test
    fun 横幅下沿往下的第一行决定单元() {
        val tree = NodeTree(
            courseId = "c",
            nodes = listOf(
                unit("u3", 3, 3),
                node("a", "u3", 0),
                unit("u4", 4, 4),
                node("b", "u4", 0),
            ),
        )
        val items = pathItems(tree)
        // 第 0 行已经滚到横幅后面（bottom = -20），第 1 行从 -20 露到 40：横幅应切到第 1 行所属单元。
        val visible = listOf(VisibleRow(index = 0, offset = -100, size = 80), VisibleRow(index = 1, offset = -20, size = 60))
        assertEquals(1, bannerRowIndex(visible, bannerBottom = 0))
        val first = bannerRowIndex(visible, bannerBottom = 0)!!
        assertEquals("u4", bannerUnitFor(items, first)?.id)

        // firstVisibleItemIndex 会把被横幅盖住的行也算进来，正是原来的问题；bannerRowIndex 不会。
        assertEquals(0, visible.first().index)
        assertEquals(1, bannerRowIndex(visible, bannerBottom = 0))

        // 全部被横幅挡住时退回第一行；空列表没有横幅。
        assertEquals(0, bannerRowIndex(listOf(VisibleRow(0, -80, 60), VisibleRow(1, -10, 5)), bannerBottom = 0))
        assertEquals(null, bannerRowIndex(emptyList(), bannerBottom = 0))
    }

    @Test
    fun 只有可用和进行中算当前() {
        assertTrue(isCurrent(NodeState.Available))
        assertTrue(isCurrent(NodeState.InProgress()))
        assertFalse(isCurrent(NodeState.Done()))
        assertFalse(isCurrent(NodeState.Locked(com.echinese.core.model.content.LockReason.Prerequisite)))
        assertFalse(isCurrent(NodeState.Unknown))
    }

    @Test
    fun 路径文案三语完整() = assertEquals(emptyList(), PathStrings.problems())
}
