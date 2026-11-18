package com.echinese.engine.scoring.rules.pending

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 待出分工单号：真实环境由服务端下发，客户端规则这里优先用规则参数里的 `ticket`，
 * 否则用 spec + response 的内容指纹生成一个稳定的工单号。
 *
 * 同一个作答重复判分会得到同一个工单号，数据层可以据此去重、匹配回填；
 * 不同作答的工单号不同，避免把分数回填到别的题上。
 */
internal fun pendingTicket(prefix: String, spec: JsonObject, response: JsonObject): String {
    val explicit = (spec["ticket"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
    if (explicit != null) return explicit
    return "$prefix-${fingerprint(spec.toString() + '\u0000' + response)}"
}

/** FNV-1a 32 位摘要；不依赖平台 API，commonMain 可用。 */
private fun fingerprint(text: String): String {
    var hash = 0x811c9dc5u
    for (ch in text) {
        hash = (hash xor ch.code.toUInt()) * 0x01000193u
    }
    return hash.toString(16).padStart(8, '0')
}
