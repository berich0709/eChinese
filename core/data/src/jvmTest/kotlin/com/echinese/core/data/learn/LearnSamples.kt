package com.echinese.core.data.learn

import com.echinese.core.model.EJson
import kotlinx.serialization.json.JsonObject

/** jvmTest 的真实样例（core/data/src/jvmTest/resources/learn-v5，2026-12-14 从预发服务器拉取，包 v5 / 文档 v2 / 字词快照 v2）。 */
internal object LearnSamples {
    const val HSK1 = "cr_acgu4s58pdeq"
    const val HSK2 = "cr_dxm82s37zhxy"
    const val PACK1 = "pack-acgu4s58pdeq"
    const val PACK2 = "pack-dxm82s37zhxy"
    const val VERSION = "0.1.0"

    fun bytes(name: String): ByteArray =
        LearnSamples::class.java.getResourceAsStream("/learn-v5/$name")?.use { it.readBytes() }
            ?: error("missing test resource learn-v5/$name")

    fun text(name: String): String = bytes(name).decodeToString()

    fun document(packId: String): CourseDocument =
        EJson.decodeFromString(CourseDocument.serializer(), text("$packId-entry.json"))

    fun manifest(packId: String): JsonObject =
        EJson.decodeFromString(JsonObject.serializer(), text("$packId-manifest.json"))

    fun knowledge(packId: String): Map<String, KnowledgeEntry> =
        EJson.decodeFromString(KnowledgeSnapshot.serializer(), text("$packId-knowledge.json")).entries

    /** manifest 里某个制品的期望 sha256（v5：artifacts[role].hash）。 */
    fun artifactHash(packId: String, role: String): String =
        manifest(packId).learnArtifactHash(role) ?: error("manifest $packId missing $role hash")

    /** 媒体地址：与 HttpLearnContentApi.mediaUrl 相同形状。 */
    fun mediaUrl(packId: String, version: String = VERSION): (String) -> String =
        { assetId -> "https://cdn.test/v1/delivery/packs/$packId/versions/$version/media/$assetId" }
}
