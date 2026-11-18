package com.echinese.shell.links

import com.echinese.core.model.ext.RouteHandler
import com.echinese.core.model.route.Route

/**
 * 深度链接 / 扫码入口：按注册顺序询问每个 [RouteHandler]，第一个命中即返回。
 *
 * 非法或不认识的链接返回 null，不抛异常；单个 handler 抛出的异常按「未命中」处理，
 * 不阻断后续 handler（第三方的链接实现不应让扫码页崩溃）。
 */
class LinkRouter(private val handlers: List<RouteHandler>) {
    fun route(uri: String): Route? {
        if (uri.isBlank()) return null
        for (handler in handlers) {
            val route = try {
                handler.match(uri)
            } catch (_: Exception) {
                null
            }
            if (route != null) return route
        }
        return null
    }
}

/** 内置链接：join / redeem / course / lesson / paper / assignment。 */
fun builtInLinkHandlers(): List<RouteHandler> = listOf(
    JoinLinkHandler,
    RedeemLinkHandler,
    CourseLinkHandler,
    LessonLinkHandler,
    PaperLinkHandler,
    AssignmentLinkHandler,
)
