package com.echinese.core.data.study

import com.echinese.core.model.account.LocalOwner

/*
 * 本机学习数据的归属键（AU-4）。
 *
 * 游客沿用升级前不带前缀的键，老数据自然归游客；登录账号的数据统一加 `u/<owner>/` 前缀，
 * 换账号 / 退出后读不到别人的数据，也不会删掉别人的数据。
 */

private const val OWNER_PREFIX = "u/"

/** 当前 owner 的键前缀；游客为空串（沿用老键）。 */
internal fun ownerKeyPrefix(owner: String): String =
    if (owner == LocalOwner.GUEST) "" else "$OWNER_PREFIX$owner/"

/** 把整机共用的键映射成 owner 自己的键；游客得到原键。 */
internal fun ownerScopedKey(owner: String, key: String): String = ownerKeyPrefix(owner) + key

/**
 * [raw] 是不是 [owner] 的按 owner 隔离的键（`study.*` / `score:*` / 视频续播位置）：
 * 游客只看不带前缀的老键，账号只看 `u/<owner>/` 前缀下的键。
 */
internal fun isOwnerScopedKey(raw: String, owner: String): Boolean {
    val prefix = ownerKeyPrefix(owner)
    if (prefix.isEmpty()) return isOwnedKey(raw)
    return raw.startsWith(prefix) && isOwnedKey(raw.removePrefix(prefix))
}
