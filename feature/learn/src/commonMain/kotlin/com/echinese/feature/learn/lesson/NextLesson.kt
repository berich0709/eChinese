package com.echinese.feature.learn.lesson

import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.content.NodeTree
import kotlinx.serialization.json.JsonPrimitive

/** 下一课：课程树里的节点 id 与该节点的第一个课时。 */
data class NextLesson(val nodeId: String, val lessonId: String)

/**
 * 按单元顺序 + 单元内 order 找到完成节点之后的第一个 Available 节点，取它的课时。
 *
 * - 单元（group）本身跳过，只看其子节点；
 * - 下一个 Available 节点必须带 lessonId（普通课时 / 复习课时）；测验、里程碑、试卷没有课时，
 *   完成页不显示「下一课」；
 * - 找不到当前节点、课程学完、节点缺 lessonId 都返回 null。
 */
internal fun nextLessonAfter(tree: NodeTree, currentNodeId: String): NextLesson? {
    val ordered = tree.children(null).flatMap { node ->
        if (node.type == UNIT_TYPE) tree.children(node.id) else listOf(node)
    }
    val current = ordered.indexOfFirst { it.id == currentNodeId }
    if (current < 0) return null
    val next = ordered.drop(current + 1).firstOrNull { tree.stateOf(it.id) is NodeState.Available } ?: return null
    val lessonId = next.payloadLessonId() ?: return null
    return NextLesson(next.id, lessonId)
}

private fun Node.payloadLessonId(): String? =
    (payload["lessonId"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }

private const val UNIT_TYPE = "group"
