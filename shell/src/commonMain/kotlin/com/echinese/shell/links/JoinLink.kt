package com.echinese.shell.links

import com.echinese.core.model.ext.RouteHandler
import com.echinese.core.model.route.Route

/** `join/<班级码>`：班级码转大写并去掉首尾空白。 */
internal object JoinLinkHandler : RouteHandler {
    override fun match(uri: String): Route? {
        val target = LinkUri.parse(uri) ?: return null
        if (!target.matches(PATH, SEGMENTS)) return null
        return Route.JoinClassRoute(target.segments[1].uppercase())
    }

    private const val PATH = "join"
    private const val SEGMENTS = 2
}
