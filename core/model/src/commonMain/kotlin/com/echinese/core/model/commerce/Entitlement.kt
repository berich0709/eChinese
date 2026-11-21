package com.echinese.core.model.commerce

import com.echinese.core.model.LocalizedText
import kotlinx.serialization.Serializable

/**
 * 权益：某人在某段时间可以用某些内容。客户端只认权益，不认付款方式。
 * [scope] 是开放集合：course / node / paper / paper_pack / feature / quota ……
 * [source] 是开放集合：redeem_code / org / play_billing / app_store / trial / gift ……
 */
@Serializable
data class Entitlement(
    val id: String,
    val scope: String,
    val refIds: List<String> = emptyList(),
    val source: String,
    val startMs: Long? = null,
    val endMs: Long? = null,
    val offlineGraceDays: Int = 14,
)

/** 可以购买或兑换的东西（解锁面板展示）。[provider] 对应 PaymentProvider 的 type。 */
@Serializable
data class Offer(
    val id: String,
    val title: LocalizedText,
    val benefits: List<LocalizedText> = emptyList(),
    val providers: List<String> = emptyList(),
    val priceText: String? = null,
)

/** 要检查权益的内容。 */
@Serializable
data class ContentRef(val scope: String, val id: String)

/** 权益检查结果。 */
sealed interface Access {
    data object Granted : Access
    data class Locked(val offers: List<Offer>) : Access
    data object OfflineExpired : Access
}

/**
 * 通配权益的 scope：覆盖全部内容。开发 / 演示阶段「先把内容做全、最后做权限隔离」用（讨论记录第 24 轮），
 * 正式权限隔离时由服务端不再下发即可，客户端不用改。
 */
const val ALL_SCOPE = "*"

/**
 * 是否已拥有某项内容：任一权益的 scope 与 [ref] 一致（或为 [ALL_SCOPE]）、refIds 包含 ref.id（refIds 为空表示整个 scope），且在有效期内。
 * 离线宽限期由 EntitlementChecker 处理，这里只看时间窗。
 */
fun List<Entitlement>.covers(ref: ContentRef, nowMs: Long): Boolean = any { e ->
    (e.scope == ref.scope || (e.scope == ALL_SCOPE && e.refIds.isEmpty())) &&
        (e.refIds.isEmpty() || ref.id in e.refIds) &&
        (e.startMs == null || nowMs >= e.startMs) &&
        (e.endMs == null || nowMs < e.endMs)
}
