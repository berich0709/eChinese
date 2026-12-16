package com.echinese.core.data.learn

import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.Item
import com.echinese.core.platform.api.MediaAsset
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * MD-2 ⑤：后端 video 组件 → explain_card 视频块。
 * 断言媒体地址、起止秒、字幕整段单 cue，以及离线预取能看到 MediaAsset.Kind.VIDEO。
 */
class LearnVideoAdapterTest {

    private val version = 1

    @Test
    fun 视频组件转成讲解卡视频块并带上媒体地址与字幕() {
        val item = videoItem(
            media = mediaRef("media_video_1"),
            extra = mapOf(
                "title" to localizedJson(LocalizedText.of(Langs.ZH to "介绍", Langs.ID to "Perkenalan")),
                "startSeconds" to JsonPrimitive(12.5),
                "endSeconds" to JsonPrimitive(30),
                "captions" to localizedJson(
                    LocalizedText.of(
                        Langs.ZH to "你好，欢迎来到中文课。",
                        Langs.ID to "Halo, selamat datang di kelas Mandarin.",
                        "zh-pinyin" to "nǐ hǎo, huānyíng lái dào zhōngwén kè.",
                    ),
                ),
            ),
        )
        assertEquals("explain_card", item.type)
        assertEquals("cd_video", item.id)
        assertEquals("介绍", localized(item.payload["title"])?.get(Langs.ZH))
        val block = (item.payload["blocks"] as JsonArray).single() as JsonObject
        assertEquals("video", block.string("type"))
        assertEquals("video:ci_video_1", block.string("id"))
        val video = block["video"] as JsonObject
        assertEquals("https://cdn.test/media/media_video_1.mp4", video.string("url"))
        assertEquals(12_500L, (video["startMs"] as JsonPrimitive).content.toLong())
        assertEquals(30_000L, (video["endMs"] as JsonPrimitive).content.toLong())
        val captions = video["captions"] as JsonArray
        assertEquals(
            listOf("zh", "id", "zh-pinyin"),
            captions.map { (it as JsonObject).string("lang") },
        )
        assertEquals("你好，欢迎来到中文课。", (captions[0] as JsonObject).string("text"))
        assertTrue(item.stem.isEmpty())
    }

    @Test
    fun 没有起止秒时不写clip字段() {
        val item = videoItem(media = mediaRef("media_video_2"))
        val video = ((item.payload["blocks"] as JsonArray).single() as JsonObject)["video"] as JsonObject
        assertNull(video["startMs"])
        assertNull(video["endMs"])
        assertEquals("Video", localized(item.payload["title"])?.get(Langs.ID))
    }

    @Test
    fun 结束秒不大于开始秒时忽略终点_坏数据不生成步骤() {
        val item = videoItem(
            media = mediaRef("media_video_3"),
            extra = mapOf("startSeconds" to JsonPrimitive(10), "endSeconds" to JsonPrimitive(6)),
        )
        val video = ((item.payload["blocks"] as JsonArray).single() as JsonObject)["video"] as JsonObject
        assertEquals(10_000L, (video["startMs"] as JsonPrimitive).content.toLong())
        assertNull(video["endMs"])

        assertNull(videoItemOrNull(media = null))
        assertNull(videoItemOrNull(media = JsonObject(emptyMap())))
        assertNull(videoItemOrNull(media = mediaRef("media_video_4"), payloadOverride = JsonObject(mapOf("media" to JsonPrimitive("bad")))))
    }

    @Test
    fun 视频地址进入预取的VIDEO类型列表() {
        val lesson = videoLesson(media = mediaRef("media_video_5"))
        val assets = lesson.mediaUrls()
        assertEquals(1, assets.size)
        assertEquals(MediaAsset.Kind.VIDEO, assets.single().kind)
        assertEquals("https://cdn.test/media/media_video_5.mp4", assets.single().url)
    }

    @Test
    fun hls地址也按视频类型预取() {
        val lesson = videoLesson(
            media = mediaRef("media_video_6"),
            mediaUrl = { "https://cdn.test/hls/lesson.m3u8" },
        )
        assertEquals(MediaAsset.Kind.VIDEO, lesson.mediaUrls().single().kind)
    }

    // ── 构造 / 断言辅助 ──

    private fun mediaRef(id: String) = buildJsonObject { put("kind", "media"); put("id", id) }

    private fun videoItem(
        media: JsonElement?,
        extra: Map<String, JsonElement> = emptyMap(),
    ): Item = videoItemOrNull(media, extra) ?: error("expected an item")

    private fun videoItemOrNull(
        media: JsonElement?,
        extra: Map<String, JsonElement> = emptyMap(),
        payloadOverride: JsonObject? = null,
    ): Item? {
        val payload = payloadOverride ?: buildJsonObject {
            if (media != null) put("media", media)
            extra.forEach { (key, value) -> put(key, value) }
        }
        val document = CourseDocument(
            id = "cr_video",
            outline = listOf(
                CourseOutlineNode.UnitNode(
                    UnitDocument(
                        id = "un_video",
                        lessons = listOf(
                            LessonDocument(
                                id = "ls_video",
                                sections = listOf(
                                    SectionDocument(
                                        id = "se_video",
                                        items = listOf(
                                            CardDocument(
                                                id = "cd_video",
                                                components = listOf(
                                                    ComponentInstance(id = "ci_video_1", type = "video", payload = payload),
                                                ),
                                            ),
                                        ),
                                    ),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        )
        val adapter = LearnComponentAdapters.find("video", 1) ?: error("video adapter not registered")
        return adapter.adapt(
            document.outline.filterIsInstance<CourseOutlineNode.UnitNode>()
                .single().unit.lessons.single().sections.single()
                .items.single().let { (it as CardDocument).components.single() },
            LearnAdapterContext(
                lessonId = "ls_video",
                itemId = "cd_video",
                version = version,
                mediaUrl = { "https://cdn.test/media/$it.mp4" },
                uiLang = { Langs.ID },
            ),
        ).itemOrNull()
    }

    private fun videoLesson(
        media: JsonElement?,
        mediaUrl: (String) -> String = { "https://cdn.test/media/$it.mp4" },
    ): CourseLesson {
        val payload = buildJsonObject { if (media != null) put("media", media) }
        val document = CourseDocument(
            id = "cr_video",
            outline = listOf(
                CourseOutlineNode.LessonNode(
                    LessonDocument(
                        id = "ls_video",
                        sections = listOf(
                            SectionDocument(
                                id = "se_video",
                                items = listOf(
                                    CardDocument(
                                        id = "cd_video",
                                        components = listOf(
                                            ComponentInstance(id = "ci_video_1", type = "video", payload = payload),
                                        ),
                                    ),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        )
        return document.convertLesson("ls_video", version, mediaUrl, emptyMap(), { Langs.ID })!!.lesson
    }
}
