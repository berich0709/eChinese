package com.echinese.interactions.speaking.record

import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.MediaRef
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.step.stem.text.HanziTextChar
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlin.math.roundToInt

/** 跟读 payload：逐字句子 + 讲解语言译文 + 示范音频。 */
data class RecordPayload(
    val sentence: List<HanziTextChar>,
    val translation: LocalizedText? = null,
    val audio: MediaRef? = null,
)

/** 跟读作答：本地录音路径与时长。判分、上传、轮询都由引擎负责。 */
data class RecordResponse(val audioRef: String, val durationMs: Long)

/** 服务端逐字结果（detail.chars）：ok=false 表示这个字有问题。 */
data class RecordCharResult(val index: Int, val char: String, val ok: Boolean)

/** 服务端问题类型（detail.issues.kind）。不认识的类型降级为 [Unknown]，不崩溃。 */
enum class RecordIssueKind(val labelKey: String?) {
    Tone("speaking.record.issue.tone"),
    Initial("speaking.record.issue.initial"),
    Final("speaking.record.issue.final"),
    Fluency("speaking.record.issue.fluency"),
    Unknown(null),
    ;

    companion object {
        fun from(raw: String?): RecordIssueKind = when (raw?.trim()?.lowercase()) {
            "tone" -> Tone
            "initial" -> Initial
            "final" -> Final
            "fluency" -> Fluency
            else -> Unknown
        }
    }
}

/** 服务端逐字问题（detail.issues）。index 缺失时保留 -1，由界面按 char 兜底匹配。 */
data class RecordIssue(val index: Int, val char: String, val kind: RecordIssueKind)

/** 分数等级文案：≥90 很棒、≥75 不错、其余再练练。 */
enum class RecordGrade(val labelKey: String) {
    Excellent("speaking.record.grade.excellent"),
    Good("speaking.record.grade.good"),
    Practice("speaking.record.grade.practice"),
    ;

    companion object {
        fun of(percent: Int): RecordGrade = when {
            percent >= 90 -> Excellent
            percent >= 75 -> Good
            else -> Practice
        }
    }
}

/**
 * 跟读判分结果（Graded.detail）的宽松解析：
 * percent / chars / issues 缺字段、类型不对、kind 不认识都不崩溃，能读多少读多少。
 */
data class RecordScore(
    val percent: Int,
    val chars: List<RecordCharResult>,
    val issues: List<RecordIssue>,
) {
    val grade: RecordGrade get() = RecordGrade.of(percent)

    /** 这个字是否要标红：chars 里 ok=false 或 issues 命中（优先 index，缺 index 时按字匹配）。 */
    fun problemAt(index: Int, char: String): Boolean =
        chars.any { it.index == index && !it.ok } || issueAt(index, char) != null

    fun issueAt(index: Int, char: String): RecordIssue? =
        issues.firstOrNull { it.index == index }
            ?: issues.firstOrNull { it.index < 0 && it.char == char }

    companion object {
        fun from(graded: ScoreResult.Graded): RecordScore {
            val detail = graded.detail
            val max = graded.max.takeIf { it > 0.0 } ?: 1.0
            val percent = detail?.get("percent").intValue()
                ?: (graded.score / max * 100.0).roundToInt()
            val chars = (detail?.get("chars") as? JsonArray).orEmpty().mapNotNull(::charResult)
            val issues = (detail?.get("issues") as? JsonArray).orEmpty().mapNotNull(::issue)
            return RecordScore(percent.coerceIn(0, 100), chars, issues)
        }

        private fun charResult(element: JsonElement): RecordCharResult? {
            val obj = element as? JsonObject ?: return null
            val index = obj["index"].intValue() ?: return null
            val char = obj["char"].stringValue().orEmpty()
            val ok = (obj["ok"] as? JsonPrimitive)?.booleanOrNull ?: true
            return RecordCharResult(index, char, ok)
        }

        private fun issue(element: JsonElement): RecordIssue? {
            val obj = element as? JsonObject ?: return null
            val index = obj["index"].intValue() ?: -1
            val char = obj["char"].stringValue().orEmpty()
            val kind = RecordIssueKind.from(obj["kind"].stringValue())
            if (index < 0 && char.isEmpty()) return null
            return RecordIssue(index, char, kind)
        }
    }
}

private fun JsonElement?.stringValue(): String? =
    (this as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

private fun JsonElement?.intValue(): Int? {
    val primitive = this as? JsonPrimitive ?: return null
    return primitive.intOrNull
        ?: primitive.contentOrNull?.trim()?.toIntOrNull()
        ?: primitive.doubleOrNull?.roundToInt()
}
