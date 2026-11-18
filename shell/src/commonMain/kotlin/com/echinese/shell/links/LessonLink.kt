package com.echinese.shell.links

import com.echinese.core.model.ext.RouteHandler
import com.echinese.core.model.route.Route

/** `lesson/<courseId>/<nodeId>/<lessonId>`：三段 ID 原样保留大小写，只去掉首尾空白。 */
internal object LessonLinkHandler : RouteHandler {
    override fun match(uri: String): Route? {
        val target = LinkUri.parse(uri) ?: return null
        if (!target.matches(PATH, SEGMENTS)) return null
        return Route.LessonRoute(
            courseId = target.segments[1],
            nodeId = target.segments[2],
            lessonId = target.segments[3],
        )
    }

    private const val PATH = "lesson"
    private const val SEGMENTS = 4
}
