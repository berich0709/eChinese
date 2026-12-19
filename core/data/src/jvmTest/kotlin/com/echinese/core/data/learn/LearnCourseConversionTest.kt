package com.echinese.core.data.learn

import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.play.Word
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 后端课程文档 → 现有课程结构 / 播放步骤的转换（resources/learn-v5 的真实两门课）。
 * 覆盖每种本卡已适配组件的 payload 与 scoring、题组共享材料、未知组件降级。
 */
class LearnCourseConversionTest {

    private val version = learnVersionInt(LearnSamples.VERSION)
    private val document1 = LearnSamples.document(LearnSamples.PACK1)
    private val document2 = LearnSamples.document(LearnSamples.PACK2)
    private val knowledge1 = LearnSamples.knowledge(LearnSamples.PACK1)
    private val knowledge2 = LearnSamples.knowledge(LearnSamples.PACK2)

    @Test
    fun 课程大纲照后端的单元课与环节顺序() {
        val outline = document1.toCourseOutline(LearnSamples.HSK1, level = 1, version = version)
        assertEquals(LearnSamples.HSK1, outline.id)
        assertEquals(1, outline.level)
        assertEquals(version, outline.version)
        // XLG-CS-6：课程目标与课时目标按后端顺序带过来（学习页整门学完 / 当前课气泡用）。
        assertEquals(
            listOf("能用汉语打招呼、表示感谢和告别", "能简单介绍自己的名字和身份"),
            outline.goals.map { it[Langs.ZH] },
        )
        assertEquals(listOf("un_h1u100000000", "un_h1u200000000"), outline.units.map { it.id })
        assertEquals(listOf(1, 2), outline.units.map { it.order })
        assertEquals("第一单元 · 问候", outline.units[0].title[Langs.ZH])

        val lessons = outline.units.flatMap { it.lessons }
        assertEquals(
            listOf("ls_h1l100000000", "ls_h1l200000000", "ls_h1l300000000", "ls_h1l400000000"),
            lessons.map { it.id },
        )
        assertEquals(listOf(1, 2, 1, 2), lessons.map { it.order })

        val first = lessons.first()
        assertEquals(listOf("se_h1l1s1000000", "se_h1l1s2000000"), first.sections.map { it.kind })
        assertEquals("学一学", first.sections[0].summary[Langs.ZH])
        assertEquals("练一练", first.sections[1].summary[Langs.ZH])
        // 讲解卡一张一步（composite_card）、题按题数、题组按组内题数计。
        assertEquals(listOf(2, 2), first.sections.map { it.itemCount })
        assertEquals(8, first.estMinutes)
        assertEquals(
            listOf("会用「你好」「您好」「你们好」打招呼", "知道什么时候用「您」"),
            first.goals.map { it[Langs.ZH] },
        )
        // entries → newPointIds（义项 id）。
        assertTrue("kp_ni0000000001" in first.newPointIds)
    }

    @Test
    fun 没有单元的直属课时归成一个合成单元() {
        val outline = document2.toCourseOutline(LearnSamples.HSK2, level = 2, version = version)
        assertEquals(2, outline.units.size)
        assertEquals(listOf("un_h2u100000000"), outline.units.take(1).map { it.id })
        assertEquals(
            listOf("ls_h2l300000000", "ls_h2l400000000"),
            outline.units[1].lessons.map { it.id },
        )
        assertEquals(listOf(1, 2), outline.units[1].lessons.map { it.order })
        // 合成单元没有自己的标题：用课程标题。
        assertEquals("HSK 2 · 购物与数字", outline.units[1].title[Langs.ZH])
    }

    @Test
    fun 一张讲解卡产出一个composite_card步骤() {
        val lesson = lessonOf(document1, LearnSamples.PACK1, knowledge1, "ls_h1l100000000")
        assertEquals(2, lesson.sections.size)
        val steps = lesson.sections.flatMap { it.items }
        assertEquals(
            listOf(
                "cd_h1l1c1000000",
                "cd_h1l1c2000000",
                "q_h1l1q1000000",
                "q_h1l1q2000000",
            ),
            steps.map { it.id },
        )
        assertEquals(
            listOf("composite_card", "composite_card", "single_choice", "true_false"),
            steps.map { it.type },
        )
        assertTrue(steps.all { it.primaryPointId == "ls_h1l100000000" })
        // CT-6：Item.version 是题型 payload 版本（composite_card 也是 1），不是课程包 contentVersion。
        assertTrue(steps.all { it.version == 1 })
        assertEquals(version, lesson.version)
    }

    @Test
    fun 文字讲解组件转成composite_card的text块() {
        val lesson = lessonOf(document1, LearnSamples.PACK1, knowledge1, "ls_h1l100000000")
        val card = lesson.sections[0].items.first { it.id == "cd_h1l1c1000000" }
        assertEquals("composite_card", card.type)
        val blocks = card.payload["blocks"] as JsonArray
        assertEquals(listOf("text", "entry"), blocks.map { (it as JsonObject).string("kind") })
        val data = (blocks[0] as JsonObject)["data"] as JsonObject
        assertEquals("打招呼", localized(data["title"])?.get(Langs.ZH))
        assertTrue(localized(data["body"])?.get(Langs.ZH)?.startsWith("见面打招呼") == true)
    }

    @Test
    fun 图片和音频讲解放进题干块并用媒体地址() {
        val lesson = lessonOf(document1, LearnSamples.PACK1, knowledge1, "ls_h1l100000000")
        val image = lesson.sections[0].items.first { it.id == "cd_h1l1c2000000" }
        // card2 的第一个组件是 image：整张卡一步 composite_card，图片放在 image 块里。
        assertEquals("composite_card", image.type)
        val blocks = image.payload["blocks"] as JsonArray
        assertEquals(listOf("image", "text"), blocks.map { (it as JsonObject).string("kind") })
        val imageData = (blocks[0] as JsonObject)["data"] as JsonObject
        val imageUrl = ((imageData["image"] as JsonObject)["url"] as JsonPrimitive).content
        assertTrue("/packs/${LearnSamples.PACK1}/versions/0.1.0/media/media_b43c53c7" in imageUrl)
        assertEquals("两个同学在教室门口互相打招呼", localized(imageData["alt"])?.get(Langs.ZH))
        assertEquals("早上在学校见到同学，我们说「你好」。", localized(imageData["caption"])?.get(Langs.ZH))

        // 音频组件来自后端样例之外的空课程：用一个单独构造的文档验证 stem 形状。
        val audioLesson = CourseDocument(
            id = "cr_audio",
            outline = listOf(
                CourseOutlineNode.UnitNode(
                    UnitDocument(
                        id = "un_audio",
                        lessons = listOf(
                            LessonDocument(
                                id = "ls_audio",
                                sections = listOf(
                                    SectionDocument(
                                        id = "se_audio",
                                        items = listOf(
                                            CardDocument(
                                                id = "cd_audio",
                                                components = listOf(
                                                    ComponentInstance(
                                                        id = "ci_audio",
                                                        type = "audio",
                                                        payload = JsonObject(
                                                            mapOf(
                                                                "media" to JsonObject(
                                                                    mapOf("id" to JsonPrimitive("media_a")),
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
                        ),
                    ),
                ),
            ),
        )
        val audio = audioLesson.convertLesson(
            "ls_audio",
            version,
            LearnSamples.mediaUrl(LearnSamples.PACK1),
            emptyMap(),
            { Langs.ZH },
        )!!.lesson.sections[0].items.single()
        assertEquals("composite_card", audio.type)
        val audioBlocks = audio.payload["blocks"] as JsonArray
        val audioBlock = audioBlocks.single() as JsonObject
        assertEquals("audio", audioBlock.string("kind"))
        val audioData = audioBlock["data"] as JsonObject
        assertEquals(
            "https://cdn.test/v1/delivery/packs/${LearnSamples.PACK1}/versions/0.1.0/media/media_a",
            ((audioData["audio"] as JsonObject)["url"] as JsonPrimitive).content,
        )
    }

    @Test
    fun 字词卡从知识库快照取条目() {
        val lesson = lessonOf(document1, LearnSamples.PACK1, knowledge1, "ls_h1l100000000")
        val card = lesson.sections[0].items.first { it.id == "cd_h1l1c1000000" }
        val blocks = card.payload["blocks"] as JsonArray
        val entry = blocks.first { (it as JsonObject).string("kind") == "entry" } as JsonObject
        val word = EJson.decodeFromJsonElement(Word.serializer(), (entry["data"] as JsonObject)["word"] as JsonObject)
        assertEquals("ke_aqpudlcmk7tf", word.id)
        assertEquals("你", word.hanzi)
        assertEquals("nǐ", word.pinyin)
        assertEquals("称说话的对方（一个人）。", word.meaning[Langs.ZH])
        assertEquals("pronoun", word.partOfSpeech?.get(Langs.ZH))
        assertTrue(word.examples.isNotEmpty())
        assertEquals("你是学生吗？", word.examples.first().chars.joinToString("") { it.c })
    }

    @Test
    fun 单选写exact判分并照抄选项形状() {
        val lesson = lessonOf(document1, LearnSamples.PACK1, knowledge1, "ls_h1l100000000")
        val single = lesson.sections[1].items.first { it.id == "q_h1l1q1000000" }
        assertEquals("single_choice", single.type)
        // XLG-CS-3：单选 / 多选统一为纵向列表，适配器不再写 layout / columns。
        assertNull(single.payload["layout"])
        assertNull(single.payload["columns"])
        val options = single.payload["options"] as JsonArray
        assertEquals(3, options.size)
        assertEquals("老师好！", (options[0] as JsonObject)["text"]?.jsonPrimitive?.content)
        assertEquals("text", (options[0] as JsonObject)["render"]?.jsonPrimitive?.content)
        assertEquals("exact", single.scoring?.rule)
        assertEquals("opt_h1l1q1o10000", single.scoring?.spec?.get("answer")?.jsonPrimitive?.content)
        assertEquals("早上在学校见到王老师，你应该怎么说？", single.instruction?.get(Langs.ZH))
        assertTrue(single.explanation?.get(Langs.ZH)?.startsWith("见到老师") == true)
    }

    @Test
    fun 判断题转成true_false并把答案写成布尔() {
        val lesson = lessonOf(document2, LearnSamples.PACK2, knowledge2, "ls_h2l300000000")
        val binary = lesson.sections[1].items.single { it.id == "q_h2l3q2000000" }
        assertEquals("true_false", binary.type)
        assertEquals("exact", binary.scoring?.rule)
        // 样例里正确选项是「错误」（第二个选项）→ 这道判断题答案应为 false。
        assertEquals(false, binary.scoring?.spec?.get("answer")?.jsonPrimitive?.boolean)
        // 题目内容（「你喝茶还是喝咖啡吗？」）作为题干显示。
        assertEquals("hanzi_text", binary.stem.single().type)
        val chars = binary.stem.single().data["chars"] as JsonArray
        assertEquals("你", (chars[0] as JsonObject)["c"]?.jsonPrimitive?.content)
    }

    @Test
    fun 多选写set判分与现有选项形状() {
        val lesson = lessonOf(document1, LearnSamples.PACK1, knowledge1, "ls_h1l400000000")
        val multi = lesson.sections[1].items.first { it.id == "q_h1l4q1000000" }
        assertEquals("multi_choice", multi.type)
        // XLG-CS-3：不再写 layout / columns（旧数据的这两个字段由插件忽略）。
        assertNull(multi.payload["layout"])
        assertNull(multi.payload["columns"])
        assertEquals(4, (multi.payload["options"] as JsonArray).size)
        assertEquals("set", multi.scoring?.rule)
        val answer = multi.scoring?.spec?.get("answer") as JsonArray
        assertEquals(
            listOf("opt_h1l4q1o10000", "opt_h1l4q1o20000"),
            answer.map { it.jsonPrimitive.content },
        )
        assertEquals("all_or_nothing", multi.scoring?.spec?.get("mode")?.jsonPrimitive?.content)
    }

    @Test
    fun 题组展开成每题一步且共享材料只挂在题组上() {
        val lesson = lessonOf(document1, LearnSamples.PACK1, knowledge1, "ls_h1l300000000")
        val reading = lesson.sections.first { it.kind == "se_h1l3s3000000" }
        assertEquals(listOf("q_h1l3r1q10000", "q_h1l3r1q20000"), reading.items.map { it.id })
        assertTrue(reading.items.all { it.type == "single_choice" })
        // CC-0：同组小题 group.id 相同，shared 一份、index / count 标出第几题。
        val groups = reading.items.map { it.group ?: error("题组信息缺失") }
        assertEquals(listOf("gr_h1l3r1000000", "gr_h1l3r1000000"), groups.map { it.id })
        assertEquals(listOf(0, 1), groups.map { it.index })
        assertEquals(listOf(2, 2), groups.map { it.count })
        val shared = groups.first().shared
        assertEquals(1, shared.size)
        assertEquals("passage", shared.single().type)
        val sentences = shared.single().data["sentences"] as JsonArray
        assertEquals(4, sentences.size)
        val firstChars = (sentences[0] as JsonObject)["chars"] as JsonArray
        assertEquals("大", (firstChars[0] as JsonObject)["c"]?.jsonPrimitive?.content)
        assertTrue(groups.all { it.shared == shared }, "同组小题共享同一份材料")
        // 共享材料不再复制进每题题干；引擎在 CC-4 前把 group.shared 拼在题干前面显示。
        assertTrue(reading.items.all { it.stem.isEmpty() })
        // Item.toStep 把 group / hints 透传给播放步骤。
        assertEquals(groups.first(), reading.items.first().toStep().group)
    }

    @Test
    fun 后端样例的题目提示传进Item和Step() {
        val lesson = lessonOf(document1, LearnSamples.PACK1, knowledge1, "ls_h1l100000000")
        val single = lesson.sections[1].items.first { it.id == "q_h1l1q1000000" }
        assertEquals(listOf("对老师要有礼貌。"), single.hints.map { it[Langs.ZH] })
        assertEquals(single.hints, single.toStep().hints)
        // 后端 hints 为空数组的题：Item.hints 为空。
        val binary = lesson.sections[1].items.first { it.id == "q_h1l1q2000000" }
        assertTrue(binary.hints.isEmpty())
        // 另一课里的独立题也带提示（q_h1l3q2000000）。
        val other = lessonOf(document1, LearnSamples.PACK1, knowledge1, "ls_h1l300000000")
        val input = other.sections[1].items.first { it.id == "q_h1l3q2000000" }
        assertTrue(input.hints.isNotEmpty())
        assertNull(input.group)
    }

    @Test
    fun 题的材料组件进入题干() {
        val lesson = lessonOf(document2, LearnSamples.PACK2, knowledge2, "ls_h2l100000000")
        val item = lesson.sections[1].items.single { it.id == "q_h2l1q1000000" }
        val image = item.stem.single()
        assertEquals("image", image.type)
        val url = ((image.data["image"] as JsonObject)["url"] as JsonPrimitive).content
        assertTrue("/versions/0.1.0/media/media_a4c91faa" in url)
    }

    @Test
    fun 未适配的组件与过高版本按现有降级跳过() {
        val card = CardDocument(
            id = "cd_x",
            components = listOf(
                ComponentInstance(id = "ci_video", type = "video"),
                ComponentInstance(id = "ci_text", type = "text", payload = JsonObject(mapOf("body" to localizedJson(com.echinese.core.model.LocalizedText.of(Langs.ZH to "讲解"))))),
            ),
        )
        val question = QuestionDocument(
            id = "q_x",
            answer = ComponentInstance(id = "a", type = "match"),
        )
        val highVersion = QuestionDocument(
            id = "q_y",
            answer = ComponentInstance(id = "a2", type = "choice", version = 2),
        )
        val doc = CourseDocument(
            id = "cr_x",
            outline = listOf(
                CourseOutlineNode.UnitNode(
                    UnitDocument(
                        id = "un_x",
                        lessons = listOf(
                            LessonDocument(
                                id = "ls_x",
                                sections = listOf(
                                    SectionDocument(id = "se_x", items = listOf(card, question, highVersion)),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        )
        val lesson = doc.convertLesson("ls_x", 1, { "u/$it" }, emptyMap(), { Langs.ZH })!!.lesson
        assertEquals(listOf("cd_x"), lesson.sections[0].items.map { it.id })
        assertEquals("composite_card", lesson.sections[0].items.single().type)
        val blocks = lesson.sections[0].items.single().payload["blocks"] as JsonArray
        assertEquals(listOf("text"), blocks.map { (it as JsonObject).string("kind") })
    }

    @Test
    fun 字词条目缺失时该步骤跳过() {
        val lesson = lessonOf(document1, LearnSamples.PACK1, emptyMap(), "ls_h1l100000000")
        assertTrue(lesson.sections[0].items.none { it.type == "word_card" })
        assertNotNull(lesson.sections[0].items.firstOrNull { it.type == "composite_card" })
        // 字词块缺条目时跳过它，同一张卡的文字块仍然显示。
        val card = lesson.sections[0].items.first { it.id == "cd_h1l1c1000000" }
        val blocks = card.payload["blocks"] as JsonArray
        assertEquals(listOf("text"), blocks.map { (it as JsonObject).string("kind") })
    }

    @Test
    fun translatable选项按界面语言取译文() {
        val component = ComponentInstance(
            id = "ci_choice",
            type = "choice",
            payload = JsonObject(
                mapOf(
                    "mode" to JsonPrimitive("single"),
                    "optionsLanguage" to JsonPrimitive("translatable"),
                    "correctOptionIds" to JsonArray(listOf(JsonPrimitive("a"))),
                    "options" to JsonArray(
                        listOf(
                            JsonObject(
                                mapOf(
                                    "id" to JsonPrimitive("a"),
                                    "text" to localizedJson(com.echinese.core.model.LocalizedText.of(Langs.ZH to "甲", Langs.EN to "A")),
                                ),
                            ),
                            JsonObject(
                                mapOf(
                                    "id" to JsonPrimitive("b"),
                                    "text" to localizedJson(com.echinese.core.model.LocalizedText.of(Langs.ZH to "乙", Langs.EN to "B")),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        )
        val context = LearnAdapterContext(
            lessonId = "ls_x",
            itemId = "q_x",
            // 组件 payload 版本（Item.version），不是课程包版本。
            version = 1,
            mediaUrl = { "u/$it" },
            uiLang = { Langs.EN },
        )
        val item = LearnChoiceAdapter.adapt(component, context).itemOrNull() ?: error("no item")
        val options = item.payload["options"] as JsonArray
        assertEquals("A", (options[0] as JsonObject)["text"]?.jsonPrimitive?.content)
        assertEquals("B", (options[1] as JsonObject)["text"]?.jsonPrimitive?.content)
    }

    @Test
    fun 标准说明key按三语取_不认识的key不显示() {
        assertEquals("输入答案", LearnLabels.instruction("stem.input")?.get(Langs.ZH))
        assertEquals("Type your answer", LearnLabels.instruction("stem.input")?.get(Langs.EN))
        assertEquals("判断对错", LearnLabels.instruction("stem.judge")?.get(Langs.ZH))
        assertNull(LearnLabels.instruction("stem.unknown"))
        assertEquals("第 2 部分", LearnLabels.section(2)[Langs.ZH])
    }

    @Test
    fun 版本号按semver转int() {
        assertEquals(1_000, learnVersionInt("0.1.0"))
        assertEquals(2_003_004, learnVersionInt("2.3.4"))
        assertEquals(0, learnVersionInt(""))
    }

    private fun lessonOf(
        document: CourseDocument,
        packId: String,
        knowledge: Map<String, KnowledgeEntry>,
        lessonId: String,
    ): CourseLesson = document.convertLesson(
        lessonId = lessonId,
        version = version,
        mediaUrl = LearnSamples.mediaUrl(packId),
        knowledge = knowledge,
        uiLang = { Langs.ZH },
    )?.lesson ?: error("lesson $lessonId not found")
}
