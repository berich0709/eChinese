package com.echinese.shell.links

import com.echinese.core.model.ext.RouteHandler
import com.echinese.core.model.route.Route

/** `course/<courseId>`：ID 原样保留大小写，只去掉首尾空白。 */
internal object CourseLinkHandler : RouteHandler {
    override fun match(uri: String): Route? {
        val target = LinkUri.parse(uri) ?: return null
        if (!target.matches(PATH, SEGMENTS)) return null
        return Route.CourseRoute(target.segments[1])
    }

    private const val PATH = "course"
    private const val SEGMENTS = 2
}
