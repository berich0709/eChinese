package com.echinese.feature.commerce.entitlement

import com.echinese.core.platform.api.Clock
import com.echinese.core.data.api.EntitlementRepository
import com.echinese.core.model.commerce.Access
import com.echinese.core.model.commerce.ContentRef
import com.echinese.core.model.commerce.Offer
import com.echinese.core.model.commerce.covers
import com.echinese.core.model.ext.EntitlementChecker

/**
 * 权益检查的仓库实现：读 [entitlements] 的本地缓存，用 `covers()` 判断内容是否在有效期内。
 *
 * [offers] 是未拥有时随 [Access.Locked] 返回的解锁入口。`EntitlementRepository.offers()` 是 suspend，
 * 而 [EntitlementChecker.access] 是同步接口，所以由调用方（shell 组装或测试）预先传入；默认空列表表示
 * 只报告锁定、不提供解锁入口。离线宽限期暂不处理，只按权益的时间窗判断。
 */
class RepoEntitlementChecker(
    private val entitlements: EntitlementRepository,
    private val clock: Clock,
    private val offers: List<Offer> = emptyList(),
) : EntitlementChecker {
    override fun access(ref: ContentRef): Access =
        if (entitlements.entitlements.value.covers(ref, clock.nowMs())) {
            Access.Granted
        } else {
            Access.Locked(offers)
        }
}
