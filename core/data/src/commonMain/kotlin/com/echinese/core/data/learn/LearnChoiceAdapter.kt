package com.echinese.core.data.learn

import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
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
 * 选项文字：optionsLanguage=source 是字符串；translatable 是多语言对象，按界面语言取（缺译文时
 * LocalizedText 回退到中文）。选项只有图片时用现有 image 选项渲染。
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
            put("layout", "list")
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
        val body = buildJsonObject {
            put("columns", 3)
            put("options", JsonArray(options))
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
        return LearnAdaptation.Adapted(
            context.item(
                type = "true_false",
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

    /** 一个选项 → 插件选项 JSON：文字优先，其次图片；两种可呈现内容都没有时跳过这一项。 */
    private fun optionJson(
        option: JsonObject,
        language: String,
        lang: LangCode,
        mediaUrl: (String) -> String,
    ): JsonObject? {
        val id = option.string("id") ?: return null
        val text = optionText(option, language, lang)
        if (text != null) {
            return buildJsonObject {
                put("id", JsonPrimitive(id))
                put("render", JsonPrimitive("text"))
                put("text", JsonPrimitive(text))
            }
        }
        val imageId = option.string("imageId") ?: return null
        val alt = option.string("imageAlt")?.let { LocalizedText.of(Langs.ZH to it) }
        return buildJsonObject {
            put("id", JsonPrimitive(id))
            put("render", JsonPrimitive("image"))
            put("image", buildJsonObject { put("url", JsonPrimitive(mediaUrl(imageId))) })
            if (alt != null) put("alt", localizedJson(alt))
        }
    }
}
