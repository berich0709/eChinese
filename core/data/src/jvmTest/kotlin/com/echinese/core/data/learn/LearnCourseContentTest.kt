package com.echinese.core.data.learn

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.content.CachedCourseRepository
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.withDatabase
import com.echinese.core.data.net.HttpLearnContentApi
import com.echinese.core.data.study.ContentPlayRepository
import com.echinese.core.data.study.PLAY_DATE
import com.echinese.core.data.study.todayStudy
import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.study.TodayPlan
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 课程来源 LearnCourseContent：选课表、结构转换、缓存命中 / 离线 / 内容变化。
 * 后端接口用 MockEngine 回放 resources/learn-v5 的真实样例。
 */
class LearnCourseContentTest {

    private val apiConfig = ApiConfig(baseUrl = "https://api.test")

    @Test
    fun 选课表按级别和目的产出课程摘要() = runTest {
        withDatabase { db ->
            val server = LearnSampleServer()
            val content = content(
                server,
                db,
                slots = mapOf("1/exam" to LearnSamples.HSK1, "2/exam" to LearnSamples.HSK2),
            )
            val courses = content.courses()
            assertEquals(
                listOf(LearnSamples.HSK1 to 1, LearnSamples.HSK2 to 2),
                courses.map { it.id to it.level },
            )
            assertEquals(listOf("exam", "exam"), courses.map { it.track })
            assertEquals(learnVersionInt(LearnSamples.VERSION), courses.first().version)
            assertEquals("HSK 1 · 问候与自我介绍", courses.first().title[Langs.ZH])

            val repo = CachedCourseRepository(content)
            assertEquals(LearnSamples.HSK1, repo.courseForLevel(1, Purpose.EXAM)?.id)
            // 这一格没课就返回 null，不拿别的目的 / 别的级别顶替（学习页显示「正在制作中」）。
            assertNull(repo.courseForLevel(1, Purpose.WORK))
            assertNull(repo.courseForLevel(3, Purpose.EXAM))
        }
    }

    @Test
    fun 选课表里未发布或下架的课程被跳过() = runTest {
        withDatabase { db ->
            val content = content(LearnSampleServer(), db, slots = mapOf("1/exam" to "cr_missing"))
            assertTrue(content.courses().isEmpty())
        }
    }

    @Test
    fun 没有选课表时没有后端课程() = runTest {
        withDatabase { db ->
            val content = content(LearnSampleServer(), db, slots = emptyMap())
            assertTrue(content.courses().isEmpty())
        }
    }

    @Test
    fun 本地选课表覆盖远端配置() = runTest {
        withDatabase { db ->
            val server = LearnSampleServer()
            val content = LearnCourseContent(
                remote = HttpLearnContentApi(apiConfig, server.engine),
                fallback = MockContentApi(),
                db = db,
                localSlots = mapOf("1/exam" to LearnSamples.HSK1),
                remoteSlots = {
                    mapOf(
                        "1/exam" to LearnSamples.HSK2,
                        "2/work" to LearnSamples.HSK2,
                    )
                },
                uiLang = { Langs.ZH },
            )
            assertEquals(
                listOf(LearnSamples.HSK1, LearnSamples.HSK2),
                content.courses().map { it.id },
            )
            assertEquals(
                listOf("exam", "work"),
                content.courses().map { it.track },
            )
        }
    }

    @Test
    fun 课程大纲与整课结构都能转换() = runTest {
        withDatabase { db ->
            val content = content(LearnSampleServer(), db, slots = mapOf("1/exam" to LearnSamples.HSK1))
            val outline = content.course(LearnSamples.HSK1) ?: error("no outline")
            assertEquals(2, outline.units.size)
            assertEquals(learnVersionInt(LearnSamples.VERSION), outline.version)

            val lesson = content.lesson("ls_h1l100000000") ?: error("no lesson")
            assertEquals(listOf("se_h1l1s1000000", "se_h1l1s2000000"), lesson.sections.map { it.kind })
            // 两张讲解卡各一步 composite_card + 两道题各一步。
            assertEquals(4, lesson.sections.flatMap { it.items }.size)
        }
    }

    @Test
    fun 后端课程能展开成现有课时播放器的步骤() = runTest {
        withDatabase { db ->
            val server = LearnSampleServer()
            val content = content(server, db, slots = mapOf("1/exam" to LearnSamples.HSK1))
            val play = ContentPlayRepository(
                courses = CachedCourseRepository(content, db),
                syllabus = com.echinese.core.data.content.CachedSyllabusRepository(content, db),
                study = todayStudy(TodayPlan(date = PLAY_DATE, minutes = 0)),
            )
            val lesson = play.lesson(PlayIds.lesson("ls_h1l100000000")) ?: error("no playable lesson")
            assertEquals(
                listOf("composite_card", "composite_card", "single_choice", "true_false"),
                lesson.steps.map { it.type },
            )
            assertEquals(
                listOf("se_h1l1s1000000", "se_h1l1s2000000"),
                lesson.steps.map { it.section }.distinct(),
            )
            assertTrue(
                lesson.steps.filter { it.type == "composite_card" }.any { step ->
                    (step.payload["blocks"] as? JsonArray)?.any { block ->
                        (block as? JsonObject)?.get("kind")?.jsonPrimitive?.content == "entry"
                    } == true
                },
            )
            assertTrue(lesson.steps.first { it.type == "single_choice" }.instruction?.get(Langs.ZH)?.isNotBlank() == true)
        }
    }

    @Test
    fun 直接按lessonId取课会加载选课表里的所有课再查() = runTest {
        withDatabase { db ->
            val server = LearnSampleServer()
            val content = content(
                server,
                db,
                slots = mapOf("1/exam" to LearnSamples.HSK1, "2/exam" to LearnSamples.HSK2),
            )
            val lesson = content.lesson("ls_h2l300000000") ?: error("no lesson")
            assertEquals("喝茶还是喝咖啡？", lesson.title[Langs.ZH])
        }
    }

    @Test
    fun items按id取回已转换的题_未转的会加载整门课() = runTest {
        withDatabase { db ->
            val server = LearnSampleServer()
            val content = content(server, db, slots = mapOf("2/exam" to LearnSamples.HSK2))
            val items = content.items(listOf("q_h2l1q1000000", "missing", "q_h2l1q1000000"))
            assertEquals(listOf("q_h2l1q1000000"), items.map { it.id })
            assertEquals("single_choice", items.single().type)
        }
    }

    @Test
    fun 没网且没有缓存时抛异常() = runTest {
        withDatabase { db ->
            val server = LearnSampleServer().apply { offline = true }
            val content = content(server, db, slots = mapOf("1/exam" to LearnSamples.HSK1))
            assertFailsWith<LearnContentException> { content.courses() }
            assertFailsWith<LearnContentException> { content.course(LearnSamples.HSK1) }
        }
    }

    @Test
    fun 冷启动缓存命中时不再拉课程包() = runTest {
        withDatabase { db ->
            val server = LearnSampleServer()
            val slots = mapOf("1/exam" to LearnSamples.HSK1)
            val first = content(server, db, slots = slots)
            val lesson = first.lesson("ls_h1l100000000") ?: error("no lesson")
            assertTrue(server.countRequests("/entry") > 0)

            server.reset()
            val second = content(server, db, slots = slots)
            // 同一版本：catalog 比较后返回 null（仓库用自己的缓存），不重新下载 entry / knowledge。
            assertNull(second.lesson("ls_h1l100000000", knownVersion = lesson.version))
            assertEquals(0, server.countRequests("/packs/"), "manifests / entry / knowledge 都不应重新下载")
            assertEquals(0, server.countRequests("/entry"))
            assertEquals(0, server.countRequests("/knowledge"))

            // 完全离线也能用缓存重建整课。
            server.offline = true
            val third = content(server, db, slots = slots)
            assertEquals(lesson, third.lesson("ls_h1l100000000"))
        }
    }

    @Test
    fun 断网且有缓存时能取大纲和课() = runTest {
        withDatabase { db ->
            val server = LearnSampleServer()
            val slots = mapOf("1/exam" to LearnSamples.HSK1)
            val warm = content(server, db, slots)
            val outline = warm.course(LearnSamples.HSK1) ?: error("no outline")
            val lesson = warm.lesson("ls_h1l100000000") ?: error("no lesson")

            // 冷启动 + 完全断网：catalog / manifest / entry / knowledge 都走 content_blob 缓存。
            server.offline = true
            server.reset()
            val offline = content(server, db, slots)
            assertEquals(outline, offline.course(LearnSamples.HSK1))
            assertEquals(lesson, offline.lesson("ls_h1l100000000"))
            assertEquals(0, server.countRequests("/packs/"), "断网时不应尝试拉课程包")
        }
    }

    @Test
    fun 内容版本变化后重新拉取() = runTest {
        withDatabase { db ->
            val server = LearnSampleServer()
            val slots = mapOf("1/exam" to LearnSamples.HSK1)
            val first = content(server, db, slots = slots)
            val outline = first.course(LearnSamples.HSK1) ?: error("no outline")
            assertEquals(learnVersionInt("0.1.0"), outline.version)

            switchToVersion(server, "0.2.0")
            server.reset()
            val second = content(server, db, slots = slots)
            val updated = second.course(LearnSamples.HSK1, knownVersion = outline.version) ?: error("null")
            assertEquals(learnVersionInt("0.2.0"), updated.version)
            assertTrue(server.countRequests("/entry") > 0)
        }
    }

    @Test
    fun 同版本重发_hash变化时跳过缓存重拉() = runTest {
        withDatabase { db ->
            val server = LearnSampleServer()
            val slots = mapOf("1/exam" to LearnSamples.HSK1)
            val first = content(server, db, slots = slots)
            val outline = first.course(LearnSamples.HSK1) ?: error("no outline")

            // 版本不变但 contentHash 变了：必须重新拉，不能返回 null（让仓库用旧缓存）。
            server.contentHash = "sha256:" + "0".repeat(64)
            server.reset()
            val second = content(server, db, slots = slots)
            val refreshed = second.course(LearnSamples.HSK1, knownVersion = outline.version)
            assertEquals(outline.version, refreshed?.version)
            assertTrue(server.countRequests("/entry") > 0)
        }
    }

    @Test
    fun 课程文档版本与目录不一致时整课失败() = runTest {
        withDatabase { db ->
            val server = LearnSampleServer().apply {
                // manifest 的 contentVersion 改了、entry 里的 contentVersion 还是 0.1.0。
                manifestOverride = LearnSamples.text("${LearnSamples.PACK1}-manifest.json")
                    .replace("\"contentVersion\":\"0.1.0\"", "\"contentVersion\":\"0.2.0\"")
                entryOverride = LearnSamples.text("${LearnSamples.PACK1}-entry.json")
                contentVersion = "0.2.0"
            }
            val content = content(server, db, slots = mapOf("1/exam" to LearnSamples.HSK1))
            assertFailsWith<LearnContentException> { content.course(LearnSamples.HSK1) }
        }
    }

    private fun content(
        server: LearnSampleServer,
        db: EchineseDb?,
        slots: Map<String, String>,
    ): LearnCourseContent = LearnCourseContent(
        remote = HttpLearnContentApi(apiConfig, server.engine),
        fallback = MockContentApi(),
        db = db,
        localSlots = slots,
        uiLang = { Langs.ZH },
    )

    /** 新版本：内容改标题、重算 entry 制品 hash，manifest / catalog 都指向 0.2.0。 */
    private fun switchToVersion(server: LearnSampleServer, version: String) {
        val entry = LearnSamples.text("${LearnSamples.PACK1}-entry.json")
            .replace("HSK 1 · 问候与自我介绍", "HSK 1 · 问候与自我介绍（$version）")
            .replace("\"contentVersion\":\"0.1.0\"", "\"contentVersion\":\"$version\"")
        val hash = "sha256:" + sha256Hex(entry.encodeToByteArray())
        val originalManifest = LearnSamples.manifest(LearnSamples.PACK1)
        val artifacts = (originalManifest["artifacts"] as JsonArray).map { element ->
            val obj = element as JsonObject
            if ((obj["role"] as? JsonPrimitive)?.content == "entry") {
                JsonObject(obj + ("hash" to JsonPrimitive(hash)))
            } else {
                obj
            }
        }
        val manifest = EJson.encodeToString(
            JsonObject.serializer(),
            JsonObject(
                originalManifest + mapOf(
                    "contentVersion" to JsonPrimitive(version),
                    "artifacts" to JsonArray(artifacts),
                ),
            ),
        )
        server.contentVersion = version
        server.contentHash = hash
        server.entryOverride = entry
        server.manifestOverride = manifest
    }
}
