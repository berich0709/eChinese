package com.echinese.app.push

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 推送附加字段解析（sop/23 的统一消息格式：type / title / body / route）。
 *
 * 极光的自定义消息（CustomMessage.extra）与通知（NotificationMessage.notificationExtras）都把附加字段
 * 放在一个 JSON 字符串里；解析结果直接交给 shell 的 parsePushMessage（FCM 的 data 本来就是键值对）。
 * 不是 JSON、不是对象或值不是标量都按「没有该字段」降级，不抛异常（服务端下发的内容不可信）。
 */
internal fun pushExtrasToMap(extras: String?): Map<String, String> {
    if (extras.isNullOrBlank()) return emptyMap()
    val json = runCatching { Json.parseToJsonElement(extras) as? JsonObject }.getOrNull() ?: return emptyMap()
    return buildMap {
        for ((key, value) in json) {
            // 嵌套对象 / 数组不是统一消息格式的字段（type / title / body / route 都是字符串），跳过。
            val primitive = value as? JsonPrimitive ?: continue
            put(key, primitive.content)
        }
    }
}

/**
 * 极光消息 → 统一消息 Map（PU-2 ②）：附加字段（JSON 字符串）解析后，标题 / 正文缺失时退回通知栏上的文案。
 *
 * 极光的自定义消息与通知都走这一个转换，交给 shell 的 parsePushMessage（与 FCM 的 data 消息一致）。
 * 放在 main 而不是 jpush 变体，是为了让变体无关的单测直接覆盖这段纯逻辑。
 */
internal fun pushData(
    extras: String?,
    fallbackTitle: String?,
    fallbackBody: String?,
): Map<String, String> {
    val fields = pushExtrasToMap(extras)
    val title = fields["title"].orEmpty().ifBlank { fallbackTitle.orEmpty().trim() }
    val body = fields["body"].orEmpty().ifBlank { fallbackBody.orEmpty().trim() }
    return buildMap {
        putAll(fields)
        if (title.isNotEmpty()) put("title", title)
        if (body.isNotEmpty()) put("body", body)
    }
}
