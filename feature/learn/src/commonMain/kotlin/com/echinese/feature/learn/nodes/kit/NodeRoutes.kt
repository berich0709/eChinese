package com.echinese.feature.learn.nodes.kit

import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.route.Route
import kotlinx.serialization.json.JsonPrimitive

/** 可打开的节点状态：只有完成、当前（可用 / 进行中）能进页面；锁定和未知都由宿主解释原因。 */
internal fun isOpen(state: NodeState): Boolean = when (state) {
    is NodeState.Done, NodeState.Available, is NodeState.InProgress -> true
    is NodeState.Locked, NodeState.Unknown -> false
}

/** 节点 payload 里的字符串字段；缺字段、类型不对或空串都返回 null，不抛异常。 */
internal fun payloadString(node: Node, key: String): String? {
    val value = node.payload[key] as? JsonPrimitive ?: return null
    if (!value.isString) return null
    return value.content.takeIf { it.isNotBlank() }
}

/** lesson / review：payload.lessonId → 课时页。 */
internal fun lessonRoute(courseId: String, node: Node, state: NodeState): Route? {
    if (!isOpen(state)) return null
    val lessonId = payloadString(node, "lessonId") ?: return null
    return Route.LessonRoute(courseId, node.id, lessonId)
}

/** checkpoint / paper：payload.paperId → 试卷页。 */
internal fun paperRoute(node: Node, state: NodeState): Route? {
    if (!isOpen(state)) return null
    val paperId = payloadString(node, "paperId") ?: return null
    return Route.PaperRoute(paperId)
}
