package com.echinese.core.data.net

import com.echinese.core.data.api.RealtimeEvent
import com.echinese.core.model.EJson
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

/**
 * 解析后的单帧 SSE 原始数据（遵循 WHATWG Server-Sent Events 规范）。
 */
internal data class SseFrame(
    val event: String?,
    val data: String,
    val id: String?,
    val retryMs: Long?,
)

/**
 * 纯函数式状态机 SSE 行解析器（独立可单测，零平台依赖）：
 *
 * - 支持 `event:`、`data:`（多行按 `\n` 拼接）、`id:`、`retry:`；
 * - 跳过 `:` 开头的注释心跳行（如 `: ping`）；
 * - 按空行分帧输出 [SseFrame]，流结束时可调用 [finish] 冲刷尾帧。
 */
internal class SseParser {
    private var eventName: String? = null
    private var eventId: String? = null
    private var frameRetryMs: Long? = null
    private var hasData = false
    private val dataLines = mutableListOf<String>()

    /** 上一次由服务端 `retry:` 指令更新的重连间隔（毫秒）。 */
    var lastRetryMs: Long? = null
        private set

    /** 喂入不含 `\n` 的一行文本（自动剥离尾随 `\r`）；遇到空行分帧时返回 [SseFrame]，否则返回 null。 */
    fun feedLine(rawLine: String): SseFrame? {
        val line = rawLine.trimEnd('\r')
        if (line.isEmpty()) return flush()
        if (line.startsWith(':')) return null
        val colon = line.indexOf(':')
        val field: String
        val value: String
        if (colon < 0) {
            field = line
            value = ""
        } else {
            field = line.substring(0, colon)
            val after = line.substring(colon + 1)
            value = if (after.startsWith(' ')) after.substring(1) else after
        }
        when (field) {
            "event" -> eventName = value
            "data" -> {
                hasData = true
                dataLines += value
            }
            "id" -> if ('\u0000' !in value) eventId = value
            "retry" -> parseNonNegativeDigits(value)?.let { ms ->
                frameRetryMs = ms
                lastRetryMs = ms
            }
        }
        return null
    }

    /** 流 EOF 时冲刷未以空行结尾的残留帧（若有）。 */
    fun finish(): SseFrame? = flush()

    /** 重置解析器缓冲（用于新连接）。 */
    fun reset() {
        eventName = null
        eventId = null
        frameRetryMs = null
        hasData = false
        dataLines.clear()
    }

    private fun flush(): SseFrame? {
        val emit = hasData || eventName != null
        val frame = if (emit) {
            SseFrame(
                event = eventName?.takeIf { it.isNotEmpty() },
                data = dataLines.joinToString("\n"),
                id = eventId,
                retryMs = frameRetryMs,
            )
        } else {
            null
        }
        eventName = null
        eventId = null
        frameRetryMs = null
        hasData = false
        dataLines.clear()
        return frame
    }
}

/**
 * 将解析后的 [SseFrame] 映射为领域事件 [RealtimeEvent]：
 * - `connected` -> [RealtimeEvent.Connected]
 * - `reconnect` -> [RealtimeEvent.Reconnect]
 * - `server_shutdown` -> [RealtimeEvent.ServerShutdown]
 * - `session_revoked` -> [RealtimeEvent.SessionRevoked]
 * - 其余业务事件 -> [RealtimeEvent.Signal]
 */
internal fun SseFrame.toRealtimeEvent(): RealtimeEvent? {
    val name = event?.trim().orEmpty()
    if (name.isEmpty() && data.isEmpty()) return null
    return when (name) {
        EVENT_CONNECTED -> RealtimeEvent.Connected
        EVENT_RECONNECT -> {
            val payload = parseJsonObjectOrNull(data)
            val retry = retryMs ?: payload?.longField("retryMs")
            RealtimeEvent.Reconnect(retryMs = retry)
        }
        EVENT_SERVER_SHUTDOWN -> RealtimeEvent.ServerShutdown
        EVENT_SESSION_REVOKED -> {
            val payload = parseJsonObjectOrNull(data)
            RealtimeEvent.SessionRevoked(
                sessionId = payload?.stringField("sessionId"),
                reason = payload?.stringField("reason"),
            )
        }
        else -> RealtimeEvent.Signal(
            event = name.ifEmpty { DEFAULT_EVENT_NAME },
            data = data,
            id = id,
        )
    }
}

private fun parseNonNegativeDigits(raw: String): Long? {
    if (raw.isEmpty() || !raw.all { it in '0'..'9' }) return null
    return raw.toLongOrNull()
}

private fun parseJsonObjectOrNull(raw: String): JsonObject? {
    val trimmed = raw.trim()
    if (!trimmed.startsWith('{')) return null
    return runCatching { EJson.parseToJsonElement(trimmed) as? JsonObject }.getOrNull()
}

private fun JsonObject.stringField(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

private fun JsonObject.longField(key: String): Long? =
    (this[key] as? JsonPrimitive)?.longOrNull

private const val EVENT_CONNECTED = "connected"
private const val EVENT_RECONNECT = "reconnect"
private const val EVENT_SERVER_SHUTDOWN = "server_shutdown"
private const val EVENT_SESSION_REVOKED = "session_revoked"
private const val DEFAULT_EVENT_NAME = "message"
