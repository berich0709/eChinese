package com.echinese.core.data.progress

import com.echinese.core.data.db.EchineseDb
import com.echinese.core.model.EJson
import com.echinese.core.model.content.NodeState
import com.echinese.core.platform.api.Clock

/*
 * progress_overlay 的读写封装（模块设计 6.1）。
 * 表里没有 courseId：nodeId 在课程树里永不复用，叠加时只取当前树里存在的节点。
 */

internal const val SOURCE_OPTIMISTIC = "optimistic"
internal const val SOURCE_SERVER = "server"

/** 默认时钟只用于没有平台服务的单测 / 预览；生产环境由壳注入。 */
internal fun defaultProgressClock(): Clock =
    Clock { kotlin.time.Clock.System.now().toEpochMilliseconds() }

internal object ProgressOverlay {
    fun put(db: EchineseDb, nodeId: String, state: NodeState, source: String, ts: Long) {
        db.progressOverlayQueries.put(nodeId, encode(state), source, ts)
    }

    /** 读出全部 overlay 状态；损坏的 JSON 跳过，不让一条坏记录影响整棵树。 */
    fun states(db: EchineseDb): Map<String, NodeState> =
        db.progressOverlayQueries.all().executeAsList().mapNotNull { row ->
            decode(row.state)?.let { row.nodeId to it }
        }.toMap()

    fun hasDone(db: EchineseDb): Boolean =
        db.progressOverlayQueries.all().executeAsList().any { decode(it.state) is NodeState.Done }

    fun clear(db: EchineseDb) {
        db.progressOverlayQueries.all().executeAsList().forEach { db.progressOverlayQueries.remove(it.nodeId) }
    }

    fun encode(state: NodeState): String = EJson.encodeToString(NodeState.serializer(), state)

    fun decode(json: String): NodeState? =
        runCatching { EJson.decodeFromString(NodeState.serializer(), json) }.getOrNull()
}
