package com.echinese.feature.learn

import androidx.compose.runtime.Composable
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.designsystem.slot.NodePlugin
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.Registry
import com.echinese.core.model.content.Course
import com.echinese.core.model.content.LockReason
import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.route.Route
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LearnSkeletonTest {
    private object LessonNode : NodePlugin {
        override val type = "lesson"
        @Composable override fun PathNode(node: Node, state: NodeState, onClick: () -> Unit) = Unit
        override fun open(courseId: String, node: Node, state: NodeState): Route? =
            if (state is NodeState.Locked) null else Route.LessonRoute(courseId, node.id, "ls-${node.id}")
    }

    private val nodes = Registry(listOf<NodePlugin>(LessonNode))
    private val node = Node("u1l1", "lesson")

    @Test fun 可打开的节点交给插件给出路由() {
        assertEquals(NodeOutcome.Go(Route.LessonRoute("c", "u1l1", "ls-u1l1")), openNode("c", node, NodeState.Available, nodes))
    }

    @Test fun 没有权益打开解锁面板() {
        val out = openNode("c", node, NodeState.Locked(LockReason.NoEntitlement(listOf("of-1"))), nodes)
        assertEquals(NodeOutcome.Go(Route.UnlockRoute(listOf("of-1"))), out)
    }

    @Test fun 其他锁定原因用提示说明() {
        assertEquals(NodeOutcome.Explain("learn.lock.prerequisite"), openNode("c", node, NodeState.Locked(LockReason.Prerequisite), nodes))
        assertEquals(NodeOutcome.Explain("learn.lock.not_yet"), openNode("c", node, NodeState.Locked(LockReason.NotYet(1)), nodes))
    }

    @Test fun 未注册的节点类型不响应() {
        assertEquals(NodeOutcome.Ignore, openNode("c", Node("x", "future_node_type"), NodeState.Available, nodes))
    }

    @Test fun 当前课程优先取设置否则取第一门主线课() {
        fun c(id: String, kind: String) = Course(id, "hsk", kind, "path", LocalizedText.Empty)
        val list = listOf(c("tones", "special"), c("hsk2", "main"), c("hsk5", "main"))
        assertEquals("hsk5", LearnModel.pickCourse(list, "hsk5")?.id)
        assertEquals("hsk2", LearnModel.pickCourse(list, null)?.id)
        assertEquals("hsk2", LearnModel.pickCourse(list, "gone")?.id)
        assertEquals(null, LearnModel.pickCourse(emptyList(), null))
    }

    @Test fun 文案三语一致() {
        assertTrue(LearnStrings.problems().isEmpty(), LearnStrings.problems().toString())
    }
}
