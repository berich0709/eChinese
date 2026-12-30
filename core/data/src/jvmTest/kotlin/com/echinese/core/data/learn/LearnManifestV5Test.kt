package com.echinese.core.data.learn

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.withDatabase
import com.echinese.core.data.net.HttpLearnContentApi
import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * CT-9 ①④：v5 清单校验（kind / visibility / 缺 entry / 只允许 entry·knowledge / documentId 一致），
 * 以及 content_blob 里旧的 v4 清单 / v1 文档 / v1 字词快照被丢弃后重新拉取。
 */
class LearnManifestV5Test {

    private val apiConfig = ApiConfig(baseUrl = "https://api.test")

    @Test
    fun v5样例清单通过校验_v4清单被拒() {
        val manifest = LearnSamples.manifest(LearnSamples.PACK1)
        assertTrue(manifest.supportsLearnClient())
        assertFalse(
            JsonObject(
                manifest + mapOf(
                    "schemaVersion" to JsonPrimitive(4),
                    "contentSchemaVersion" to JsonPrimitive(1),
                ),
            ).supportsLearnClient(),
        )
    }

    @Test
    fun kind不是course时整课被拒() = runTest {
        val server = LearnSampleServer().apply {
            manifestOverride = manifestText { it["kind"] = JsonPrimitive("paper") }
        }
        assertRejected(server)
    }

    @Test
    fun visibility不是public时整课被拒() = runTest {
        val server = LearnSampleServer().apply {
            manifestOverride = manifestText { it["visibility"] = JsonPrimitive("private") }
        }
        assertRejected(server)
    }

    @Test
    fun 缺少entry制品时整课被拒() = runTest {
        val server = LearnSampleServer().apply {
            manifestOverride = manifestText { it["artifacts"] = artifactsWithout("entry") }
        }
        assertRejected(server)
    }

    @Test
    fun 含主观写作题课程的full制品清单通过校验_非课程制品paper被拒() = runTest {
        val withFull = EJson.parseToJsonElement(
            manifestText { map ->
                val artifacts = (map["artifacts"] as JsonArray).toMutableList()
                artifacts += JsonObject(
                    mapOf(
                        "role" to JsonPrimitive("full"),
                        "path" to JsonPrimitive("full.json"),
                        "hash" to JsonPrimitive("sha256:" + "1".repeat(64)),
                        "bytes" to JsonPrimitive(128),
                    ),
                )
                map["artifacts"] = JsonArray(artifacts)
            },
        ) as JsonObject
        assertTrue(withFull.supportsLearnClient())

        val server = LearnSampleServer().apply {
            manifestOverride = manifestText { map ->
                val artifacts = (map["artifacts"] as JsonArray).toMutableList()
                artifacts += JsonObject(
                    mapOf(
                        "role" to JsonPrimitive("paper"),
                        "path" to JsonPrimitive("paper.json"),
                        "hash" to JsonPrimitive("sha256:" + "0".repeat(64)),
                        "bytes" to JsonPrimitive(1),
                    ),
                )
                map["artifacts"] = JsonArray(artifacts)
            }
        }
        assertRejected(server)
    }

    @Test
    fun documentId与目录courseId不一致时整课被拒() = runTest {
        val server = LearnSampleServer().apply {
            manifestOverride = manifestText { it["documentId"] = JsonPrimitive("cr_other") }
        }
        assertRejected(server)
    }

    @Test
    fun entry的id与manifest的documentId不一致时整课被拒() = runTest {
        val entry = JsonObject(
            EJson.parseToJsonElement(LearnSamples.text("${LearnSamples.PACK1}-entry.json")) as JsonObject
                + ("id" to JsonPrimitive("cr_other")),
        )
        val text = EJson.encodeToString(JsonObject.serializer(), entry)
        val hash = "sha256:" + sha256Hex(text.encodeToByteArray())
        val server = LearnSampleServer().apply {
            entryOverride = text
            manifestOverride = manifestText { map ->
                map["artifacts"] = updateArtifactHash(map["artifacts"] as JsonArray, "entry", hash)
            }
        }
        assertRejected(server)
    }

    @Test
    fun 旧的v4缓存清单与v1文档和v1字词快照被丢弃后重新拉取() = runTest {
        withDatabase { db ->
            seedCache(db, KIND_LEARN_MANIFEST, LearnSamples.PACK1, LearnSamples.VERSION, v4Manifest())
            seedCache(db, KIND_LEARN_ENTRY, LearnSamples.PACK1, LearnSamples.VERSION, v1Entry())
            seedCache(db, KIND_LEARN_KNOWLEDGE, LearnSamples.PACK1, LearnSamples.VERSION, v1Knowledge())

            val server = LearnSampleServer()
            val content = content(server, db)
            val outline = content.course(LearnSamples.HSK1) ?: error("no outline")
            assertEquals(2, outline.units.size)
            assertTrue(server.countRequests("/entry") > 0, "旧 v1 文档缓存不能被使用，要重新拉取")

            val lesson = content.lesson("ls_h1l100000000") ?: error("no lesson")
            assertTrue(server.countRequests("/knowledge") > 0, "旧 v1 字词快照缓存不能被使用，要重新拉取")
            assertTrue(
                lesson.sections.flatMap { it.items }.any { step ->
                    (step.payload["blocks"] as? JsonArray)?.any { block ->
                        (block as? JsonObject)?.string("kind") == "entry"
                    } == true
                },
            )
        }
    }

    @Test
    fun 清单没有knowledge制品时不请求字词快照() = runTest {
        withDatabase { db ->
            val server = LearnSampleServer().apply {
                manifestOverride = manifestText { it["artifacts"] = artifactsWithout("knowledge") }
            }
            val content = content(server, db)
            val lesson = content.lesson("ls_h1l100000000") ?: error("no lesson")
            assertEquals(0, server.countRequests("/knowledge"))
            assertTrue(
                lesson.sections.flatMap { it.items }.none { step ->
                    (step.payload["blocks"] as? JsonArray)?.any { block ->
                        (block as? JsonObject)?.string("kind") == "entry"
                    } == true
                },
            )
        }
    }

    private suspend fun assertRejected(server: LearnSampleServer) {
        val content = content(server, db = null)
        assertFailsWith<LearnContentException> { content.course(LearnSamples.HSK1) }
    }

    private fun content(server: LearnSampleServer, db: EchineseDb?): LearnCourseContent = LearnCourseContent(
        remote = HttpLearnContentApi(apiConfig, server.engine),
        fallback = MockContentApi(),
        db = db,
        localSlots = mapOf("1/exam" to LearnSamples.HSK1),
        uiLang = { Langs.ZH },
    )

    private fun manifestText(edit: (MutableMap<String, JsonElement>) -> Unit): String {
        val map = LearnSamples.manifest(LearnSamples.PACK1).toMutableMap()
        edit(map)
        return EJson.encodeToString(JsonObject.serializer(), JsonObject(map))
    }

    private fun artifactsWithout(role: String): JsonArray {
        val artifacts = LearnSamples.manifest(LearnSamples.PACK1)["artifacts"] as JsonArray
        return JsonArray(
            artifacts.filter { (it as? JsonObject)?.let { obj -> (obj["role"] as? JsonPrimitive)?.content } != role },
        )
    }

    private fun updateArtifactHash(artifacts: JsonArray, role: String, hash: String): JsonArray = JsonArray(
        artifacts.map { element ->
            val obj = element as JsonObject
            if ((obj["role"] as? JsonPrimitive)?.content == role) {
                JsonObject(obj + ("hash" to JsonPrimitive(hash)))
            } else {
                obj
            }
        },
    )

    private fun seedCache(db: EchineseDb, kind: String, packId: String, version: String, json: JsonObject) {
        val id = "$kind:$packId@$version"
        db.contentBlobQueries.put(
            id,
            kind,
            learnVersionInt(version).toLong(),
            EJson.encodeToString(JsonObject.serializer(), json),
            "seed",
            0L,
            0L,
        )
    }

    private fun v4Manifest(): JsonObject = JsonObject(
        LearnSamples.manifest(LearnSamples.PACK1) + mapOf(
            "schemaVersion" to JsonPrimitive(4),
            "contentSchemaVersion" to JsonPrimitive(1),
        ),
    )

    private fun v1Entry(): JsonObject {
        val entry = EJson.parseToJsonElement(LearnSamples.text("${LearnSamples.PACK1}-entry.json")) as JsonObject
        return JsonObject(
            entry - "kind" + mapOf(
                "contentSchemaVersion" to JsonPrimitive(1),
            ),
        )
    }

    private fun v1Knowledge(): JsonObject {
        val knowledge = EJson.parseToJsonElement(
            LearnSamples.text("${LearnSamples.PACK1}-knowledge.json"),
        ) as JsonObject
        return JsonObject(knowledge + mapOf("schemaVersion" to JsonPrimitive(1)))
    }
}
