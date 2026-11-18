package com.echinese.core.model.content

import com.echinese.core.model.KindSerializer
import kotlinx.serialization.Serializable

/**
 * 节点状态（封闭集合，由服务端算好下发）。JSON 用 "kind" 区分：
 * {"kind":"locked","reason":{"kind":"prerequisite"}} / {"kind":"available"} /
 * {"kind":"in_progress","progress":0.4} / {"kind":"done","stars":3}
 * 不认识的 kind 解析为 [Unknown]（界面按锁定处理），不会崩溃。
 */
@Serializable(with = NodeStateSerializer::class)
sealed interface NodeState {
    @Serializable data class Locked(val reason: LockReason) : NodeState
    @Serializable data object Available : NodeState
    @Serializable data class InProgress(val progress: Float = 0f) : NodeState
    @Serializable data class Done(val stars: Int = 0) : NodeState
    @Serializable data object Unknown : NodeState
}

/** 锁定原因：前置未完成 / 没有权益 / 还没到开放时间。 */
@Serializable(with = LockReasonSerializer::class)
sealed interface LockReason {
    @Serializable data object Prerequisite : LockReason
    @Serializable data class NoEntitlement(val offerIds: List<String> = emptyList()) : LockReason
    @Serializable data class NotYet(val atMs: Long) : LockReason
    @Serializable data object Unknown : LockReason
}

object NodeStateSerializer : KindSerializer<NodeState>(
    serialName = "NodeState",
    kinds = mapOf(
        "locked" to NodeState.Locked.serializer(),
        "available" to NodeState.Available.serializer(),
        "in_progress" to NodeState.InProgress.serializer(),
        "done" to NodeState.Done.serializer(),
        "unknown" to NodeState.Unknown.serializer(),
    ),
    kindOf = {
        when (it) {
            is NodeState.Locked -> "locked"
            NodeState.Available -> "available"
            is NodeState.InProgress -> "in_progress"
            is NodeState.Done -> "done"
            NodeState.Unknown -> "unknown"
        }
    },
    unknown = NodeState.Unknown,
)

object LockReasonSerializer : KindSerializer<LockReason>(
    serialName = "LockReason",
    kinds = mapOf(
        "prerequisite" to LockReason.Prerequisite.serializer(),
        "no_entitlement" to LockReason.NoEntitlement.serializer(),
        "not_yet" to LockReason.NotYet.serializer(),
        "unknown" to LockReason.Unknown.serializer(),
    ),
    kindOf = {
        when (it) {
            LockReason.Prerequisite -> "prerequisite"
            is LockReason.NoEntitlement -> "no_entitlement"
            is LockReason.NotYet -> "not_yet"
            LockReason.Unknown -> "unknown"
        }
    },
    unknown = LockReason.Unknown,
)
