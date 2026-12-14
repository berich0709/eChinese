package com.echinese.core.data.learn

import com.echinese.core.data.api.LearnContentApi

/**
 * [LearnContentApi] 实现内部的可选能力（RB-7 / P0-6）：同一 contentVersion 重发（contentHash 变了）时，
 * 丢掉自己按 packId@contentVersion 保存的清单缓存，下一次 manifest 重新向网络取。
 *
 * 只读契约 api/Api.kt 的 [LearnContentApi] 不加方法；没有这个能力的实现（安装包 / 测试假实现）
 * 在重发路径上不需要做任何事。
 */
internal interface LearnManifestInvalidator {
    /** 让 [packId]@[contentVersion] 的清单缓存失效。 */
    fun invalidateManifest(packId: String, contentVersion: String)
}

/** 通知远端实现丢掉该 key 的清单缓存；实现没有这个能力时什么都不做。 */
internal fun LearnContentApi.invalidateManifestCache(packId: String, contentVersion: String) {
    (this as? LearnManifestInvalidator)?.invalidateManifest(packId, contentVersion)
}
