package com.echinese.shell.links

import com.echinese.core.model.ext.RouteHandler
import com.echinese.core.model.route.Route

/** `paper/<paperId>[?mode=practice]`：mode 缺省为考试（exam），其余查询参数忽略。 */
internal object PaperLinkHandler : RouteHandler {
    override fun match(uri: String): Route? {
        val target = LinkUri.parse(uri) ?: return null
        if (!target.matches(PATH, SEGMENTS)) return null
        val mode = target.queryValue(MODE_KEY) ?: DEFAULT_MODE
        return Route.PaperRoute(target.segments[1], mode)
    }

    private const val PATH = "paper"
    private const val SEGMENTS = 2
    private const val MODE_KEY = "mode"
    private const val DEFAULT_MODE = "exam"
}
