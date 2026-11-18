package com.echinese.feature.learn.nodes

import androidx.compose.runtime.Composable
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.NodePlugin
import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.route.Route
import com.echinese.feature.learn.nodes.kit.NodeBase
import com.echinese.feature.learn.nodes.kit.lessonRoute

/** 复习节点（原型 review）：循环箭头图标；payload.lessonId 指向复习课时。 */
object ReviewNode : NodePlugin {
    override val type = "review"

    @Composable
    override fun PathNode(node: Node, state: NodeState, onClick: () -> Unit) {
        NodeBase(node, state, icon = EIcons.Practice, onClick = onClick)
    }

    override fun open(courseId: String, node: Node, state: NodeState): Route? =
        lessonRoute(courseId, node, state)
}
