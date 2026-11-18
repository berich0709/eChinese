package com.echinese.feature.learn.nodes

import androidx.compose.runtime.Composable
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.NodePlugin
import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.route.Route
import com.echinese.feature.learn.nodes.kit.NodeBase

/** 里程碑宝箱（原型 milestone）：宝箱图标；领取宝箱还没做，点击不跳转。 */
object MilestoneNode : NodePlugin {
    override val type = "milestone"

    @Composable
    override fun PathNode(node: Node, state: NodeState, onClick: () -> Unit) {
        NodeBase(node, state, icon = EIcons.Chest, onClick = onClick)
    }

    override fun open(courseId: String, node: Node, state: NodeState): Route? = null
}
