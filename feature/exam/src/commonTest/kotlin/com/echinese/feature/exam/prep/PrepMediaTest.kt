package com.echinese.feature.exam.prep

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.Group
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.play.Paper
import com.echinese.core.model.play.Section
import com.echinese.core.model.play.StemBlock
import com.echinese.core.model.play.Step
import com.echinese.core.model.play.StepGroup
import com.echinese.core.platform.api.MediaAsset
import com.echinese.core.platform.api.MediaCache
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PrepMediaTest {

    @Test
    fun audioRefOf支持嵌套audio对象并兼容旧ref与url字符串() {
        val nested = StemBlock(
            type = "audio",
            data = buildJsonObject {
                put("audio", buildJsonObject { put("url", "https://cdn.test/q1.mp3") })
            },
        )
        assertEquals(MediaRef("https://cdn.test/q1.mp3"), audioRefOf(nested))

        val legacyRef = StemBlock(
            type = "audio",
            data = buildJsonObject { put("ref", "media/listening/q2.m4a") },
        )
        assertEquals(MediaRef("media/listening/q2.m4a"), audioRefOf(legacyRef))

        val legacyUrl = StemBlock(
            type = "audio",
            data = buildJsonObject { put("url", "https://cdn.test/q3.mp3") },
        )
        assertEquals(MediaRef("https://cdn.test/q3.mp3"), audioRefOf(legacyUrl))

        val nonAudio = StemBlock(
            type = "image",
            data = buildJsonObject { put("url", "https://cdn.test/img.png") },
        )
        assertNull(audioRefOf(nonAudio))
    }

    @Test
    fun findFirstAudio与paperMediaAssets能遍历材料共享题干与payload并去重() {
        val paper = Paper(
            id = "p-test",
            subjectId = "hsk",
            title = LocalizedText.of("zh" to "测试卷"),
            sections = listOf(
                Section(
                    id = "sec-1",
                    title = LocalizedText.of("zh" to "听力"),
                    groups = listOf(
                        Group(
                            id = "g-1",
                            material = listOf(
                                StemBlock(
                                    type = "audio",
                                    data = buildJsonObject {
                                        put("audio", buildJsonObject { put("url", "https://cdn.test/a1.mp3") })
                                    },
                                ),
                                StemBlock(
                                    type = "image",
                                    data = buildJsonObject {
                                        put("image", buildJsonObject { put("url", "https://cdn.test/i1.png") })
                                    },
                                ),
                            ),
                            items = listOf(
                                Step(
                                    id = "s-1",
                                    type = "single_choice",
                                    group = StepGroup(
                                        id = "sg-1",
                                        shared = listOf(
                                            StemBlock(
                                                type = "image",
                                                data = buildJsonObject {
                                                    put("image", "https://cdn.test/i1.png")
                                                },
                                            ),
                                        ),
                                        index = 0,
                                        count = 1,
                                    ),
                                    stem = listOf(
                                        StemBlock(
                                            type = "audio",
                                            data = buildJsonObject {
                                                put("audio", buildJsonObject { put("url", "https://cdn.test/a2.mp3") })
                                            },
                                        ),
                                    ),
                                    payload = buildJsonObject {
                                        put(
                                            "options",
                                            JsonArray(
                                                listOf(
                                                    buildJsonObject {
                                                        put("id", "o1")
                                                        put("image", "https://cdn.test/opt1.png")
                                                        put("audio", buildJsonObject { put("url", "https://cdn.test/opt1.mp3") })
                                                    },
                                                ),
                                            ),
                                        )
                                    },
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        )

        assertEquals(MediaRef("https://cdn.test/a1.mp3"), findFirstAudio(paper))
        assertEquals(
            listOf(
                MediaAsset("https://cdn.test/a1.mp3", MediaAsset.Kind.AUDIO),
                MediaAsset("https://cdn.test/i1.png", MediaAsset.Kind.IMAGE),
                MediaAsset("https://cdn.test/a2.mp3", MediaAsset.Kind.AUDIO),
                MediaAsset("https://cdn.test/opt1.png", MediaAsset.Kind.IMAGE),
                MediaAsset("https://cdn.test/opt1.mp3", MediaAsset.Kind.AUDIO),
            ),
            paperMediaAssets(paper),
        )
    }

    @Test
    fun 无听力试卷findFirstAudio返回null() {
        val textOnly = Paper(
            id = "p-read",
            subjectId = "hsk",
            title = LocalizedText.of("zh" to "纯阅读卷"),
            sections = listOf(
                Section(
                    id = "sec-1",
                    title = LocalizedText.of("zh" to "阅读"),
                    groups = listOf(
                        Group(
                            id = "g-1",
                            items = listOf(
                                Step(
                                    id = "s-1",
                                    type = "single_choice",
                                    payload = JsonObject(mapOf("options" to JsonArray(listOf(JsonPrimitive("A"))))),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        )
        assertNull(findFirstAudio(textOnly))
        assertTrue(paperMediaAssets(textOnly).isEmpty())
    }

    @Test
    fun preloadMedia按真实完成数推进进度并记录失败项() = runTest {
        val a1 = MediaAsset("https://cdn.test/1.mp3", MediaAsset.Kind.AUDIO)
        val a2 = MediaAsset("https://cdn.test/2.png", MediaAsset.Kind.IMAGE)
        val a3 = MediaAsset("https://cdn.test/3.mp3", MediaAsset.Kind.AUDIO)
        val steps = mutableListOf<PreloadProgress>()

        val result = preloadMedia(
            assets = listOf(a1, a2, a3),
            fetch = { asset -> asset != a2 },
            onProgress = { steps += it },
        )

        assertEquals(listOf(0, 1, 2, 3), steps.map { it.done })
        assertEquals(3, result.total)
        assertEquals(3, result.done)
        assertTrue(result.finished)
        assertFalse(result.allOk)
        assertEquals(listOf(a2), result.failed)
        assertEquals(1f, result.fraction)
    }

    @Test
    fun prefetchExamAsset对本地路径直接成功对远端路径调用MediaCache() = runTest {
        val calls = mutableListOf<MediaAsset>()
        val cache = object : MediaCache {
            override suspend fun prefetch(urls: List<String>, wifiOnly: Boolean): Int = urls.size
            override suspend fun prefetchAssets(assets: List<MediaAsset>, wifiOnly: Boolean): Int {
                calls += assets
                return if (assets.first().url.contains("ok")) 1 else 0
            }
        }

        assertTrue(prefetchExamAsset(cache, MediaAsset("tts:你好", MediaAsset.Kind.AUDIO)))
        assertTrue(prefetchExamAsset(cache, MediaAsset("media/pinyin/ma1.m4a", MediaAsset.Kind.AUDIO)))
        assertTrue(calls.isEmpty())

        assertTrue(prefetchExamAsset(cache, MediaAsset("https://cdn.test/ok.mp3", MediaAsset.Kind.AUDIO)))
        assertFalse(prefetchExamAsset(cache, MediaAsset("https://cdn.test/fail.mp3", MediaAsset.Kind.AUDIO)))
        assertEquals(2, calls.size)
    }

    @Test
    fun examPrepStrings三语键完全一致() {
        assertTrue(ExamPrepStrings.problems().isEmpty(), ExamPrepStrings.problems().joinToString())
    }
}
