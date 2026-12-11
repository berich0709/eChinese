package com.echinese.shell

/*
 * 推送数据消息 → 应用内 Toast（sop/23）。从 AppGraph 拆出来只为控制单文件行数。
 * 未知 type 降级为 [PUSH_TYPE_UNKNOWN]，不抛异常。
 */

/** 前台推送提示：title 由服务端下发（不是界面文案）；[route] 能解析成导航目标时 Toast 才可点。 */
data class PushToast(val id: Long, val title: String, val route: String? = null)

/** FCM 数据消息（type / title / body / route）。未知 type 降级为 [PUSH_TYPE_UNKNOWN]，不抛异常。 */
internal data class PushMessage(val type: String, val title: String, val body: String, val route: String?)

internal const val PUSH_TYPE_UNKNOWN: String = "unknown"

private val PUSH_TYPES: Set<String> = setOf("review_due", "weekly_report", "notice")

/** 解析 FCM data：标题为空时用正文；两者都为空的消息忽略（不弹空 Toast）。 */
internal fun parsePushMessage(data: Map<String, String>): PushMessage? {
    val title = data["title"].orEmpty().trim()
    val body = data["body"].orEmpty().trim()
    if (title.isEmpty() && body.isEmpty()) return null
    val rawType = data["type"].orEmpty().trim()
    return PushMessage(
        type = if (rawType in PUSH_TYPES) rawType else PUSH_TYPE_UNKNOWN,
        title = title.ifEmpty { body },
        body = body,
        route = data["route"]?.trim()?.takeIf { it.isNotEmpty() },
    )
}
