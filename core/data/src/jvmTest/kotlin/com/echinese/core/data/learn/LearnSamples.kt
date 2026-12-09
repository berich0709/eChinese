package com.echinese.core.data.learn

import com.echinese.core.model.EJson
import kotlinx.serialization.json.JsonObject

/** jvmTest 的真实样例（core/data/src/jvmTest/resources/learn，2026-12-09 从预发服务器拉取）。 */
internal object LearnSamples {
    const val HSK1 = "cr_svfjs1j13l0v"
    const val HSK2 = "cr_hepuhhurgxgh"
    const val PACK1 = "pack-svfjs1j13l0v"
    const val PACK2 = "pack-hepuhhurgxgh"
    const val VERSION = "0.1.0"

    fun bytes(name: String): ByteArray =
        LearnSamples::class.java.getResourceAsStream("/learn/$name")?.use { it.readBytes() }
            ?: error("missing test resource learn/$name")

    fun text(name: String): String = bytes(name).decodeToString()

    fun document(packId: String): CourseDocument =
        EJson.decodeFromString(CourseDocument.serializer(), text("$packId-entry.json"))

    fun manifest(packId: String): JsonObject =
        EJson.decodeFromString(JsonObject.serializer(), text("$packId-manifest.json"))

    fun knowledge(packId: String): Map<String, KnowledgeEntry> =
        EJson.decodeFromString(KnowledgeSnapshot.serializer(), text("$packId-knowledge.json")).entries

    /** 媒体地址：与 HttpLearnContentApi.mediaUrl 相同形状。 */
    fun mediaUrl(packId: String, version: String = VERSION): (String) -> String =
        { assetId -> "https://cdn.test/v1/delivery/packs/$packId/versions/$version/media/$assetId" }
}
