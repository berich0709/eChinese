package com.echinese.feature.learn.nodes

import androidx.compose.runtime.Composable
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.NodePlugin
import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.route.Route
import com.echinese.feature.learn.nodes.kit.NodeBase
import com.echinese.feature.learn.nodes.kit.lessonRoute

/** 普通课时（原型 lesson）：星形图标；点击进课时页。 */
object LessonNode : NodePlugin {
    override val type = "lesson"

    @Composable
    override fun PathNode(node: Node, state: NodeState, onClick: () -> Unit) {
        NodeBase(node, state, icon = EIcons.Star, onClick = onClick)
    }

    override fun open(courseId: String, node: Node, state: NodeState): Route? =
        lessonRoute(courseId, node, state)
}
