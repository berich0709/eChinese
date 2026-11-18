package com.echinese.core.model.content

import com.echinese.core.model.LenientListSerializer
import com.echinese.core.model.LocalizedText
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** 学科：HSK、CSCA 数学…… */
@Serializable
data class Subject(
    val id: String,
    val name: LocalizedText,
    val knowledgeSystemId: String? = null,
)

/**
 * 课程。[kind] 和 [layout] 都是开放集合（字符串）：
 * - kind：main（主线）/ special（专项）/ org（机构班课）/ video ……
 * - layout：path（路径地图）/ list / grid / schedule ……，由 CourseLayout 插件渲染
 */
@Serializable
data class Course(
    val id: String,
    val subjectId: String,
    val kind: String,
    val layout: String,
    val title: LocalizedText,
    val level: String? = null,
    val description: LocalizedText? = null,
    val version: Int = 1,
    /** 课程卡片上显示的统计，如单元数、课时数。 */
    val unitCount: Int = 0,
    val lessonCount: Int = 0,
    /** 解锁这门课需要的权益 offer；为空表示免费。是否已拥有用 [com.echinese.core.model.commerce.covers] 判断。 */
    val offerIds: List<String> = emptyList(),
)

/**
 * 课程树里的一个节点。[type] 是开放集合：group / lesson / checkpoint / review / paper / milestone ……
 * [id] 永不复用；删除或合并节点时由服务端提供进度迁移。
 */
@Serializable
data class Node(
    val id: String,
    val type: String,
    val parentId: String? = null,
    val order: Int = 0,
    val title: LocalizedText = LocalizedText.Empty,
    /** 节点类型自己的数据，由对应的 NodePlugin 解析（例如 lesson 节点的 lessonId、paper 节点的 paperId）。 */
    val payload: JsonObject = JsonObject(emptyMap()),
    /** 离线完成本节点后可以先行解锁的节点（乐观进度），联网后以服务端状态为准。 */
    val unlockHints: List<String> = emptyList(),
)

object NodeListSerializer : LenientListSerializer<Node>(Node.serializer())

/** 课程树：节点 + 服务端算好的每个节点的状态。 */
@Serializable
data class NodeTree(
    val courseId: String,
    val version: Int = 1,
    @Serializable(with = NodeListSerializer::class)
    val nodes: List<Node> = emptyList(),
    val states: Map<String, NodeState> = emptyMap(),
) {
    fun children(parentId: String?): List<Node> = nodes.filter { it.parentId == parentId }.sortedBy { it.order }
    fun stateOf(nodeId: String): NodeState = states[nodeId] ?: NodeState.Locked(LockReason.Prerequisite)
}
