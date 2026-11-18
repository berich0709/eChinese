package com.echinese.core.data.learning

import com.echinese.core.data.db.Learning_event
import com.echinese.core.model.EJson
import com.echinese.core.model.learning.EventContext
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.score.ScoreResult
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * contextJson 的载荷：EventContext 的字段 + 6.1 表没有单列的字段（stepType / durationMs / knowledge / extra）。
 * 这些字段整体序列化进 contextJson，读出时完整还原；response / result 各用自己的 JSON 列。
 */
@Serializable
private data class StoredContext(
    val source: String,
    val id: String,
    val courseId: String? = null,
    val stepType: String? = null,
    val durationMs: Long? = null,
    val knowledge: List<String> = emptyList(),
    val extra: JsonObject? = null,
)

/** LearningEvent ⇄ learning_event 行的 JSON 编码。JSON 解析失败时不崩溃，尽量降级还原。 */
internal object LearningEventCodec {
    fun contextJson(event: LearningEvent): String = EJson.encodeToString(
        StoredContext.serializer(),
        StoredContext(
            source = event.context.source,
            id = event.context.id,
            courseId = event.context.courseId,
            stepType = event.stepType,
            durationMs = event.durationMs,
            knowledge = event.knowledge,
            extra = event.extra,
        ),
    )

    fun responseJson(response: JsonObject?): String? = response?.toString()

    fun resultJson(result: ScoreResult?): String? =
        result?.let { EJson.encodeToString(ScoreResult.serializer(), it) }

    fun toEvent(row: Learning_event): LearningEvent {
        val stored = decodeContext(row)
        return LearningEvent(
            id = row.id,
            atMs = row.ts,
            kind = row.kind,
            context = EventContext(source = stored.source, id = stored.id, courseId = stored.courseId),
            itemId = row.itemId,
            itemVersion = row.itemVersion?.toInt(),
            stepType = stored.stepType,
            response = decodeResponse(row.responseJson),
            result = decodeResult(row.resultJson),
            durationMs = stored.durationMs,
            knowledge = stored.knowledge,
            extra = stored.extra,
        )
    }

    private fun decodeContext(row: Learning_event): StoredContext =
        runCatching { EJson.decodeFromString(StoredContext.serializer(), row.contextJson) }
            .getOrElse { StoredContext(source = UNKNOWN_SOURCE, id = row.id) }

    private fun decodeResponse(json: String?): JsonObject? = json?.let {
        runCatching { EJson.parseToJsonElement(it) as? JsonObject }.getOrNull()
    }

    private fun decodeResult(json: String?): ScoreResult? = json?.let {
        runCatching { EJson.decodeFromString(ScoreResult.serializer(), it) }.getOrNull()
    }

    private const val UNKNOWN_SOURCE = "unknown"
}
