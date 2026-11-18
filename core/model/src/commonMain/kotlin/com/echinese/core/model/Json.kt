package com.echinese.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder

/**
 * 全工程统一的 JSON 配置。
 * - 忽略不认识的字段：服务端加字段不会让老客户端崩溃；
 * - 不输出默认值和 null：上报和缓存体积更小。
 */
val EJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = false
    isLenient = true
}

/**
 * 容错列表：逐个解析元素，坏掉的元素被丢弃（并记录到 [ParseIssues]），其余照常使用。
 * 用在课程节点、课时步骤、试卷题目这类「一个坏元素不应该让整页失败」的地方。
 */
open class LenientListSerializer<T>(private val element: KSerializer<T>) : KSerializer<List<T>> {
    private val delegate = ListSerializer(element)
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): List<T> {
        val json = decoder as? JsonDecoder ?: return delegate.deserialize(decoder)
        val array = json.decodeJsonElement() as? JsonArray ?: return emptyList()
        return array.mapIndexedNotNull { index, item ->
            runCatching { json.json.decodeFromJsonElement(element, item) }
                .onFailure { ParseIssues.report("${descriptor.serialName}[$index]: ${it.message}") }
                .getOrNull()
        }
    }

    override fun serialize(encoder: Encoder, value: List<T>) = delegate.serialize(encoder, value)
}

/** 解析时被丢弃的元素记录。数据层可以定期取出上报，便于发现内容问题。 */
object ParseIssues {
    private val issues = ArrayDeque<String>()
    private const val LIMIT = 50

    fun report(message: String) {
        if (issues.size >= LIMIT) issues.removeFirst()
        issues.addLast(message)
    }

    fun drain(): List<String> = issues.toList().also { issues.clear() }
}

/**
 * 用 "kind" 字段区分子类型的封闭集合序列化器（节点状态、锁定原因、判分结果）。
 * - 写出时自动加上 "kind"；
 * - 读入时按 "kind" 选子类型，不认识的 kind 解析为 [unknown]（降级，不崩溃）。
 */
open class KindSerializer<T : Any>(
    serialName: String,
    private val kinds: Map<String, KSerializer<out T>>,
    private val kindOf: (T) -> String,
    private val unknown: T,
) : KSerializer<T> {
    override val descriptor: SerialDescriptor = kotlinx.serialization.descriptors.buildClassSerialDescriptor(serialName)

    override fun deserialize(decoder: Decoder): T {
        val json = decoder as JsonDecoder
        val element = json.decodeJsonElement() as? kotlinx.serialization.json.JsonObject ?: return unknown
        val kind = (element["kind"] as? kotlinx.serialization.json.JsonPrimitive)?.content
        val serializer = kinds[kind] ?: return unknown
        return runCatching { json.json.decodeFromJsonElement(serializer, element) }.getOrElse { unknown }
    }

    @Suppress("UNCHECKED_CAST")
    override fun serialize(encoder: Encoder, value: T) {
        val json = encoder as kotlinx.serialization.json.JsonEncoder
        val kind = kindOf(value)
        val serializer = kinds.getValue(kind) as KSerializer<T>
        val body = json.json.encodeToJsonElement(serializer, value) as? kotlinx.serialization.json.JsonObject
            ?: kotlinx.serialization.json.JsonObject(emptyMap())
        json.encodeJsonElement(kotlinx.serialization.json.JsonObject(mapOf("kind" to kotlinx.serialization.json.JsonPrimitive(kind)) + body))
    }
}
