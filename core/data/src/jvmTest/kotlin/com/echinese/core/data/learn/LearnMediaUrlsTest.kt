package com.echinese.core.data.learn

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.withDatabase
import com.echinese.core.data.net.HttpLearnContentApi
import com.echinese.core.model.Langs
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.Item
import com.echinese.core.model.course.LessonSection
import com.echinese.core.model.play.StemBlock
import com.echinese.core.platform.api.MediaAsset
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * CT-4 / CT-8：课程里的媒体清单从真实样例（resources/learn-v5）转出来的步骤里取，
 * 图片（讲解卡里的 image）和字词卡读音 / 例句读音都要有，并且分好类型（image / audio），
 * 按课 / 单元按 url 去重。图片选项与题干音频的类型由构造的步骤单独覆盖。
 */
class LearnMediaUrlsTest {

    private val apiConfig = ApiConfig(baseUrl = "https://api.test")

    @Test
    fun 课时媒体清单包含图片与字词读音且类型正确() = runTest {
        withDatabase { db ->
            val content = content(db)
            val image = asset(LearnSamples.PACK1, "media_b43c53c7-1f7b-4bb5-ad48-f45ad6174da2", MediaAsset.Kind.IMAGE)
            val wordAudio = asset(LearnSamples.PACK1, "media_c02ad2f1-11a3-4845-8aff-f737c582243b", MediaAsset.Kind.AUDIO)
            val exampleAudio = asset(LearnSamples.PACK1, "media_6b17a834-7f54-40e2-89dd-f84c3877cd82", MediaAsset.Kind.AUDIO)

            // 第 1 课：讲解卡里的图片；第 2 课：字词卡「谢谢」的读音与例句读音。
            assertEquals(listOf(image), content.mediaUrls("ls_h1l100000000"))
            assertEquals(listOf(wordAudio, exampleAudio), content.mediaUrls("ls_h1l200000000"))
            assertEquals(
                listOf(image, wordAudio, exampleAudio),
                content.unitMediaUrls(LearnSamples.HSK1, "un_h1u100000000"),
            )
        }
    }

    @Test
    fun 题目材料里的图片和音频按类型收集() = runTest {
        withDatabase { db ->
            val content = content(db)
            val audio = asset(LearnSamples.PACK2, "media_0980833f-0bf4-436c-9713-b80a9084b66d", MediaAsset.Kind.AUDIO)
            val image = asset(LearnSamples.PACK2, "media_a4c91faa-4acf-4c2f-a6c3-47769104f422", MediaAsset.Kind.IMAGE)
            // HSK 2 第 1 课：字词卡的读音（knowledge 里的 audio）+ 图片题的材料图片。
            assertEquals(listOf(audio, image), content.mediaUrls("ls_h2l100000000"))
        }
    }

    @Test
    fun 单元媒体清单按课顺序按url去重() = runTest {
        withDatabase { db ->
            val content = content(db)
            val assets = content.unitMediaUrls(LearnSamples.HSK1, "un_h1u100000000")
            assertEquals(assets.distinctBy { it.url }, assets)
            assertTrue(assets.size >= 2)
            // 同一个单元重复取，结果稳定。
            assertEquals(assets, content.unitMediaUrls(LearnSamples.HSK1, "un_h1u100000000"))
        }
    }

    @Test
    fun 图片选项与题干音频分类型收集() {
        val stemAudio = "https://cdn.test/media/stem.mp3"
        val optionImage = "https://cdn.test/media/option.png"
        val lesson = CourseLesson(
            id = "ls_test",
            sections = listOf(
                LessonSection(
                    kind = "practice",
                    items = listOf(
                        Item(
                            id = "q_test",
                            type = "single_choice",
                            primaryPointId = "kp_test",
                            stem = listOf(
                                StemBlock(
                                    type = "audio",
                                    data = buildJsonObject {
                                        put("audio", buildJsonObject { put("url", stemAudio) })
                                    },
                                ),
                            ),
                            payload = buildJsonObject {
                                put(
                                    "options",
                                    buildJsonArray {
                                        add(
                                            buildJsonObject {
                                                put("id", "a")
                                                put("render", "image")
                                                put("image", buildJsonObject { put("url", optionImage) })
                                            },
                                        )
                                    },
                                )
                            },
                        ),
                    ),
                ),
            ),
        )

        assertEquals(
            listOf(
                MediaAsset(stemAudio, MediaAsset.Kind.AUDIO),
                MediaAsset(optionImage, MediaAsset.Kind.IMAGE),
            ),
            lesson.mediaUrls(),
        )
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
        localSlots = mapOf("1/exam" to LearnSamples.HSK1, "2/exam" to LearnSamples.HSK2),
        uiLang = { Langs.ZH },
    )

    private fun asset(packId: String, assetId: String, kind: String): MediaAsset =
        MediaAsset(media(packId, assetId), kind)

    private fun media(packId: String, assetId: String): String =
        "${apiConfig.baseUrl}/v1/delivery/packs/$packId/versions/${LearnSamples.VERSION}/media/$assetId"
}
