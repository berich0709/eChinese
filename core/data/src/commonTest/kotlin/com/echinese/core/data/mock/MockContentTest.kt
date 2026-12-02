package com.echinese.core.data.mock

import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.ParseIssues
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.Item
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.syllabus.Skill
import com.echinese.core.model.syllabus.SyllabusLevel
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

/** V-01：演示内容 repos 能按契约解析，且所有考点引用都能在考点表里找到。Q-03：HSK 3 八个真实题型。 */
class MockContentTest {
    private inline fun <reified T> read(path: String): T = EJson.decodeFromString(MockJson[path])

    private val levels: List<SyllabusLevel> = read("content/levels.json")
    private val points: List<KnowledgePoint> = read("content/points-hsk3.json")
    private val pointIds = points.map { it.id }.toSet()
    private val outline: CourseOutline = read("content/course-hsk3.json")
    private val lessons: List<CourseLesson> = outline.units.flatMap { it.lessons }.map { read("content/lessons/${it.id}.json") }
    private val summaries: List<PaperSummary> = read("content/papers.json")
    private val papers: List<PaperContent> = summaries.map { read("content/papers/${it.id}.json") }

    private val lessonItems: List<Item> = lessons.flatMap { l -> l.sections.flatMap { it.items } }
    private val paperItems: List<Item> = papers.flatMap { p -> p.parts.flatMap { part -> part.groups.flatMap { it.items } } }
    private val allItems: List<Item> = lessonItems + paperItems

    /** 新版 HSK 3 的 8 个题型（Q-03 要求）。 */
    private val hsk3Qtypes = listOf(
        "Q-3-L1", "Q-3-L2", "Q-3-L3", "Q-3-R1", "Q-3-R2", "Q-3-R3", "Q-3-W1", "Q-3-W2",
    )
    private val listeningQtypes = listOf("Q-3-L1", "Q-3-L2", "Q-3-L3")

    private val level3Qtypes: List<KnowledgePoint.QuestionType> =
        points.filterIsInstance<KnowledgePoint.QuestionType>().filter { it.level == 3 }

    @Test
    fun everythingParsesWithoutDroppedElements() {
        ParseIssues.drain()
        read<List<CourseSummary>>("content/courses.json")
        assertEquals((1..9).toList(), levels.map { it.level })
        assertTrue(points.none { it is KnowledgePoint.Unknown })
        assertEquals(9, lessons.size)
        assertTrue(papers.isNotEmpty())
        assertEquals(emptyList(), ParseIssues.drain())
    }

    @Test
    fun allPointReferencesResolve() {
        val refs = (lessonItems + paperItems).flatMap { listOfNotNull(it.primaryPointId, it.qtypeId) + it.pointIds } +
            outline.units.flatMap { u -> u.guide?.pointIds.orEmpty() + u.lessons.flatMap { it.newPointIds } } +
            lessons.flatMap { l -> l.sections.mapNotNull { it.grammarPointId } }
        assertEquals(emptyList(), refs.filter { it !in pointIds }.distinct())
    }

    /** RV-02：探索页按主题分组；HSK 3 的 13 个词都要有主题，且主题 id 都能在考纲里找到。 */
    @Test
    fun hsk3词汇与主题引用都能解析() {
        val topicIds = points.filterIsInstance<KnowledgePoint.Topic>().map { it.id }.toSet()
        val hsk3Words = points.filterIsInstance<KnowledgePoint.Word>().filter { it.level == 3 }
        assertEquals(13, hsk3Words.size)
        assertTrue(hsk3Words.all { it.topicIds.isNotEmpty() }, "HSK 3 的词都应挂主题")
        assertEquals(emptyList(), hsk3Words.flatMap { it.topicIds }.filter { it !in topicIds }.distinct())
    }

    /** Z-2：词典「字」一行要有三语字义（KnowledgePoint.Char.meaning）。 */
    @Test
    fun 每个汉字考点都有三语字义() {
        val chars = points.filterIsInstance<KnowledgePoint.Char>()
        assertTrue(chars.isNotEmpty())
        chars.forEach { char ->
            listOf(Langs.ID, Langs.EN, Langs.ZH).forEach { lang ->
                assertTrue(char.meaning[lang].isNotBlank(), "${char.id} 缺 $lang 字义")
            }
        }
    }

    /** B-7 C1 / Z-2：饮食词都挂饮食主题，考纲按主题分组时不再落到「其他」。 */
    @Test
    fun 饮食词都挂饮食主题() {
        val foodHanzi = setOf("菜", "点菜", "菜单", "服务员", "米饭", "面条", "杯", "碗", "茶", "水", "咖啡", "好吃", "辣")
        val foodWords = points.filterIsInstance<KnowledgePoint.Word>().filter { it.hanzi in foodHanzi }

        assertEquals(foodHanzi, foodWords.map { it.hanzi }.toSet())
        foodWords.forEach { word ->
            assertTrue("T-3-饮食" in word.topicIds, "${word.id} 没有挂饮食主题")
        }
    }

    @Test
    fun everyLessonHasFiveSectionsAndDialogueMaterial() {
        lessons.forEach { l ->
            assertEquals(SectionKind.ALL, l.sections.map { it.kind }, l.id)
            assertTrue(l.sections.first().material != null, "${l.id} 课文环节缺 material")
            assertTrue(l.sections.single { it.kind == SectionKind.GRAMMAR }.grammarPointId != null, "${l.id} 缺语法点")
        }
    }

    @Test
    fun 环节摘要写内容描述且不再重复题数() {
        // B-21：环节行副标题已有「N 题 · 约 M 分钟」，summary 再写题数会重复。
        val placeholder = Regex("""^\S+ · \d+ (题|soal|tasks)$""")
        val sections = outline.units.flatMap { it.lessons }.flatMap { it.sections }
        val summaries = sections.flatMap { section -> section.summary.values.map { it.value } }
        assertEquals(sections.size * 3, summaries.size, "每个环节的 summary 要有印尼语、英语、中文")
        assertTrue(summaries.none { it.isBlank() }, "环节 summary 不能为空")
        assertEquals(emptyList(), summaries.filter { placeholder.matches(it) })
    }

    @Test
    fun itemIdsAreUnique() {
        val ids = (lessonItems + paperItems).map { it.id }
        assertEquals(emptyList(), ids.groupBy { it }.filter { it.value.size > 1 }.keys.toList())
    }

    @Test
    fun hsk3有八个题型且每个题型都有题() {
        assertEquals(hsk3Qtypes, level3Qtypes.map { it.id })
        assertEquals(hsk3Qtypes.toSet(), levels.single { it.level == 3 }.examStructure.map { it.id }.toSet())
        hsk3Qtypes.forEach { qtypeId ->
            assertTrue(allItems.any { it.qtypeId == qtypeId }, "$qtypeId 没有题")
        }
        // 作答题都落在 8 个题型里；词卡 / 跟读不是考试题，允许没有题型。
        val tagged = allItems.mapNotNull { it.qtypeId }
        assertEquals(emptyList(), tagged.filter { it !in hsk3Qtypes }.distinct())
        assertTrue(allItems.filter { it.qtypeId == null }.all { it.type == "word_card" || it.type == "record" })
    }

    @Test
    fun 每个听力题型至少六题() {
        listeningQtypes.forEach { qtypeId ->
            val count = allItems.count { it.qtypeId == qtypeId }
            assertTrue(count >= 6, "$qtypeId 只有 $count 题，至少 6 题")
        }
    }

    @Test
    fun 分项卷与题型一一对应() {
        val sections = papers.filter { it.kind == "section" }
        assertEquals(hsk3Qtypes.toSet(), sections.map { it.id.removePrefix("section-") }.toSet())
        sections.forEach { paper ->
            val qtypeId = paper.id.removePrefix("section-")
            val qtype = level3Qtypes.single { it.id == qtypeId }
            assertEquals(1, paper.parts.size, "${paper.id} 应只有一个部分")
            val part = paper.parts.single()
            val items = part.groups.flatMap { it.items }
            assertTrue(items.size in 6..8, "${paper.id} 有 ${items.size} 题，要求 6–8 题")
            assertTrue(items.all { it.qtypeId == qtypeId }, "${paper.id} 混入了别的题型")
            assertEquals(qtype.part, part.part, "${paper.id} 的部分与题型不符")
            assertEquals(items.size, summaries.single { it.id == paper.id }.questionCount)
        }
    }

    @Test
    fun 模考覆盖八个题型且题数在二十到三十之间() {
        val mock = papers.single { it.kind == "mock" }
        assertEquals(listOf(Skill.LISTENING, Skill.READING, Skill.WRITING), mock.parts.map { it.part })
        val items = mock.parts.flatMap { it.groups }.flatMap { it.items }
        assertTrue(items.size in 20..30, "模考 ${items.size} 题，要求 20–30 题")
        assertEquals(hsk3Qtypes.toSet(), items.mapNotNull { it.qtypeId }.toSet())
    }

    @Test
    fun 排序题题干只给学习者语言() {
        val reorder = allItems.filter { it.qtypeId == "Q-3-W1" }
        assertTrue(reorder.isNotEmpty())
        val textBlocks = reorder.flatMap { it.stem }.filter { it.type == "text" }
        assertTrue(textBlocks.isNotEmpty(), "排序题应有 text 题干（原句）")
        textBlocks.forEach { block ->
            val text = block.data["text"]?.jsonObject ?: fail("text 题干缺 data.text")
            assertFalse("zh" in text.keys, "排序题题干不能给中文原句：$text")
            assertTrue(text.keys.all { it == "id" || it == "en" }, "题干只写学习者语言：$text")
        }
    }

    @Test
    fun 听力题音频用tts且可跳过() {
        val listening = allItems.filter { it.qtypeId in listeningQtypes }
        assertTrue(listening.isNotEmpty())
        listening.forEach { item ->
            assertEquals("listening", item.skippable, "${item.id} 应可跳过")
            val audio = item.stem.firstOrNull { it.type == "audio" } ?: fail("${item.id} 缺音频")
            val url = (audio.data["audio"] as? JsonObject)?.get("url")?.jsonPrimitive?.content.orEmpty()
            assertTrue(url.startsWith("tts:"), "${item.id} 音频不是 tts：$url")
        }
    }
}
