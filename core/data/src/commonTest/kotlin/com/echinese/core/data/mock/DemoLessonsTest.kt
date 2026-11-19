package com.echinese.core.data.mock

import com.echinese.core.model.EJson
import com.echinese.core.model.ParseIssues
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.Step
import com.echinese.core.model.exam.Paper
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * U-17：演示课时改成「先教后练」后的内容约束。
 * 直接解析生成器写入 demo/lessons.json / demo/paper_full.json 的数据，
 * 这样内容回归不依赖界面，也能确保仓库里的生成结果和生成器一致。
 */
class DemoLessonsTest {
    private val lessons: List<Lesson> = EJson.decodeFromString(
        ListSerializer(Lesson.serializer()),
        MockJson["demo/lessons.json"],
    )
    private val papers: List<Paper> = EJson.decodeFromString(
        ListSerializer(Paper.serializer()),
        MockJson["demo/paper_full.json"],
    )

    private val answerable: List<Step> = lessons.flatMap { it.steps }.filter { it.scoring != null }

    private val paperItems: List<Step> = papers.flatMap { paper ->
        paper.sections.flatMap { section -> section.groups.flatMap { group -> group.items } }
    }

    private fun l1Lessons(): List<Lesson> = lessons.filter { it.id.matches(Regex("ls-u\\dl1")) }

    @Test
    fun 演示课时都能解析且没有步骤被丢弃() {
        ParseIssues.drain()
        val reread = EJson.decodeFromString(ListSerializer(Lesson.serializer()), MockJson["demo/lessons.json"])
        val issues = ParseIssues.drain()
        assertTrue(issues.isEmpty(), issues.toString())
        assertEquals(10, reread.size)
        reread.forEach { lesson ->
            assertTrue(lesson.steps.isNotEmpty(), "${lesson.id} 没有步骤")
        }
    }

    @Test
    fun 每课八到十二步且l1十到十二步() {
        assertEquals(10, lessons.size)
        lessons.forEach { lesson ->
            assertTrue(lesson.steps.size in 8..12, "${lesson.id} 有 ${lesson.steps.size} 步")
        }
        assertEquals(2, l1Lessons().size)
        l1Lessons().forEach { lesson ->
            assertTrue(lesson.steps.size in 10..12, "${lesson.id} 有 ${lesson.steps.size} 步")
        }
    }

    @Test
    fun l1每个词卡后紧跟考这个词的单选() {
        l1Lessons().forEach { lesson ->
            assertEquals(
                lesson.steps.count { it.type == "word_card" },
                lesson.steps.count { it.type == "single_choice" },
                "${lesson.id} 的词卡和单选数量不一致",
            )
            // 去掉中间的配对汇总后，词卡和单选必须严格交替
            assertEquals(
                List(lesson.steps.count { it.type == "word_card" }) { listOf("word_card", "single_choice") }.flatten(),
                lesson.steps.filter { it.type != "match" }.map { it.type },
                "${lesson.id} 的词卡和单选没有严格交替",
            )
            val matchIndex = lesson.steps.indexOfFirst { it.type == "match" }
            assertTrue(matchIndex in 6..8, "${lesson.id} 的配对汇总在第 $matchIndex 步，不在 3–4 个词之后")
            lesson.steps.forEachIndexed { index, step ->
                if (step.type != "word_card") return@forEachIndexed
                val word = step.payload["word"]!!.jsonObject
                val hanzi = word["hanzi"]!!.jsonPrimitive.content
                val next = lesson.steps.getOrNull(index + 1)
                assertNotNull(next, "${lesson.id} 的 ${step.id} 后没有步骤")
                assertEquals("single_choice", next.type, "${lesson.id} 的 ${step.id} 后不是单选")
                assertTrue(
                    next.knowledge.contains("word:$hanzi"),
                    "${lesson.id} 的 ${step.id} 后不是考「$hanzi」：${next.knowledge}",
                )
                val answerId = next.scoring!!.spec["answer"]!!.jsonPrimitive.content
                val answer = next.payload["options"]!!.jsonArray
                    .map { it.jsonObject }
                    .first { it["id"]!!.jsonPrimitive.content == answerId }
                val expected = if (next.kind == "listening") hanzi else {
                    word["meaning"]!!.jsonObject["id"]!!.jsonPrimitive.content
                }
                assertEquals(
                    expected,
                    answer["text"]!!.jsonPrimitive.content,
                    "${lesson.id} 的 ${step.id} 后面的单选题答案不对",
                )
            }
        }
    }

    @Test
    fun 每个词卡的例句都包含这个词() {
        val cards = lessons.flatMap { it.steps }.filter { it.type == "word_card" }
        assertTrue(cards.isNotEmpty())
        cards.forEach { step ->
            val word = step.payload["word"]!!.jsonObject
            val hanzi = word["hanzi"]!!.jsonPrimitive.content
            val examples = word["examples"]!!.jsonArray
            assertTrue(examples.isNotEmpty(), "${step.id} 没有例句")
            examples.forEach { example ->
                val text = example.jsonObject["chars"]!!.jsonArray
                    .joinToString("") { it.jsonObject["c"]!!.jsonPrimitive.content }
                assertTrue(text.contains(hanzi), "${step.id} 的例句「$text」不含「$hanzi」")
            }
        }
    }

    @Test
    fun 每个作答题都有知识点和三语解析() {
        assertTrue(answerable.isNotEmpty())
        answerable.forEach { step ->
            assertTrue(step.knowledge.isNotEmpty(), "${step.id} 缺 knowledge")
            assertTrue(
                step.knowledge.any { it.startsWith("word:") || it.startsWith("grammar:") },
                "${step.id} 缺 word:/grammar: 标签：${step.knowledge}",
            )
            val explanation = assertNotNull(step.explanation, "${step.id} 缺 explanation")
            listOf("id", "en", "zh").forEach { lang ->
                assertTrue(
                    !explanation.values[lang].isNullOrBlank(),
                    "${step.id} 的 explanation 缺 $lang：${explanation.values}",
                )
            }
        }
    }

    @Test
    fun 复习课覆盖本单元所有题型() {
        listOf("u1", "u2").forEach { unit ->
            val unitTypes = lessons
                .filter { it.id.startsWith("ls-$unit") && !it.id.endsWith("l5") }
                .flatMap { it.steps }
                .map { it.type }
                .toSet()
            val review = lessons.first { it.id == "ls-${unit}l5" }
            val reviewTypes = review.steps.map { it.type }.toSet()
            assertEquals(unitTypes, reviewTypes, "$unit 复习课题型不全")
            assertTrue(reviewTypes.size >= 10, "$unit 复习课只有 ${reviewTypes.size} 种题型")
        }
    }

    @Test
    fun 试卷作答题也带知识点和三语解析() {
        assertTrue(paperItems.isNotEmpty())
        paperItems.filter { it.scoring != null }.forEach { step ->
            assertTrue(step.knowledge.isNotEmpty(), "${step.id} 缺 knowledge")
            assertTrue(
                step.knowledge.any { it.startsWith("word:") || it.startsWith("grammar:") },
                "${step.id} 缺 word:/grammar: 标签：${step.knowledge}",
            )
            val explanation = assertNotNull(step.explanation, "${step.id} 缺 explanation")
            listOf("id", "en", "zh").forEach { lang ->
                assertTrue(
                    !explanation.values[lang].isNullOrBlank(),
                    "${step.id} 的 explanation 缺 $lang：${explanation.values}",
                )
            }
        }
    }

    @Test
    fun 考试填空题不泄露中文答案() {
        val fillBlanks = paperItems.filter { it.type == "fill_blank" }
        assertTrue(fillBlanks.isNotEmpty())
        fillBlanks.forEach { step ->
            val translation = assertNotNull(
                step.payload["translation"] as? JsonObject,
                "${step.id} 没有译文",
            )
            assertNull(translation["zh"], "${step.id} 的译文仍含中文")
            assertNotNull(translation["id"], "${step.id} 缺印尼语译文")
            assertNotNull(translation["en"], "${step.id} 缺英语译文")
        }
    }

    @Test
    fun 考试组字题提示不显示目标字() {
        val composes = paperItems.filter { it.type == "char_compose" }
        assertTrue(composes.isNotEmpty())
        composes.forEach { step ->
            val result = step.payload["result"]!!.jsonPrimitive.content
            val meaning = step.payload["target"]!!.jsonObject["meaning"]!!.jsonObject
            assertNull(meaning["zh"], "${step.id} 的提示仍含中文目标字")
            meaning.values.forEach { value ->
                assertTrue(
                    value.jsonPrimitive.content != result,
                    "${step.id} 的提示直接显示了目标字「$result」",
                )
            }
        }
    }
}
