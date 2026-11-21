package com.echinese.interactions.objective.componentpick

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** U-24 部件课：解码、编码往返、勾选切换、set 判分结果解析、answerText 和检查后的对错标记。 */
class ComponentPickPluginTest {
    private fun option(id: String, char: String, pinyin: String? = null) = buildJsonObject {
        put("id", id)
        put("char", char)
        if (pinyin != null) put("pinyin", pinyin)
    }

    private fun payload(vararg options: JsonObject) = buildJsonObject {
        put("component", "日")
        put("componentPinyin", "rì")
        put(
            "componentMeaning",
            buildJsonObject {
                put("id", "matahari · hari")
                put("en", "sun · day")
                put("zh", "太阳 · 日")
            },
        )
        put("options", buildJsonArray { options.forEach { add(it) } })
    }

    /** 与 core/model/src/commonTest/resources/steps/component_pick.json 同构：八个字、四列两行。 */
    private val sample = ComponentPickPlugin.decode(
        payload(
            option("ming", "明", "míng"),
            option("hao", "好", "hǎo"),
            option("zao", "早", "zǎo"),
            option("lin", "林", "lín"),
            option("shi", "时", "shí"),
            option("ta", "他", "tā"),
            option("wan", "晚", "wǎn"),
            option("men", "们", "men"),
        ),
    )

    private fun checkResult(vararg expected: String): ScoreResult = ScoreResult.Graded(
        score = 0.0,
        detail = buildJsonObject {
            put("expected", buildJsonArray { expected.forEach { add(JsonPrimitive(it)) } })
        },
    )

    @Test
    fun 解码示例payload保留部件与选项顺序() {
        assertEquals("日", sample.component)
        assertEquals("rì", sample.pinyin)
        assertEquals(
            LocalizedText.of("id" to "matahari · hari", "en" to "sun · day", "zh" to "太阳 · 日"),
            sample.meaning,
        )
        assertEquals(8, sample.options.size)
        assertEquals(
            listOf("ming", "hao", "zao", "lin", "shi", "ta", "wan", "men"),
            sample.options.map { it.id },
        )
        assertEquals("明", sample.options[0].char)
        assertEquals("míng", sample.options[0].pinyin)
    }

    @Test
    fun 部件拼音与释义可以缺省() {
        val minimal = ComponentPickPlugin.decode(
            buildJsonObject {
                put("component", "日")
                put("options", buildJsonArray { add(option("ming", "明")); add(option("hao", "好")) })
            },
        )
        assertNull(minimal.pinyin)
        assertNull(minimal.meaning)
        assertNull(minimal.options[0].pinyin)
    }

    @Test
    fun 解码非法payload抛PayloadException() {
        assertFailsWith<PayloadException> { ComponentPickPlugin.decode(JsonObject(emptyMap())) }
        assertFailsWith<PayloadException> {
            ComponentPickPlugin.decode(buildJsonObject { put("component", "日") })
        }
        assertFailsWith<PayloadException> {
            ComponentPickPlugin.decode(
                buildJsonObject {
                    put("component", "日")
                    put("options", buildJsonArray { add(option("ming", "明")) })
                },
            )
        }
        assertFailsWith<PayloadException> {
            ComponentPickPlugin.decode(
                buildJsonObject {
                    put("component", "日")
                    put("options", buildJsonArray { add(JsonPrimitive("not-an-object")) })
                },
            )
        }
        assertFailsWith<PayloadException> {
            ComponentPickPlugin.decode(
                buildJsonObject {
                    put("component", "日")
                    put("options", buildJsonArray {
                        add(buildJsonObject { put("char", "明") })
                        add(option("hao", "好"))
                    })
                },
            )
        }
        assertFailsWith<PayloadException> {
            ComponentPickPlugin.decode(
                buildJsonObject {
                    put("component", "日")
                    put("options", buildJsonArray {
                        add(buildJsonObject { put("id", "ming") })
                        add(option("hao", "好"))
                    })
                },
            )
        }
        assertFailsWith<PayloadException> {
            ComponentPickPlugin.decode(
                buildJsonObject {
                    put("component", "日")
                    put("options", buildJsonArray { add(option("same", "明")); add(option("same", "好")) })
                },
            )
        }
    }

    @Test
    fun 编码为answer数组且往返一致() {
        val response = ComponentPickResponse(listOf("ming", "zao"))
        val encoded = ComponentPickPlugin.encodeResponse(response)
        assertEquals("""["ming","zao"]""", encoded["answer"].toString())
        assertEquals(response, ComponentPickPlugin.decodeResponse(encoded))
    }

    @Test
    fun 解码只读answer并忽略坏元素() {
        val decoded = ComponentPickPlugin.decodeResponse(
            buildJsonObject {
                put("answer", buildJsonArray {
                    add(JsonPrimitive("ming"))
                    add(JsonPrimitive(""))
                    add(JsonPrimitive(7))
                    add(buildJsonObject { put("bad", "data") })
                })
            },
        )
        assertEquals(listOf("ming"), decoded.answer)

        assertEquals(ComponentPickResponse(), ComponentPickPlugin.decodeResponse(JsonObject(emptyMap())))
    }

    @Test
    fun 点击切换选中项_全部取消时返回null() {
        val first = ComponentPickLogic.toggle(null, "ming")
        assertEquals(listOf("ming"), first?.answer)
        assertTrue(ComponentPickLogic.isSelected(first, "ming"))
        assertFalse(ComponentPickLogic.isSelected(first, "zao"))

        val second = ComponentPickLogic.toggle(first, "zao")
        assertEquals(listOf("ming", "zao"), second?.answer)

        val removed = ComponentPickLogic.toggle(second, "ming")
        assertEquals(listOf("zao"), removed?.answer)

        assertNull(ComponentPickLogic.toggle(removed, "zao"))
    }

    @Test
    fun 标准答案从set规则的expected解析_缺失或坏数据返回空() {
        assertEquals(setOf("ming", "zao"), ComponentPickLogic.expectedIds(checkResult("ming", "zao")))
        assertEquals(emptySet(), ComponentPickLogic.expectedIds(null))
        assertEquals(emptySet(), ComponentPickLogic.expectedIds(ScoreResult.Ungraded))
        assertEquals(emptySet(), ComponentPickLogic.expectedIds(ScoreResult.Graded(0.0)))
        assertEquals(
            setOf("ming"),
            ComponentPickLogic.expectedIds(
                ScoreResult.Graded(
                    0.0,
                    detail = buildJsonObject {
                        put("expected", buildJsonArray {
                            add(JsonPrimitive("ming"))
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
        val response = ComponentPickResponse(listOf("ming", "hao"))
        val result = checkResult("ming", "zao", "shi", "wan")

        assertEquals(OptionVisual.Right, ComponentPickLogic.visualOf("ming", response, StepPhase.Checked, StepMode.Learn, result))
        assertEquals(OptionVisual.Right, ComponentPickLogic.visualOf("zao", response, StepPhase.Checked, StepMode.Learn, result))
        assertEquals(OptionVisual.Wrong, ComponentPickLogic.visualOf("hao", response, StepPhase.Checked, StepMode.Learn, result))
        assertEquals(OptionVisual.Disabled, ComponentPickLogic.visualOf("lin", response, StepPhase.Checked, StepMode.Learn, result))
    }

    @Test
    fun 作答中显示选中_考试模式即使已出分也不标对错() {
        val response = ComponentPickResponse(listOf("ming"))
        assertEquals(OptionVisual.Selected, ComponentPickLogic.visualOf("ming", response, StepPhase.Answering, StepMode.Learn, null))
        assertEquals(OptionVisual.Normal, ComponentPickLogic.visualOf("zao", response, StepPhase.Answering, StepMode.Learn, null))

        val result = checkResult("ming", "zao")
        assertEquals(OptionVisual.Selected, ComponentPickLogic.visualOf("ming", response, StepPhase.Checked, StepMode.Exam, result))
        assertEquals(OptionVisual.Normal, ComponentPickLogic.visualOf("zao", response, StepPhase.Checked, StepMode.Exam, result))
    }

    @Test
    fun 没有标准答案时不误标红() {
        val response = ComponentPickResponse(listOf("ming"))
        assertEquals(OptionVisual.Selected, ComponentPickLogic.visualOf("ming", response, StepPhase.Checked, StepMode.Learn, null))
        assertEquals(OptionVisual.Disabled, ComponentPickLogic.visualOf("zao", response, StepPhase.Checked, StepMode.Learn, null))
    }

    @Test
    fun 标准答案字用顿号连接() {
        assertEquals("明、早、时、晚", ComponentPickPlugin.answerText(sample, checkResult("ming", "zao", "shi", "wan").expectedJson()))
        // 顺序跟随预期答案，不按选项原始顺序重排
        assertEquals("晚、明", ComponentPickPlugin.answerText(sample, checkResult("wan", "ming").expectedJson()))
    }

    @Test
    fun answerText坏数据返回null不崩溃() {
        assertNull(ComponentPickPlugin.answerText(sample, JsonPrimitive("ming")))
        assertNull(ComponentPickPlugin.answerText(sample, JsonObject(emptyMap())))
        assertNull(ComponentPickPlugin.answerText(sample, buildJsonArray {}))
        assertNull(ComponentPickPlugin.answerText(sample, buildJsonArray { add(JsonPrimitive("unknown")) }))
        assertNull(ComponentPickPlugin.answerText(sample, buildJsonArray { add(JsonPrimitive(7)) }))
        assertNull(
            ComponentPickPlugin.answerText(
                sample,
                buildJsonArray {
                    add(JsonPrimitive("ming"))
                    add(buildJsonObject { put("bad", "data") })
                },
            ),
        )
    }

    @Test
    fun 部件课不点选即交() {
        assertFalse(ComponentPickPlugin.submitOnSelect)
        assertEquals("component_pick", ComponentPickPlugin.type)
        assertTrue(ComponentPickPlugin.answerable)
    }

    @Test
    fun 文案表三种语言键完整() {
        assertTrue(ComponentPickStrings.problems().isEmpty(), ComponentPickStrings.problems().joinToString())
    }
}

/** 从 set 判分结果里取出 detail.expected，避免测试里重复拼 JSON。 */
private fun ScoreResult.expectedJson(): JsonArray =
    ((this as ScoreResult.Graded).detail?.get("expected") as JsonArray)
