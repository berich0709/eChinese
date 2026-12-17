package com.echinese.core.data.learn

import com.echinese.core.model.LangCode
import com.echinese.core.model.play.ScoringSpec
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/*
 * 选择题组件（choice）→ 现有 single_choice / multi_choice / true_false 插件。
 *
 * - single → single_choice，scoring exact，答案 = 选项 id；
 * - multiple → multi_choice，scoring set（partialCredit=proportional 时按比例，否则全对）；
 * - binary → true_false，scoring exact，答案是布尔：正确选项是「对」那一项时 true。
 *
 * 选项内容（CC-5）：文字、图片媒体地址、音频媒体地址、imageAlt 一起转进选项 JSON
 * （见 LearnContentItem.kt）；文字优先按界面语言取，纯图 / 纯音频选项也能呈现。
 * 选项 feedback（CC-6）：后端选项级 feedback（translatable + solution）按原样透传进选项 JSON，
 * 由插件在检查后显示；考生包会剥掉 feedback，所以缺失按无处理。
 * selectCount（CC-6）：后端多选的精确选择数量写进 multi_choice payload；缺失 / 非法不写（保持不限选）。
 * 排版（XLG-FX-7）：按选项内容选网格列数或列表（[choiceOptionLayout]），单选与多选共用同一规则；
 * 列表选项带图片 / 音频或句子，不再被折进方块。
 * 没有一个可判分的答案 / 选项不足两个时返回 null（跳过这道题，现有降级）。
 */
internal object LearnChoiceAdapter : LearnComponentAdapter {
    override val type = "choice"
    override val maxVersion = 1

    private val trueWords = setOf("正确", "对", "是", "true", "correct", "benar", "betul")
    private val falseWords = setOf("错误", "错", "不对", "否", "false", "incorrect", "salah", "tidak")

    override fun adapt(component: ComponentInstance, context: LearnAdapterContext): LearnAdaptation {
        val payload = component.payload
        val language = payload.string("optionsLanguage") ?: "source"
        val rawOptions = payload["options"] as? JsonArray
            ?: return LearnAdaptation.Skipped(
                if (payload.containsKey("options")) LearnSkipReason.UnknownStructure else LearnSkipReason.MissingField,
            )
        val lang = context.uiLang()
        val options = rawOptions.mapNotNull { element ->
            (element as? JsonObject)?.let { optionJson(it, language, lang, context.mediaUrl) }
        }
        if (options.size < 2) return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        val knownIds = options.mapNotNull { (it["id"] as? JsonPrimitive)?.contentOrNull }.toSet()
        val correctIds = (payload["correctOptionIds"] as? JsonArray)
            .orEmpty()
            .mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            .distinct()
            .filter { it in knownIds }
        return when (payload.string("mode")) {
            "single" -> single(options, correctIds, component.id, context)
            "multiple" -> multiple(payload, options, correctIds, component.id, context)
            "binary" -> binary(rawOptions, language, lang, correctIds, component.id, context)
            null -> LearnAdaptation.Skipped(LearnSkipReason.MissingField)
            else -> LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
        }
    }

    private fun single(
        options: List<JsonObject>,
        correctIds: List<String>,
        componentId: String,
        context: LearnAdapterContext,
    ): LearnAdaptation {
        if (correctIds.size != 1) return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        val payload = buildJsonObject {
            put("layout", choiceOptionLayout(options).singleChoiceLayout())
            put("options", JsonArray(options))
        }
        return LearnAdaptation.Adapted(
            context.item(
                type = "single_choice",
                payload = payload,
                scoring = ScoringSpec(
                    rule = "exact",
                    spec = buildJsonObject {
                        put("answer", correctIds.first())
                        put("points", buildJsonArray { add(JsonPrimitive(componentId)) })
                    },
                ),
            ),
        )
    }

    private fun multiple(
        payload: JsonObject,
        options: List<JsonObject>,
        correctIds: List<String>,
        componentId: String,
        context: LearnAdapterContext,
    ): LearnAdaptation {
        if (correctIds.isEmpty()) return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        val proportional = payload.string("partialCredit") == "proportional"
        val selectCount = payload.string("selectCount")?.toIntOrNull()?.takeIf { it in 1..options.size }
        val layout = choiceOptionLayout(options)
        val body = buildJsonObject {
            put("layout", layout.multiChoiceLayout())
            // 只有网格需要列数；列表一行一个选项，不写 columns。
            if (layout != ChoiceOptionLayout.List) put("columns", layout.columns)
            put("options", JsonArray(options))
            if (selectCount != null) put("selectCount", selectCount)
        }
        return LearnAdaptation.Adapted(
            context.item(
                type = "multi_choice",
                payload = body,
                scoring = ScoringSpec(
                    rule = "set",
                    spec = buildJsonObject {
                        put("answer", buildJsonArray { correctIds.forEach { add(JsonPrimitive(it)) } })
                        put("mode", if (proportional) "proportional" else "all_or_nothing")
                        // 后端 choice 的计分点是作答组件实例 id（多选按正确项数给部分分）。
                        put("points", buildJsonArray { add(JsonPrimitive(componentId)) })
                    },
                ),
            ),
        )
    }

    private fun binary(
        rawOptions: JsonArray,
        language: String,
        lang: LangCode,
        correctIds: List<String>,
        componentId: String,
        context: LearnAdapterContext,
    ): LearnAdaptation {
        if (correctIds.size != 1) return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        val options = rawOptions.mapNotNull { it as? JsonObject }.take(2)
        if (options.size != 2) return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        val ids = options.mapNotNull { it.string("id") }
        if (ids.size != 2) return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        val texts = options.map { optionText(it, language, lang)?.trim().orEmpty() }
        val trueIndex = when {
            texts[0].lowercase() in trueWords -> 0
            texts[1].lowercase() in trueWords -> 1
            texts[0].lowercase() in falseWords -> 1
            texts[1].lowercase() in falseWords -> 0
            // 作者的「对 / 错」文案不在已知词表时按选项顺序（后端编辑器的标准顺序是「正确」在前）。
            else -> 0
        }
        val answer = correctIds.first() == ids[trueIndex]
        // 判断题的两个按钮也带选项级 feedback（CC-6）：按对 / 错选项传到 true_false payload。
        val feedbackTrue = localized(options[trueIndex]["feedback"])
        val feedbackFalse = localized(options[1 - trueIndex]["feedback"])
        val payload = buildJsonObject {
            if (feedbackTrue != null) put("feedbackTrue", localizedJson(feedbackTrue))
            if (feedbackFalse != null) put("feedbackFalse", localizedJson(feedbackFalse))
        }
        return LearnAdaptation.Adapted(
            context.item(
                type = "true_false",
                payload = payload,
                scoring = ScoringSpec(
                    rule = "exact",
                    spec = buildJsonObject {
                        put("answer", JsonPrimitive(answer))
                        put("points", buildJsonArray { add(JsonPrimitive(componentId)) })
                    },
                ),
            ),
        )
    }

    /**
     * 一个选项 → 插件选项 JSON：text / image / audio / imageAlt / feedback 原样透传；
     * 没有可呈现内容时跳过这一项。
     */
    private fun optionJson(
        option: JsonObject,
        language: String,
        lang: LangCode,
        mediaUrl: (String) -> String,
    ): JsonObject? {
        val base = contentItemJson(option, language, lang, mediaUrl) ?: return null
        val feedback = localized(option["feedback"]) ?: return base
        return JsonObject(base + ("feedback" to localizedJson(feedback)))
    }
}
