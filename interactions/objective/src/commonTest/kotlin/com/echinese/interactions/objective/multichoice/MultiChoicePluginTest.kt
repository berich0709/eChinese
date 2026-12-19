package com.echinese.interactions.objective.multichoice

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.kit.AnswerMarkKind
import com.echinese.engine.step.kit.AnswerMarkTone
import com.echinese.engine.step.kit.optionLetter
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** I-02 多选：解码、编码往返、勾选切换、set 判分结果解析和检查后的对错标记。 */
class MultiChoicePluginTest {
    private fun option(id: String, text: String? = null, pinyin: String? = null) = buildJsonObject {
        put("id", id)
        put("render", "text")
        if (text != null) put("text", text)
        if (pinyin != null) put("pinyin", pinyin)
    }

    private fun payload(vararg options: JsonObject) = buildJsonObject {
        put("options", buildJsonArray { options.forEach { add(it) } })
    }

    /** 与 core/model/src/commonTest/resources/steps/multi_choice.json 同构：六个选项（旧数据的 columns 忽略）。 */
    private val sample = MultiChoicePlugin.decode(
        payload(
            option("he2", "河", "hé"),
            option("he1", "喝", "hē"),
            option("hai", "海", "hǎi"),
            option("chi", "吃", "chī"),
            option("tang", "汤", "tāng"),
            option("jiu", "酒", "jiǔ"),
        ),
    )

    private fun checkResult(vararg expected: String): ScoreResult = ScoreResult.Graded(
        score = 0.0,
        detail = buildJsonObject {
            put("expected", buildJsonArray { expected.forEach { add(JsonPrimitive(it)) } })
        },
    )

    @Test
    fun 解码示例payload保留选项顺序() {
        assertEquals(6, sample.options.size)
        assertEquals(listOf("he2", "he1", "hai", "chi", "tang", "jiu"), sample.options.map(sample::idOf))
        assertEquals("河", sample.options[0]["text"]?.jsonPrimitive?.content)
        assertEquals("hé", sample.options[0]["pinyin"]?.jsonPrimitive?.content)
    }

    @Test
    fun 旧grid载荷也能解码并按列表渲染() {
        val legacy = MultiChoicePlugin.decode(
            buildJsonObject {
                put("layout", "grid")
                put("columns", 3)
                put("selectCount", 2)
                put(
                    "options",
                    buildJsonArray {
                        add(option("a", "河"))
                        add(option("b", "海"))
                    },
                )
            },
        )
        assertEquals(listOf("a", "b"), legacy.options.map(legacy::idOf))
        assertEquals(2, legacy.selectCount)
    }

    @Test
    fun 字母序号按位置从A开始() {
        assertEquals("A", optionLetter(0))
        assertEquals("B", optionLetter(1))
        assertEquals("C", optionLetter(2))
        assertEquals("D", optionLetter(3))
        assertEquals("Z", optionLetter(25))
        assertEquals("AA", optionLetter(26))
    }

    @Test
    fun 提交后正确项标正确答案_错选标你的答案_整题答对只标你的答案() {
        val response = MultiChoiceResponse(listOf("he2", "he1"))
        val result = checkResult("he2", "hai")

        // 整题答对：只给选中的正确项标「你的答案」（绿），不重复标「正确答案」。
        val allCorrect = ScoreResult.Graded(
            score = 1.0,
            detail = buildJsonObject {
                put("expected", buildJsonArray {
                    add(JsonPrimitive("he2"))
                    add(JsonPrimitive("hai"))
                })
            },
        )
        val correctResponse = MultiChoiceResponse(listOf("he2", "hai"))
        assertEquals(
            AnswerMarkKind.YourAnswer to AnswerMarkTone.Success,
            MultiChoiceLogic.markOf("he2", correctResponse, StepPhase.Checked, StepMode.Learn, allCorrect)
                ?.let { it.kind to it.tone },
        )
        assertNull(MultiChoiceLogic.markOf("he1", correctResponse, StepPhase.Checked, StepMode.Learn, allCorrect))

        // 答错 / 部分分：正确项标「正确答案」（绿），选中的正确项标「你的答案」（绿），错选标「你的答案」（红）。
        assertEquals(
            AnswerMarkKind.CorrectAnswer to AnswerMarkTone.Success,
            MultiChoiceLogic.markOf("hai", response, StepPhase.Checked, StepMode.Learn, result)?.let { it.kind to it.tone },
        )
        assertEquals(
            AnswerMarkKind.YourAnswer to AnswerMarkTone.Success,
            MultiChoiceLogic.markOf("he2", response, StepPhase.Checked, StepMode.Learn, result)?.let { it.kind to it.tone },
        )
        assertEquals(
            AnswerMarkKind.YourAnswer to AnswerMarkTone.Danger,
            MultiChoiceLogic.markOf("he1", response, StepPhase.Checked, StepMode.Learn, result)?.let { it.kind to it.tone },
        )
        assertNull(MultiChoiceLogic.markOf("chi", response, StepPhase.Checked, StepMode.Learn, result))
        assertNull(MultiChoiceLogic.markOf("he1", response, StepPhase.Answering, StepMode.Learn, result))
    }

    @Test
    fun 考试模式只标你的答案不显示对错() {
        val response = MultiChoiceResponse(listOf("he2", "he1"))
        val result = checkResult("he2", "hai")
        assertEquals(
            AnswerMarkKind.YourAnswer to AnswerMarkTone.Neutral,
            MultiChoiceLogic.markOf("he1", response, StepPhase.Checked, StepMode.Exam, result)?.let { it.kind to it.tone },
        )
        // 没选的正确项在考试模式下不标「正确答案」。
        assertNull(MultiChoiceLogic.markOf("hai", response, StepPhase.Checked, StepMode.Exam, result))
    }

    @Test
    fun 答案标签三语齐全() {
        listOf(MultiChoiceStrings.id, MultiChoiceStrings.en, MultiChoiceStrings.zh).forEach { table ->
            assertTrue("multichoice.your_answer" in table, table.toString())
            assertTrue("multichoice.correct_answer" in table, table.toString())
        }
        assertEquals("你的答案", MultiChoiceStrings.zh["multichoice.your_answer"])
        assertEquals("正确答案", MultiChoiceStrings.zh["multichoice.correct_answer"])
    }

    @Test
    fun 按selectCount报还差项数() {
        val limited = MultiChoicePlugin.decode(
            buildJsonObject {
                put("selectCount", 2)
                put(
                    "options",
                    buildJsonArray {
                        add(option("a", "我是学生。"))
                        add(option("b", "他是老师。"))
                        add(option("c", "我学生是。"))
                    },
                )
            },
        )
        assertEquals(2, MultiChoicePlugin.pendingCheckCount(limited, null))
        assertEquals(1, MultiChoicePlugin.pendingCheckCount(limited, MultiChoiceResponse(listOf("a"))))
        assertEquals(0, MultiChoicePlugin.pendingCheckCount(limited, MultiChoiceResponse(listOf("a", "b"))))
    }

    @Test
    fun 解码selectCount_缺省或非法为null() {
        fun payloadWith(count: kotlinx.serialization.json.JsonElement?) = buildJsonObject {
            put(
                "options",
                buildJsonArray {
                    add(option("a", "河"))
                    add(option("b", "海"))
                    add(option("c", "汤"))
                },
            )
            if (count != null) put("selectCount", count)
        }
        assertEquals(2, MultiChoicePlugin.decode(payloadWith(JsonPrimitive(2))).selectCount)
        assertEquals(1, MultiChoicePlugin.decode(payloadWith(JsonPrimitive(1))).selectCount)
        assertEquals(3, MultiChoicePlugin.decode(payloadWith(JsonPrimitive(3))).selectCount)
        assertNull(MultiChoicePlugin.decode(payloadWith(null)).selectCount)
        assertNull(MultiChoicePlugin.decode(payloadWith(JsonPrimitive(0))).selectCount)
        assertNull(MultiChoicePlugin.decode(payloadWith(JsonPrimitive(4))).selectCount)
        assertNull(MultiChoicePlugin.decode(payloadWith(JsonPrimitive("two"))).selectCount)
    }

    @Test
    fun pendingCheckCount报还差的项数_没有限选为null() {
        val limited = MultiChoicePlugin.decode(
            buildJsonObject {
                put("selectCount", 2)
                put(
                    "options",
                    buildJsonArray {
                        add(option("a", "河"))
                        add(option("b", "海"))
                        add(option("c", "汤"))
                    },
                )
            },
        )
        // 未选、部分选择、选满：引擎据此显示「还要选 N 项」并禁用「检查」。
        assertEquals(2, MultiChoicePlugin.pendingCheckCount(limited, null))
        assertEquals(1, MultiChoicePlugin.pendingCheckCount(limited, MultiChoiceResponse(listOf("a"))))
        assertEquals(0, MultiChoicePlugin.pendingCheckCount(limited, MultiChoiceResponse(listOf("a", "b"))))
        // 没有 selectCount 时保持现状：待检查项数为 null，引擎只按「有无作答」判断。
        assertNull(MultiChoicePlugin.pendingCheckCount(sample, MultiChoiceResponse(listOf("he2"))))
    }

    @Test
    fun 解码非法payload抛PayloadException() {
        assertFailsWith<PayloadException> { MultiChoicePlugin.decode(JsonObject(emptyMap())) }
        assertFailsWith<PayloadException> {
            MultiChoicePlugin.decode(payload(option("a", "河")))
        }
        assertFailsWith<PayloadException> {
            MultiChoicePlugin.decode(
                buildJsonObject {
                    put("options", buildJsonArray { add(JsonPrimitive("not-an-object")) })
                },
            )
        }
        assertFailsWith<PayloadException> {
            MultiChoicePlugin.decode(
                buildJsonObject {
                    put("options", buildJsonArray {
                        add(buildJsonObject { put("text", "河") })
                        add(option("b", "海"))
                    })
                },
            )
        }
        assertFailsWith<PayloadException> {
            MultiChoicePlugin.decode(payload(option("same", "河"), option("same", "海")))
        }
    }

    @Test
    fun 编码为answer数组且不含selected别名() {
        val response = MultiChoiceResponse(listOf("he2", "hai"))
        val encoded = MultiChoicePlugin.encodeResponse(response)
        assertEquals("""["he2","hai"]""", encoded["answer"].toString())
        assertNull(encoded["selected"])
        assertEquals(response, MultiChoicePlugin.decodeResponse(encoded))
    }

    @Test
    fun 解码只读answer并忽略坏元素() {
        val decoded = MultiChoicePlugin.decodeResponse(
            buildJsonObject {
                put("answer", buildJsonArray {
                    add(JsonPrimitive("he2"))
                    add(JsonPrimitive(""))
                    add(JsonPrimitive(7))
                    add(buildJsonObject { put("bad", "data") })
                })
            },
        )
        assertEquals(listOf("he2"), decoded.answer)

        assertEquals(MultiChoiceResponse(), MultiChoicePlugin.decodeResponse(JsonObject(emptyMap())))
    }

    @Test
    fun 点击切换选中项_全部取消时返回null() {
        val first = MultiChoiceLogic.toggle(null, "he2")
        assertEquals(listOf("he2"), first?.answer)
        assertTrue(MultiChoiceLogic.isSelected(first, "he2"))
        assertFalse(MultiChoiceLogic.isSelected(first, "hai"))

        val second = MultiChoiceLogic.toggle(first, "hai")
        assertEquals(listOf("he2", "hai"), second?.answer)

        val removed = MultiChoiceLogic.toggle(second, "he2")
        assertEquals(listOf("hai"), removed?.answer)

        assertNull(MultiChoiceLogic.toggle(removed, "hai"))
    }

    @Test
    fun 选满selectCount后不可再加_已选可取消() {
        val first = MultiChoiceLogic.toggle(null, "a", limit = 2)
        assertEquals(listOf("a"), first?.answer)
        val second = MultiChoiceLogic.toggle(first, "b", limit = 2)
        assertEquals(listOf("a", "b"), second?.answer)
        // 选满后点第三个选项：作答不变，不能再选。
        val blocked = MultiChoiceLogic.toggle(second, "c", limit = 2)
        assertEquals(listOf("a", "b"), blocked?.answer)
        // 已选的仍可取消；取消后又能选新的一项。
        val removed = MultiChoiceLogic.toggle(blocked, "a", limit = 2)
        assertEquals(listOf("b"), removed?.answer)
        val again = MultiChoiceLogic.toggle(removed, "c", limit = 2)
        assertEquals(listOf("b", "c"), again?.answer)
        // 没有 selectCount 时不限选。
        assertEquals(listOf("a", "b", "c"), MultiChoiceLogic.toggle(second, "c")?.answer)
    }

    @Test
    fun 限选的状态与剩余项数() {
        val one = MultiChoiceResponse(listOf("a"))
        val two = MultiChoiceResponse(listOf("a", "b"))
        assertFalse(MultiChoiceLogic.isFull(one, 2))
        assertTrue(MultiChoiceLogic.isFull(two, 2))
        assertFalse(MultiChoiceLogic.isFull(two, null))
        assertEquals(1, MultiChoiceLogic.remaining(one, 2))
        assertEquals(0, MultiChoiceLogic.remaining(two, 2))
        assertNull(MultiChoiceLogic.remaining(two, null))
        assertNull(MultiChoiceLogic.remaining(null, null))
    }

    @Test
    fun 作答中选满后其余选项禁用_已选仍高亮() {
        val full = MultiChoiceResponse(listOf("a", "b"))
        assertEquals(
            OptionVisual.Disabled,
            MultiChoiceLogic.visualOf("c", full, StepPhase.Answering, StepMode.Learn, null, limit = 2),
        )
        assertEquals(
            OptionVisual.Selected,
            MultiChoiceLogic.visualOf("a", full, StepPhase.Answering, StepMode.Learn, null, limit = 2),
        )
        // 没选满 / 没有限选时其余选项照常可选。
        assertEquals(
            OptionVisual.Normal,
            MultiChoiceLogic.visualOf("c", MultiChoiceResponse(listOf("a")), StepPhase.Answering, StepMode.Learn, null, limit = 2),
        )
        assertEquals(
            OptionVisual.Normal,
            MultiChoiceLogic.visualOf("c", full, StepPhase.Answering, StepMode.Learn, null),
        )
    }

    @Test
    fun 选项feedback按讲解语言取_坏数据返回null() {
        val option = buildJsonObject {
            put("id", "a")
            put(
                "feedback",
                buildJsonObject {
                    put("id", "Perhatikan nada kedua.")
                    put("en", "Watch the second tone.")
                },
            )
        }
        assertEquals("Perhatikan nada kedua.", optionFeedbackText(option, "id"))
        assertEquals("Watch the second tone.", optionFeedbackText(option, "en"))
        // 没有该语言译文时按 LocalizedText 回退链取。
        assertEquals("Perhatikan nada kedua.", optionFeedbackText(option, "zh"))
        assertNull(optionFeedbackText(buildJsonObject { put("id", "a") }, "id"))
        assertNull(optionFeedbackText(buildJsonObject { put("feedback", JsonPrimitive("oops")) }, "id"))
        assertNull(
            optionFeedbackText(
                buildJsonObject { put("feedback", buildJsonObject { put("id", "   ") }) },
                "id",
            ),
        )
    }

    @Test
    fun 标准答案从set规则的expected解析_缺失或坏数据返回空() {
        assertEquals(setOf("he2", "hai"), MultiChoiceLogic.expectedIds(checkResult("he2", "hai")))
        assertEquals(emptySet(), MultiChoiceLogic.expectedIds(null))
        assertEquals(emptySet(), MultiChoiceLogic.expectedIds(ScoreResult.Ungraded))
        assertEquals(emptySet(), MultiChoiceLogic.expectedIds(ScoreResult.Graded(0.0)))
        assertEquals(
            setOf("he2"),
            MultiChoiceLogic.expectedIds(
                ScoreResult.Graded(
                    0.0,
                    detail = buildJsonObject {
                        put("expected", buildJsonArray {
                            add(JsonPrimitive("he2"))
                            add(JsonPrimitive(""))
                            add(buildJsonObject { put("bad", "data") })
                        })
                    },
                ),
            ),
        )
    }

    @Test
    fun 检查后应选标绿误选标红_其余禁用() {
        val response = MultiChoiceResponse(listOf("he2", "he1"))
        val result = checkResult("he2", "hai", "tang", "jiu")

        assertEquals(OptionVisual.Right, MultiChoiceLogic.visualOf("he2", response, StepPhase.Checked, StepMode.Learn, result))
        assertEquals(OptionVisual.Right, MultiChoiceLogic.visualOf("hai", response, StepPhase.Checked, StepMode.Learn, result))
        assertEquals(OptionVisual.Wrong, MultiChoiceLogic.visualOf("he1", response, StepPhase.Checked, StepMode.Learn, result))
        assertEquals(OptionVisual.Disabled, MultiChoiceLogic.visualOf("chi", response, StepPhase.Checked, StepMode.Learn, result))
    }

    @Test
    fun 作答中显示选中_考试模式即使已出分也不标对错() {
        val response = MultiChoiceResponse(listOf("he2"))
        assertEquals(OptionVisual.Selected, MultiChoiceLogic.visualOf("he2", response, StepPhase.Answering, StepMode.Learn, null))
        assertEquals(OptionVisual.Normal, MultiChoiceLogic.visualOf("hai", response, StepPhase.Answering, StepMode.Learn, null))

        val result = checkResult("he2", "hai")
        assertEquals(OptionVisual.Selected, MultiChoiceLogic.visualOf("he2", response, StepPhase.Checked, StepMode.Exam, result))
        assertEquals(OptionVisual.Normal, MultiChoiceLogic.visualOf("hai", response, StepPhase.Checked, StepMode.Exam, result))
    }

    @Test
    fun 没有标准答案时不误标红() {
        val response = MultiChoiceResponse(listOf("he2"))
        assertEquals(OptionVisual.Selected, MultiChoiceLogic.visualOf("he2", response, StepPhase.Checked, StepMode.Learn, null))
        assertEquals(OptionVisual.Disabled, MultiChoiceLogic.visualOf("hai", response, StepPhase.Checked, StepMode.Learn, null))
    }

    @Test
    fun 多选题不点选即交() {
        assertFalse(MultiChoicePlugin.submitOnSelect)
    }

    @Test
    fun 标准答案多个选项文字用顿号连接() {
        val expected = buildJsonArray {
            add(JsonPrimitive("he2"))
            add(JsonPrimitive("hai"))
            add(JsonPrimitive("tang"))
            add(JsonPrimitive("jiu"))
        }
        assertEquals("河、海、汤、酒", MultiChoicePlugin.answerText(sample, expected))
        // 顺序跟随预期答案，不按选项原始顺序重排
        assertEquals(
            "海、河",
            MultiChoicePlugin.answerText(
                sample,
                buildJsonArray {
                    add(JsonPrimitive("hai"))
                    add(JsonPrimitive("he2"))
                },
            ),
        )
    }

    @Test
    fun 多选坏数据返回null不崩溃() {
        assertNull(MultiChoicePlugin.answerText(sample, JsonPrimitive("he2")))
        assertNull(MultiChoicePlugin.answerText(sample, JsonObject(emptyMap())))
        assertNull(MultiChoicePlugin.answerText(sample, buildJsonArray {}))
        assertNull(MultiChoicePlugin.answerText(sample, buildJsonArray { add(JsonPrimitive("unknown")) }))
        assertNull(MultiChoicePlugin.answerText(sample, buildJsonArray { add(JsonPrimitive(7)) }))
        assertNull(
            MultiChoicePlugin.answerText(
                sample,
                buildJsonArray {
                    add(JsonPrimitive("he2"))
                    add(buildJsonObject { put("bad", "data") })
                },
            ),
        )
    }

    @Test
    fun 文案表三种语言键完整() {
        assertTrue(MultiChoiceStrings.problems().isEmpty(), MultiChoiceStrings.problems().joinToString())
    }
}
