package com.echinese.core.data.learn

import com.echinese.core.model.Langs
import com.echinese.core.model.course.Item
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * XLG-FX-7 选择题排版选择：
 * 纯文字短词 → 3 / 2 列网格；句子、含图或音频、没有文字的选项 → 列表。
 * 单选与多选共用 [choiceOptionLayout]，适配器再把结果写成各自的 payload 形状。
 */
class LearnChoiceLayoutTest {

    /** 适配后的插件选项形状（与 contentItemJson 一致）：文字 + 可选图片 / 音频。 */
    private fun option(
        id: String,
        text: String? = null,
        image: Boolean = false,
        audio: Boolean = false,
    ) = buildJsonObject {
        put("id", id)
        put("render", "text")
        if (text != null) put("text", text)
        if (image) put("image", buildJsonObject { put("url", "u/$id") })
        if (audio) put("audio", buildJsonObject { put("url", "a/$id") })
    }

    /** 后端 choice 原始选项形状（ContentItem）：文字 + 可选 imageId / audioId。 */
    private fun rawOption(
        id: String,
        text: String? = null,
        imageId: String? = null,
        audioId: String? = null,
    ) = buildJsonObject {
        put("id", id)
        if (text != null) put("text", text)
        if (imageId != null) put("imageId", imageId)
        if (audioId != null) put("audioId", audioId)
    }

    private fun adapt(mode: String, options: List<JsonObject>, correctIds: List<String> = listOf("a")): Item {
        val payload = buildJsonObject {
            put("optionsLanguage", "source")
            put("mode", mode)
            put("correctOptionIds", buildJsonArray { correctIds.forEach { add(JsonPrimitive(it)) } })
            put("options", JsonArray(options))
        }
        val component = ComponentInstance(id = "ci_layout", type = "choice", version = 1, payload = payload)
        val context = LearnAdapterContext(
            lessonId = "ls_layout",
            itemId = "q_layout",
            version = 1,
            mediaUrl = { "https://cdn.test/media/$it" },
            uiLang = { Langs.ZH },
        )
        return (LearnChoiceAdapter.adapt(component, context) as LearnAdaptation.Adapted).item
    }

    private fun Item.layoutValue(): String? = payload["layout"]?.jsonPrimitive?.content

    private fun Item.columnsValue(): Int? = payload["columns"]?.jsonPrimitive?.content?.toIntOrNull()

    @Test
    fun 纯文字短词按去掉标点后的字数选网格列数() {
        // 1 个字：三列。
        assertEquals(
            ChoiceOptionLayout.Grid3,
            choiceOptionLayout(listOf(option("a", "河"), option("b", "海"), option("c", "汤"))),
        )
        // 标点不计入：2 个字仍是三列。
        assertEquals(
            ChoiceOptionLayout.Grid3,
            choiceOptionLayout(listOf(option("a", "你好！"), option("b", "再见。"))),
        )
        // 3~4 个字：两列（课程里的「老师好！」等）。
        assertEquals(
            ChoiceOptionLayout.Grid2,
            choiceOptionLayout(listOf(option("a", "老师好！"), option("b", "你们好！"), option("c", "再见！"))),
        )
        assertEquals(
            ChoiceOptionLayout.Grid2,
            choiceOptionLayout(listOf(option("a", "我是学生"), option("b", "他是老师"))),
        )
    }

    @Test
    fun 句子或图文音选项用列表() {
        // 本卡这道多选题的四个选项都是 4 个字 + 句末标点：按「句子用列表」（2 列方块里角标仍会压到最后一个字）。
        assertEquals(
            ChoiceOptionLayout.List,
            choiceOptionLayout(
                listOf(
                    option("a", "我是学生。"),
                    option("b", "他是老师。"),
                    option("c", "我学生是。"),
                    option("d", "是我老师。"),
                ),
            ),
        )
        // 只要有图片 / 音频就不再走方块网格。
        assertEquals(
            ChoiceOptionLayout.List,
            choiceOptionLayout(listOf(option("a", "你好", image = true), option("b", "再见"))),
        )
        assertEquals(
            ChoiceOptionLayout.List,
            choiceOptionLayout(listOf(option("a", "你好", audio = true), option("b", "再见"))),
        )
        // 没有文字的选项（纯图 / 纯音 / 只有 label）也走列表。
        assertEquals(ChoiceOptionLayout.List, choiceOptionLayout(listOf(option("a"), option("b", "海"))))
    }

    @Test
    fun 空选项列表按列表处理() {
        assertEquals(ChoiceOptionLayout.List, choiceOptionLayout(emptyList()))
    }

    @Test
    fun 单选按同一规则写grid3_grid2或list() {
        assertEquals("grid3", adapt("single", listOf(rawOption("a", "河"), rawOption("b", "海"))).layoutValue())
        assertEquals(
            "grid2",
            adapt("single", listOf(rawOption("a", "老师好！"), rawOption("b", "你们好！"))).layoutValue(),
        )
        assertEquals(
            "list",
            adapt("single", listOf(rawOption("a", "我是学生。"), rawOption("b", "他是老师。"))).layoutValue(),
        )
        assertEquals(
            "list",
            adapt("single", listOf(rawOption("a", "你好", imageId = "media_x"), rawOption("b", "海"))).layoutValue(),
        )
    }

    @Test
    fun 多选写layout与columns_列表不写columns() {
        val grid3 = adapt("multiple", listOf(rawOption("a", "河"), rawOption("b", "海")), listOf("a"))
        assertEquals("grid", grid3.layoutValue())
        assertEquals(3, grid3.columnsValue())

        val grid2 = adapt("multiple", listOf(rawOption("a", "老师好！"), rawOption("b", "你们好！")), listOf("a"))
        assertEquals("grid", grid2.layoutValue())
        assertEquals(2, grid2.columnsValue())

        val sentence = adapt(
            "multiple",
            listOf(rawOption("a", "我是学生。"), rawOption("b", "他是老师。")),
            listOf("a"),
        )
        assertEquals("list", sentence.layoutValue())
        assertNull(sentence.columnsValue())

        val audio = adapt(
            "multiple",
            listOf(rawOption("a", "你好", audioId = "media_x"), rawOption("b", "海")),
            listOf("a"),
        )
        assertEquals("list", audio.layoutValue())
        assertNull(audio.columnsValue())
    }
}
