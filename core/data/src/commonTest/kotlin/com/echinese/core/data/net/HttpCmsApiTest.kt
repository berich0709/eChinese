package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.cms.CmsChannelMatchRule
import com.echinese.core.data.cms.CmsPlacementAction
import com.echinese.core.data.cms.CmsSlots
import com.echinese.core.data.cms.NoopCmsApi
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * REQ-021 CMS 公开只读 4 端点单测：
 * - GET /v1/cms/channels
 * - GET /v1/cms/placements
 * - GET /v1/cms/pages/{slug}
 * - mediaUrl(assetId)
 * 以及 404 / 500 / 离线 / 坏 JSON 优雅降级。
 */
class HttpCmsApiTest {

    private val config = ApiConfig(baseUrl = "https://api.example.com/")

    @Test
    fun channels按sortOrder排序且不发送认证头() = runTest {
        var seenUrl = ""
        var seenAuth: String? = null
        var seenCookie: String? = null
        val engine = MockEngine { req ->
            seenUrl = req.url.toString()
            seenAuth = req.headers[HttpHeaders.Authorization]
            seenCookie = req.headers[HttpHeaders.Cookie]
            respond(
                content = """
                    {
                      "channels": [
                        {
                          "slug": "hsk-exam",
                          "label": "HSK 冲刺",
                          "resolvedLocale": "zh-Hans",
                          "sortOrder": 20,
                          "matchRule": {"mode": "tags", "anyOf": ["hsk1", "hsk2"]},
                          "pinnedCourseIds": ["cr_hsk2", "cr_hsk1"],
                          "hideWhenEmpty": true
                        },
                        {
                          "slug": "all",
                          "label": "全部课程",
                          "resolvedLocale": "zh-Hans",
                          "sortOrder": 10,
                          "matchRule": {"mode": "all"},
                          "pinnedCourseIds": ["cr_hsk1"],
                          "hideWhenEmpty": false
                        }
                      ]
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val api = HttpCmsApi(config, engine)

        val channels = api.channels(locale = "zh")

        assertEquals("https://api.example.com/v1/cms/channels?locale=zh", seenUrl)
        assertNull(seenAuth)
        assertNull(seenCookie)
        assertEquals(listOf("all", "hsk-exam"), channels.map { it.slug })
        assertTrue(channels[0].matchRule.isAll)
        assertTrue(channels[1].matchRule.isTags)
        assertEquals(listOf("hsk1", "hsk2"), channels[1].matchRule.anyOf)
        assertEquals(listOf("cr_hsk2", "cr_hsk1"), channels[1].pinnedCourseIds)
        assertEquals(CmsChannelMatchRule.MODE_TAGS, channels[1].matchRule.mode)
    }

    @Test
    fun placements传slot与locale并拼接相对配图地址及解析action() = runTest {
        var seenUrl = ""
        var seenAuth: String? = null
        val engine = MockEngine { req ->
            seenUrl = req.url.toString()
            seenAuth = req.headers[HttpHeaders.Authorization]
            respond(
                content = """
                    {
                      "slot": "courses_hero",
                      "items": [
                        {
                          "id": "pl_12345678",
                          "slot": "courses_hero",
                          "renderMode": "template",
                          "theme": "emerald",
                          "badge": "Baru",
                          "title": "Kursus HSK 1",
                          "subtitle": "Mulai dari nol dalam 10 menit sehari",
                          "ctaLabel": "Mulai sekarang",
                          "imageUrl": "/v1/cms/media/cm_hero0001",
                          "action": {"type": "course", "courseId": "cr_hsk1"},
                          "resolvedLocale": "id",
                          "updatedAt": "2026-12-20T00:00:00.000Z"
                        }
                      ]
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val api = HttpCmsApi(config, engine)

        val items = api.placements(
            slot = CmsSlots.COURSES_HERO,
            locale = "id",
            scenario = "exam",
            limit = 99,
        )

        assertEquals(
            "https://api.example.com/v1/cms/placements?slot=courses_hero&locale=id&scenario=exam&limit=5",
            seenUrl,
        )
        assertNull(seenAuth)
        assertEquals(1, items.size)
        val item = items.single()
        assertEquals("pl_12345678", item.id)
        assertEquals("emerald", item.theme)
        assertEquals("https://api.example.com/v1/cms/media/cm_hero0001", item.imageUrl)
        assertEquals(CmsPlacementAction.TYPE_COURSE, item.action?.type)
        assertEquals("cr_hsk1", item.action?.courseId)
    }

    @Test
    fun page支持legalVersion与locale查询并返回法务全文() = runTest {
        var seenUrl = ""
        var seenAuth: String? = null
        val engine = MockEngine { req ->
            seenUrl = req.url.toString()
            seenAuth = req.headers[HttpHeaders.Authorization]
            respond(
                content = """
                    {
                      "slug": "privacy",
                      "legalDocType": "privacy",
                      "revisionNo": 3,
                      "legalVersion": "2026-12",
                      "title": "Kebijakan Privasi",
                      "bodyMarkdown": "# Kebijakan Privasi\n\nData Anda aman.",
                      "resolvedLocale": "id",
                      "publishedAt": "2026-12-15T00:00:00.000Z"
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val api = HttpCmsApi(config, engine)

        val page = api.page(slug = "privacy", locale = "id", legalVersion = "2026-12")

        assertEquals("https://api.example.com/v1/cms/pages/privacy?locale=id&legalVersion=2026-12", seenUrl)
        assertNull(seenAuth)
        assertNotNull(page)
        assertEquals("privacy", page.slug)
        assertEquals("privacy", page.legalDocType)
        assertEquals(3, page.revisionNo)
        assertEquals("2026-12", page.legalVersion)
        assertTrue(page.bodyMarkdown.contains("Data Anda aman."))
    }

    @Test
    fun mediaUrl拼接配图地址并兼容相对与完整URL() {
        val api = HttpCmsApi(config, MockEngine { error("no network expected") })
        assertEquals("https://api.example.com/v1/cms/media/cm_abc12345", api.mediaUrl("cm_abc12345"))
        assertEquals("https://api.example.com/v1/cms/media/cm_abc12345", api.mediaUrl("/v1/cms/media/cm_abc12345"))
        assertEquals("https://cdn.example.com/pic.webp", api.mediaUrl("https://cdn.example.com/pic.webp"))
        assertEquals("", api.mediaUrl("   "))
    }

    @Test
    fun 四零四离线与坏JSON优雅降级不抛异常且Noop返回空() = runTest {
        val api404 = HttpCmsApi(
            config,
            MockEngine {
                respond(
                    content = """{"code":"not_found"}""",
                    status = HttpStatusCode.NotFound,
                    headers = headersOf(HttpHeaders.ContentType, "application/problem+json"),
                )
            },
        )
        assertEquals(emptyList(), api404.channels("zh"))
        assertEquals(emptyList(), api404.placements(CmsSlots.COURSES_HERO, "zh"))
        assertNull(api404.page("terms", "zh", "v1"))

        val offlineApi = HttpCmsApi(config, MockEngine { throw IOException("offline") })
        assertEquals(emptyList(), offlineApi.channels("id"))
        assertEquals(emptyList(), offlineApi.placements(CmsSlots.COURSES_HERO, "id"))
        assertNull(offlineApi.page("privacy", "id"))

        val malformedApi = HttpCmsApi(
            config,
            MockEngine {
                respond(
                    content = "not-json",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            },
        )
        assertEquals(emptyList(), malformedApi.channels("en"))
        assertEquals(emptyList(), malformedApi.placements(CmsSlots.COURSES_HERO, "en"))
        assertNull(malformedApi.page("terms", "en"))

        assertEquals(emptyList(), NoopCmsApi.channels("en"))
        assertEquals(emptyList(), NoopCmsApi.placements(CmsSlots.COURSES_HERO))
        assertNull(NoopCmsApi.page("terms"))
        assertEquals("", NoopCmsApi.mediaUrl("cm_1"))
    }
}
