package com.echinese.feature.learn.nodes

import androidx.compose.runtime.Composable
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.NodePlugin
import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.route.Route
import com.echinese.feature.learn.nodes.kit.NodeBase
import com.echinese.feature.learn.nodes.kit.paperRoute

/** 试卷节点（原型 paper）：试卷图标；payload.paperId 指向试卷。 */
object PaperNode : NodePlugin {
    override val type = "paper"

    @Composable
    override fun PathNode(node: Node, state: NodeState, onClick: () -> Unit) {
        NodeBase(node, state, icon = EIcons.Exam, onClick = onClick)
    }

    override fun open(courseId: String, node: Node, state: NodeState): Route? =
        paperRoute(node, state)
}
