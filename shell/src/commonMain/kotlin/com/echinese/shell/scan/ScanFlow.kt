package com.echinese.shell.scan

import com.echinese.core.data.api.JoinResult
import com.echinese.core.data.api.RedeemResult
import com.echinese.core.data.api.Repositories
import com.echinese.core.model.route.Route
import com.echinese.shell.links.LinkRouter

/** 扫码 / 手动输入一个字符串之后的动作。界面只根据它导航或提示，不重复业务判断。 */
sealed interface ScanAction {
    /** 是链接或码解析出的普通页面：返回上一页后再进入。 */
    data class Go(val route: Route) : ScanAction

    /** 班级码或 join 链接加入成功。 */
    data object Joined : ScanAction

    /** 兑换码或 redeem 链接兑换成功。 */
    data object Redeemed : ScanAction

    /** 不是链接，也不是有效班级码 / 兑换码。 */
    data object Invalid : ScanAction
}

/**
 * 扫码页的处理逻辑：输入字符串 → [ScanAction]。
 *
 * 先交给 H-02 的 [LinkRouter] 解析；不是链接时按「码」处理：先尝试加入班级，再尝试兑换，
 * 都失败才算无效。这里不碰导航、Toast 和界面状态，便于单测。
 */
class ScanFlow(
    private val repos: Repositories,
    private val links: LinkRouter,
) {
    suspend fun handle(raw: String): ScanAction {
        val text = raw.trim()
        if (text.isEmpty()) return ScanAction.Invalid

        val route = links.route(text)
        if (route != null) return routeAction(route)

        if (repos.classes.join(text) is JoinResult.Joined) return ScanAction.Joined
        if (repos.entitlements.redeem(text) is RedeemResult.Success) return ScanAction.Redeemed
        return ScanAction.Invalid
    }

    /** 链接解析成功后的动作：join / redeem 由本页执行，其余页面直接交给导航。 */
    private suspend fun routeAction(route: Route): ScanAction = when (route) {
        is Route.JoinClassRoute ->
            if (repos.classes.join(route.code) is JoinResult.Joined) ScanAction.Joined else ScanAction.Invalid

        is Route.RedeemRoute ->
            if (repos.entitlements.redeem(route.code) is RedeemResult.Success) ScanAction.Redeemed else ScanAction.Invalid

        else -> ScanAction.Go(route)
    }
}
