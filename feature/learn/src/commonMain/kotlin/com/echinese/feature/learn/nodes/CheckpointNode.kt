package com.echinese.feature.learn.nodes

import androidx.compose.runtime.Composable
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.NodePlugin
import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.route.Route
import com.echinese.feature.learn.nodes.kit.NodeBase
import com.echinese.feature.learn.nodes.kit.paperRoute

/** 单元测验（原型 checkpoint）：奖杯图标；payload.paperId 指向试卷。 */
object CheckpointNode : NodePlugin {
    override val type = "checkpoint"

    @Composable
    override fun PathNode(node: Node, state: NodeState, onClick: () -> Unit) {
        NodeBase(node, state, icon = EIcons.Trophy, onClick = onClick)
    }

    override fun open(courseId: String, node: Node, state: NodeState): Route? =
        paperRoute(node, state)
}
