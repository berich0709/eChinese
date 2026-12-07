package com.echinese.app.push

import cn.jpush.android.api.CustomMessage
import cn.jpush.android.api.NotificationMessage

/**
 * 极光的消息对象 → 统一消息 Map（sop/23：type / title / body / route，交给 shell 的 parsePushMessage）。
 *
 * 附加字段是 JSON 字符串（[pushExtrasToMap] 解析）；extras 里没有标题 / 正文时退回极光通知栏上的文案，
 * 保证和 FCM 的 data 消息行为一致（标题为空时 shell 用正文，两者都为空则忽略）。
 */
internal fun CustomMessage.toPushData(): Map<String, String> =
    pushData(pushExtrasToMap(extra), fallbackTitle = title, fallbackBody = message)

/** 通知的 extras（极光后台「附加字段」）优先；没有时用通知栏的标题 / 正文。 */
internal fun NotificationMessage.toPushData(): Map<String, String> =
    pushData(pushExtrasToMap(notificationExtras), fallbackTitle = notificationTitle, fallbackBody = notificationContent)

private fun pushData(
    extras: Map<String, String>,
    fallbackTitle: String?,
    fallbackBody: String?,
): Map<String, String> {
    val title = extras["title"].orEmpty().ifBlank { fallbackTitle.orEmpty().trim() }
    val body = extras["body"].orEmpty().ifBlank { fallbackBody.orEmpty().trim() }
    return buildMap {
        putAll(extras)
        if (title.isNotEmpty()) put("title", title)
        if (body.isNotEmpty()) put("body", body)
    }
}
