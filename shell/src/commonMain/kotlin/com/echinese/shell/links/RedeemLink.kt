package com.echinese.shell.links

import com.echinese.core.model.ext.RouteHandler
import com.echinese.core.model.route.Route

/** `redeem/<兑换码>`：兑换码转大写并去掉首尾空白。 */
internal object RedeemLinkHandler : RouteHandler {
    override fun match(uri: String): Route? {
        val target = LinkUri.parse(uri) ?: return null
        if (!target.matches(PATH, SEGMENTS)) return null
        return Route.RedeemRoute(target.segments[1].uppercase())
    }

    private const val PATH = "redeem"
    private const val SEGMENTS = 2
}
