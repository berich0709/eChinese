package com.echinese.interactions.objective.writing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.EJson
import com.echinese.core.model.LocalizedText
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

data class WritingRubricItem(
    val id: String,
    val name: LocalizedText,
    val maxScore: Int = 0,
)

data class WritingPromptPayload(
    val mode: String = "essay",
    val countUnit: String = "char",
    val minCount: Int? = null,
    val maxCount: Int? = null,
    val referenceAnswer: String? = null,
    val rubric: List<WritingRubricItem> = emptyList(),
)

/**
 * 课内与练习主观写作题插件（`writing_prompt`，100% 对齐 Web `WritingAnswerView`）：
 * 支持多行中文输入、实时字/词计数与范围差额提示；提交后锁定作答并展示评分维度与参考范文供自评。
 */
object WritingPromptPlugin : StepPlugin<WritingPromptPayload, String> {
    override val type: String = "writing_prompt"
    override val answerable: Boolean = true

    override fun decode(payload: JsonObject): WritingPromptPayload {
        val mode = (payload["mode"] as? JsonPrimitive)?.contentOrNull ?: "essay"
        val unit = (payload["countUnit"] as? JsonPrimitive)?.contentOrNull ?: "char"
        val min = (payload["minCount"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
        val max = (payload["maxCount"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
        val ref = (payload["referenceAnswer"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        val rubric = (payload["rubric"] as? JsonArray).orEmpty().mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val id = (obj["id"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            val nameObj = obj["name"] as? JsonObject ?: return@mapNotNull null
            val name = runCatching { EJson.decodeFromJsonElement(LocalizedText.serializer(), nameObj) }.getOrNull()
                ?: return@mapNotNull null
            val maxScore = (obj["maxScore"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: 0
            WritingRubricItem(id = id, name = name, maxScore = maxScore)
        }
        return WritingPromptPayload(
            mode = mode,
            countUnit = unit,
            minCount = min,
            maxCount = max,
            referenceAnswer = ref,
            rubric = rubric,
        )
    }

    override fun encodeResponse(response: String): JsonObject =
        JsonObject(mapOf("text" to JsonPrimitive(response)))

    override fun decodeResponse(json: JsonObject): String =
        (json["text"] as? JsonPrimitive)?.contentOrNull.orEmpty()

    @Composable
    override fun Content(
        payload: WritingPromptPayload,
        state: StepUiState<String>,
        host: StepHost,
    ) {
        val t = LocalTokens.current
        val c = t.colors
        val s = LocalStrings.current
        val answering = state.phase == StepPhase.Answering
        var draft by remember(payload) { mutableStateOf(state.response.orEmpty()) }
        val text = if (answering) draft else state.response.orEmpty()
        val count = remember(text, payload.countUnit) { countUnits(text, payload.countUnit) }
        val minHeight = if (payload.mode == "sentence") 76.dp else 164.dp
        val shape = RoundedCornerShape(t.radii.xl)

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (answering) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = minHeight)
                        .clip(shape)
                        .background(c.card, shape)
                        .border(1.5.dp, if (text.isNotBlank()) c.brand else c.line, shape)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    if (text.isEmpty()) {
                        EText(
                            text = str(
                                if (payload.mode == "sentence") "writing.placeholder_sentence" else "writing.placeholder_essay",
                            ),
                            style = TextStyles.Body,
                            color = c.muted,
                        )
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = { next ->
                            val capped = next.take(2000)
                            draft = capped
                            host.onResponse(capped.takeIf { it.isNotBlank() })
                        },
                        textStyle = TextStyles.Body.copy(color = c.ink, fontSize = 16.sp, lineHeight = 24.sp),
                        cursorBrush = SolidColor(c.brand),
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = minHeight - 28.dp),
                    )
                }
            } else {
                ECard(
                    modifier = Modifier.fillMaxWidth(),
                    raised = false,
                    radius = t.radii.xl,
                    padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        EText(
                            text = str("writing.your_answer"),
                            style = TextStyles.Small.copy(fontWeight = FontWeight.Bold),
                            color = c.brand,
                        )
                        EText(
                            text = text.ifBlank { "—" },
                            style = TextStyles.Body.copy(fontSize = 16.sp, lineHeight = 24.sp),
                            color = c.ink,
                        )
                    }
                }
            }

            // 字数与建议范围条
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EText(
                    text = s.format(if (payload.countUnit == "word") "writing.count_word" else "writing.count_char", count),
                    style = TextStyles.Small,
                    color = c.muted,
                )
                val rangeText = when {
                    payload.minCount != null && payload.maxCount != null ->
                        s.format("writing.range_between", payload.minCount, payload.maxCount)
                    payload.minCount != null -> s.format("writing.range_min", payload.minCount)
                    payload.maxCount != null -> s.format("writing.range_max", payload.maxCount)
                    else -> null
                }
                if (rangeText != null) {
                    EText(text = rangeText, style = TextStyles.Small, color = c.muted)
                }
                val gapText = when {
                    count > 0 && payload.minCount != null && count < payload.minCount ->
                        s.format("writing.gap_below", payload.minCount - count)
                    payload.maxCount != null && count > payload.maxCount ->
                        s.format("writing.gap_above", count - payload.maxCount)
                    else -> null
                }
                if (gapText != null) {
                    EText(
                        text = gapText,
                        style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
                        color = c.goldDark,
                    )
                }
            }

            // 提交后（非考试模式）展示评分维度与参考范文供自评
            if (!answering && host.mode != StepMode.Exam) {
                if (payload.rubric.isNotEmpty()) {
                    ECard(
                        modifier = Modifier.fillMaxWidth(),
                        raised = false,
                        radius = t.radii.xl,
                        padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            EText(
                                text = str("writing.rubric_title"),
                                style = TextStyles.Body.copy(fontWeight = FontWeight.Bold),
                                color = c.ink,
                            )
                            payload.rubric.forEach { item ->
                                val itemName = item.name[s.lang].ifBlank { item.name[host.explainLang] }
                                if (itemName.isNotBlank()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        EText(text = "• $itemName", style = TextStyles.Small, color = c.ink2)
                                        if (item.maxScore > 0) {
                                            EText(
                                                text = s.format("writing.rubric_pts", item.maxScore),
                                                style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
                                                color = c.muted,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (!payload.referenceAnswer.isNullOrBlank()) {
                    ECard(
                        modifier = Modifier.fillMaxWidth(),
                        raised = false,
                        radius = t.radii.xl,
                        padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            EText(
                                text = str("writing.reference_title"),
                                style = TextStyles.Body.copy(fontWeight = FontWeight.Bold),
                                color = c.okDark,
                            )
                            EText(
                                text = payload.referenceAnswer,
                                style = TextStyles.Body.copy(fontSize = 15.sp, lineHeight = 23.sp),
                                color = c.ink,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun countUnits(text: String, unit: String): Int {
        if (text.isBlank()) return 0
        return if (unit == "word") {
            text.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
        } else {
            text.count { !it.isWhitespace() }
        }
    }
}
