package com.echinese.core.data.learn

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.withDatabase
import com.echinese.core.data.net.HttpLearnContentApi
import com.echinese.core.model.Langs
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * CT-4：课程里的媒体清单从真实样例（resources/learn）转出来的步骤里取，
 * 图片（讲解卡里的 image）和字词卡读音 / 例句读音都要有，且按课 / 单元去重。
 */
class LearnMediaUrlsTest {

    private val apiConfig = ApiConfig(baseUrl = "https://api.test")

    @Test
    fun 课时媒体清单包含图片与字词读音() = runTest {
        withDatabase { db ->
            val content = content(db)
            val image = media(LearnSamples.PACK1, "media_06c99b23-ee8e-465f-a2a5-9f5416b4238b")
            val wordAudio = media(LearnSamples.PACK1, "media_aaeb9c5b-84fd-481f-b0cd-2b35ffb35ffc")
            val exampleAudio = media(LearnSamples.PACK1, "media_681eff95-6078-4558-a0e5-d93179fe9e69")

            // 第 1 课：讲解卡里的图片；第 2 课：字词卡「谢谢」的读音与例句读音。
            assertEquals(listOf(image), content.mediaUrls("ls_h1l100000000"))
            assertEquals(listOf(wordAudio, exampleAudio), content.mediaUrls("ls_h1l200000000"))
            assertEquals(listOf(image, wordAudio, exampleAudio), content.unitMediaUrls(LearnSamples.HSK1, "un_h1u100000000"))
        }
    }

    @Test
    fun 单元媒体清单按课顺序去重() = runTest {
        withDatabase { db ->
            val content = content(db)
            val urls = content.unitMediaUrls(LearnSamples.HSK1, "un_h1u100000000")
            assertEquals(urls.distinct(), urls)
            assertTrue(urls.size >= 2)
            // 同一个单元重复取，结果稳定。
            assertEquals(urls, content.unitMediaUrls(LearnSamples.HSK1, "un_h1u100000000"))
        }
    }

    @Test
    fun 不是后端课时或单元时媒体清单为空() = runTest {
        withDatabase { db ->
            val content = content(db)
            assertTrue(content.mediaUrls("hsk2:lesson:1").isEmpty())
            assertTrue(content.mediaUrls("ls_missing").isEmpty())
            assertTrue(content.unitMediaUrls(LearnSamples.HSK1, "un_missing").isEmpty())
        }
    }

    private fun content(db: EchineseDb): LearnCourseContent = LearnCourseContent(
        remote = HttpLearnContentApi(apiConfig, LearnSampleServer().engine),
        fallback = MockContentApi(),
        db = db,
        localSlots = mapOf("1/exam" to LearnSamples.HSK1),
        uiLang = { Langs.ZH },
    )

    private fun media(packId: String, assetId: String): String =
        "${apiConfig.baseUrl}/v1/delivery/packs/$packId/versions/${LearnSamples.VERSION}/media/$assetId"
}
