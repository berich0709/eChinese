package com.echinese.core.data.learn

import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.play.Word
import com.echinese.core.platform.api.MediaAsset
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * XLG-CC-3：一张讲解卡 → 一个 composite_card 步骤。
 * 后端样例（resources/learn-v5 的两门课）步数 = 卡数 + 题数；夹具 xlg-cc3-entry.json
 * 按后端 document.ts / specs 的组件 payload 形状构造，覆盖五种讲解块与只有单个组件的卡。
 */
class LearnCompositeCardTest {

    private val version = learnVersionInt(LearnSamples.VERSION)
    private val mediaUrl: (String) -> String = { "https://cdn.test/media/$it" }

    @Test
    fun 后端样例每节课的步数等于卡数加题数() {
        val samples = listOf(
            LearnSamples.PACK1 to LearnSamples.document(LearnSamples.PACK1) to LearnSamples.knowledge(LearnSamples.PACK1),
            LearnSamples.PACK2 to LearnSamples.document(LearnSamples.PACK2) to LearnSamples.knowledge(LearnSamples.PACK2),
        )
        var lessons = 0
        for ((packAndDoc, knowledge) in samples) {
            val (packId, document) = packAndDoc
            for (lesson in document.allLessonDocuments()) {
                val expectedCards = lesson.sections.flatMap { it.items }.filterIsInstance<CardDocument>()
                val expectedQuestions = lesson.sections.flatMap { it.items }.sumOf { item ->
                    when (item) {
                        is QuestionDocument -> 1
                        is GroupDocument -> item.questions.size
                        is CardDocument -> 0
                    }
                }
                val converted = document.convertLesson(
                    lessonId = lesson.id,
                    version = version,
                    mediaUrl = LearnSamples.mediaUrl(packId),
                    knowledge = knowledge,
                    uiLang = { Langs.ZH },
                )?.lesson ?: error("lesson ${lesson.id} not found")
                val steps = converted.sections.flatMap { it.items }
                assertEquals(
                    expectedCards.size + expectedQuestions,
                    steps.size,
                    "$packId/${lesson.id} 步数 = 卡数 + 题数",
                )
                // 每张卡恰好一步 composite_card，id 用卡片 id（cd_…）。
                for (card in expectedCards) {
                    val step = steps.singleOrNull { it.id == card.id } ?: error("card ${card.id} missing")
                    assertEquals("composite_card", step.type, "card ${card.id}")
                }
                lessons++
            }
        }
        assertEquals(8, lessons, "两门课共 8 节课")
    }

    @Test
    fun 一张卡产出composite_card并按顺序含全部讲解块() {
        val fixture = EJson.decodeFromString(
            CourseDocument.serializer(),
            LearnSamples.text("xlg-cc3-entry.json"),
        )
        val knowledge = EJson.decodeFromString(
            KnowledgeSnapshot.serializer(),
            LearnSamples.text("xlg-cc3-knowledge.json"),
        ).entries
        val conversion = fixture.convertLesson(
            lessonId = LESSON,
            version = version,
            mediaUrl = mediaUrl,
            knowledge = knowledge,
            uiLang = { Langs.ZH },
        ) ?: error("lesson $LESSON not found")
        assertTrue(conversion.skipped.isEmpty(), conversion.skipped.toString())

        val items = conversion.lesson.sections.single().items
        assertEquals(
            listOf("cd_cc3c1000000", "cd_cc3c2000000", "q_cc3q10000000"),
            items.map { it.id },
        )
        assertEquals(listOf("composite_card", "composite_card", "single_choice"), items.map { it.type })
        // Item.version 是 composite_card 插件的 payload 版本（1），不是课程包版本。
        assertTrue(items.all { it.version == 1 })

        val card = items[0]
        assertTrue(card.stem.isEmpty(), "讲解组件不再挂在题干上")
        assertNull(card.scoring)
        val blocks = card.payload["blocks"] as JsonArray
        assertEquals(
            listOf("text", "entry", "image", "audio", "video"),
            blocks.map { (it as JsonObject).string("kind") },
        )

        val textData = blocks[0].blockData()
        assertEquals("打招呼", localized(textData["title"])?.get(Langs.ZH))
        assertEquals("见面的时候，我们说「你好」。", localized(textData["body"])?.get(Langs.ZH))

        val entryData = blocks[1].blockData()
        val word = EJson.decodeFromJsonElement(Word.serializer(), entryData["word"] as JsonObject)
        assertEquals("你", word.hanzi)
        assertEquals("nǐ", word.pinyin)
        assertEquals("https://cdn.test/media/media_cc3ni0000000", word.audio?.url)
        assertEquals("你是学生吗？", word.examples.single().chars.joinToString("") { it.c })

        val imageData = blocks[2].blockData()
        assertEquals("https://cdn.test/media/media_cc3img000000", (imageData["image"] as JsonObject).string("url"))
        assertEquals("两个同学在教室门口互相打招呼", localized(imageData["alt"])?.get(Langs.ZH))
        assertEquals("早上在学校见到同学，我们说「你好」。", localized(imageData["caption"])?.get(Langs.ZH))

        val audioData = blocks[3].blockData()
        assertEquals("https://cdn.test/media/media_cc3aud000000", (audioData["audio"] as JsonObject).string("url"))
        assertFalse(audioData["slow"]!!.jsonPrimitive.boolean)
        assertEquals("你好，欢迎来到中文课。", localized(audioData["transcript"])?.get(Langs.ZH))

        val videoData = blocks[4].blockData()
        assertEquals("video:ci_cc3video0000", videoData.string("id"))
        val video = videoData["video"] as JsonObject
        assertEquals("https://cdn.test/media/media_cc3vid000000", video.string("url"))
        assertEquals(1_000L, (video["startMs"] as JsonPrimitive).content.toLong())
        assertEquals(5_000L, (video["endMs"] as JsonPrimitive).content.toLong())
        val caption = (video["captions"] as JsonArray).single() as JsonObject
        assertEquals("zh-Hans", caption.string("lang"))
        assertEquals("你好，欢迎来到中文课。", caption.string("text"))
    }

    @Test
    fun 只含一个组件的卡也走composite_card() {
        val fixture = EJson.decodeFromString(
            CourseDocument.serializer(),
            LearnSamples.text("xlg-cc3-entry.json"),
        )
        val converted = fixture.convertLesson(
            lessonId = LESSON,
            version = version,
            mediaUrl = mediaUrl,
            knowledge = emptyMap(),
            uiLang = { Langs.ZH },
        )?.lesson ?: error("lesson $LESSON not found")
        val single = converted.sections.single().items.first { it.id == "cd_cc3c2000000" }
        assertEquals("composite_card", single.type)
        val blocks = single.payload["blocks"] as JsonArray
        assertEquals(listOf("text"), blocks.map { (it as JsonObject).string("kind") })
        val textData = blocks.single().blockData()
        // 后端没给标题：title 不写，正文照常显示（不复用旧 explain_card 为首行补标题的做法）。
        assertNull(textData["title"])
        assertEquals("只含一个组件的卡也走组合讲解卡。", localized(textData["body"])?.get(Langs.ZH))
    }

    @Test
    fun 组合讲解卡的媒体清单照常取到图片音频与视频() {
        val fixture = EJson.decodeFromString(
            CourseDocument.serializer(),
            LearnSamples.text("xlg-cc3-entry.json"),
        )
        val knowledge = EJson.decodeFromString(
            KnowledgeSnapshot.serializer(),
            LearnSamples.text("xlg-cc3-knowledge.json"),
        ).entries
        val lesson = fixture.convertLesson(
            lessonId = LESSON,
            version = version,
            mediaUrl = mediaUrl,
            knowledge = knowledge,
            uiLang = { Langs.ZH },
        )?.lesson ?: error("lesson $LESSON not found")
        val assets = lesson.mediaUrls()
        assertEquals(
            listOf(
                "https://cdn.test/media/media_cc3ni0000000" to MediaAsset.Kind.AUDIO,
                "https://cdn.test/media/media_cc3img000000" to MediaAsset.Kind.IMAGE,
                "https://cdn.test/media/media_cc3aud000000" to MediaAsset.Kind.AUDIO,
                "https://cdn.test/media/media_cc3vid000000" to MediaAsset.Kind.VIDEO,
            ),
            assets.map { it.url to it.kind },
        )
    }

    /** 卡片里混入作答组件（后端编辑器不会放进卡片的历史数据）仍各自成步，不静默丢内容。 */
    @Test
    fun 卡内混入的作答组件照旧成步() {
        val card = CardDocument(
            id = "cd_cc3mixed",
            components = listOf(
                ComponentInstance(
                    id = "ci_text",
                    type = "text",
                    payload = JsonObject(mapOf("body" to localizedJson(com.echinese.core.model.LocalizedText.of(Langs.ZH to "讲解")))),
                ),
                ComponentInstance(
                    id = "ci_choice",
                    type = "choice",
                    payload = JsonObject(
                        mapOf(
                            "mode" to JsonPrimitive("single"),
                            "optionsLanguage" to JsonPrimitive("source"),
                            "correctOptionIds" to JsonArray(listOf(JsonPrimitive("a"))),
                            "options" to JsonArray(
                                listOf(
                                    JsonObject(mapOf("id" to JsonPrimitive("a"), "text" to JsonPrimitive("甲"))),
                                    JsonObject(mapOf("id" to JsonPrimitive("b"), "text" to JsonPrimitive("乙"))),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        )
        val document = CourseDocument(
            id = "cr_mixed",
            outline = listOf(
                CourseOutlineNode.LessonNode(
                    LessonDocument(
                        id = "ls_mixed",
                        sections = listOf(SectionDocument(id = "se_mixed", items = listOf(card))),
                    ),
                ),
            ),
        )
        val lesson = document.convertLesson(
            lessonId = "ls_mixed",
            version = version,
            mediaUrl = mediaUrl,
            knowledge = emptyMap(),
            uiLang = { Langs.ZH },
        )?.lesson ?: error("lesson not found")
        assertEquals(listOf("cd_cc3mixed", "ci_choice"), lesson.sections.single().items.map { it.id })
        assertEquals(listOf("composite_card", "single_choice"), lesson.sections.single().items.map { it.type })
        assertEquals(2, lesson.sections.single().items.size)
    }

    private fun kotlinx.serialization.json.JsonElement.blockData(): JsonObject =
        (this as JsonObject)["data"] as JsonObject

    private companion object {
        const val LESSON = "ls_cc3l100000000"
    }
}
