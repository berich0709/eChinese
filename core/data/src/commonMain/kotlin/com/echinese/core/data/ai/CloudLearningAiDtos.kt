package com.echinese.core.data.ai

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull

/*
 * 后端 C 端 AI 母语诊断与错题一键追问契约 DTO（REQ-024，对应 learn/packages/modules/learning/contracts/src/ai.ts）。
 * 同步供双维短摸底（REQ-023）复用补强课次与母语诊断报告结构。
 */

/** 固定 AI 免责声明键（前端恒显示「AI 生成，仅供练习参考」）。 */
const val CLOUD_AI_DISCLAIMER_KEY: String = "ai.practiceReferenceOnly"

/** 错题一键追问的三个芯片 ID。 */
object CloudAiExplainChips {
    const val WHY_WRONG: String = "why_wrong"
    const val DAILY_EXAMPLES: String = "daily_examples"
    const val WORD_BREAKDOWN: String = "word_breakdown"
}

/** 确定性补强课次推荐（服务端查 catalog 拼装，零 LLM 编造）。 */
@Serializable
data class CloudRemedialLessonDto(
    val courseId: String,
    val courseTitle: Map<String, String> = emptyMap(),
    val lessonId: String,
    val lessonOrder: Int = 1,
    val lessonTitle: Map<String, String> = emptyMap(),
    val matchedEntryIds: List<String> = emptyList(),
)

/** 诊断报告生成请求（POST /v1/learning/placement/attempts/{id}/diagnose & /v1/learning/ai/exam-diagnostics/{id}）。 */
@Serializable
data class CloudAiDiagnosticRequestDto(
    val locale: String,
    val retryFailed: Boolean = false,
)

/** 诊断报告里水合后的卡壳高频词。 */
@Serializable
data class CloudAiDiagnosticWeakWordDto(
    val entryId: String,
    val text: String? = null,
    val pinyin: String? = null,
    val gloss: String? = null,
    val tip: String = "",
)

/** 短摸底 / 模考共享的 AI 母语诊断报告响应。 */
@Serializable
data class CloudAiDiagnosticReportDto(
    val reportId: String,
    val sourceKind: String,
    val sourceId: String,
    val locale: String,
    val cached: Boolean = false,
    val headline: String = "",
    val summary: String = "",
    val strengths: List<String> = emptyList(),
    val weaknesses: List<String> = emptyList(),
    val weakWords: List<CloudAiDiagnosticWeakWordDto> = emptyList(),
    val actionSteps: List<String> = emptyList(),
    val remedialLessons: List<CloudRemedialLessonDto> = emptyList(),
    val disclaimerKey: String = CLOUD_AI_DISCLAIMER_KEY,
    val generatedAt: String = "",
)

/** 当日学习者 AI 配额快照。 */
@Serializable
data class CloudAiQuotaSnapshotDto(
    val dailyLimit: Int = 0,
    val used: Int = 0,
    val remaining: Int = 0,
    val resetAt: String = "",
)

/** 3 个 C 端 AI 场景可用性开关。 */
@Serializable
data class CloudAiScenarioAvailabilityDto(
    val placementDiagnose: Boolean = false,
    val examDiagnose: Boolean = false,
    val questionExplain: Boolean = false,
)

/** GET /v1/learning/ai/quota 响应。 */
@Serializable
data class CloudAiQuotaResponseDto(
    val quota: CloudAiQuotaSnapshotDto = CloudAiQuotaSnapshotDto(),
    val scenarios: CloudAiScenarioAvailabilityDto = CloudAiScenarioAvailabilityDto(),
)

/** 错题追问里的例句条目。 */
@Serializable
data class CloudAiQuestionExplainExampleDto(
    val hanzi: String = "",
    val pinyin: String = "",
    val translation: String = "",
)

/** 错题追问里的逐词拆解条目。 */
@Serializable
data class CloudAiQuestionExplainWordDto(
    val word: String = "",
    val pinyin: String = "",
    val pos: String? = null,
    val meaning: String = "",
)

/** POST /v1/learning/ai/question-explain 响应。 */
@Serializable
data class CloudAiQuestionExplainResponseDto(
    val chipId: String = CloudAiExplainChips.WHY_WRONG,
    val locale: String = "en",
    val cached: Boolean = false,
    val headline: String = "",
    val explanation: String = "",
    val examples: List<CloudAiQuestionExplainExampleDto> = emptyList(),
    val wordBreakdown: List<CloudAiQuestionExplainWordDto> = emptyList(),
    val grammarWatchout: String? = null,
    val remedialLessons: List<CloudRemedialLessonDto> = emptyList(),
    val quota: CloudAiQuotaSnapshotDto = CloudAiQuotaSnapshotDto(),
    val disclaimerKey: String = CLOUD_AI_DISCLAIMER_KEY,
)

/** POST /v1/learning/ai/question-explain 请求（按 sourceKind 区分课内练习与模考回看）。 */
sealed interface CloudAiQuestionExplainRequest {
    val questionId: String
    val pointId: String?
    val locale: String
    val chipId: String

    data class LessonQuestion(
        val courseId: String,
        val contentVersion: String,
        val lessonId: String,
        override val questionId: String,
        override val pointId: String? = null,
        val userResponse: JsonElement = JsonNull,
        override val locale: String,
        override val chipId: String = CloudAiExplainChips.WHY_WRONG,
    ) : CloudAiQuestionExplainRequest

    data class ExamReview(
        val attemptId: String,
        override val questionId: String,
        override val pointId: String? = null,
        override val locale: String,
        override val chipId: String = CloudAiExplainChips.WHY_WRONG,
    ) : CloudAiQuestionExplainRequest
}

/** 云端 AI / 摸底接口的归一化错误分类（界面按分类映射三语提示，不直接透出底层细节）。 */
enum class CloudAiErrorKind {
    Unauthenticated,
    EmailVerificationRequired,
    Forbidden,
    NotFound,
    Conflict,
    QuotaExceeded,
    RateLimited,
    Unsupported,
    Offline,
    Unavailable,
}

data class CloudAiError(
    val kind: CloudAiErrorKind,
    val status: Int = 0,
    val code: String? = null,
    val detail: String? = null,
)

sealed interface CloudAiResult<out T> {
    data class Success<T>(val value: T) : CloudAiResult<T>
    data class Failure(val error: CloudAiError) : CloudAiResult<Nothing>
}

/** 客户端语言码 → 后端学习模块 BCP-47 讲解语言（`zh` → `zh-Hans`，非中文严禁回落中文）。 */
fun normalizeCloudLocale(lang: String?): String {
    val cleaned = lang?.trim()?.replace('_', '-').orEmpty()
    if (cleaned.isEmpty()) return "en"
    return when (cleaned.lowercase()) {
        "zh", "zh-cn", "zh-sg", "zh-hans" -> "zh-Hans"
        "zh-tw", "zh-hk", "zh-hant" -> "zh-Hant"
        "id", "id-id", "in", "in-id" -> "id"
        "en", "en-us", "en-gb" -> "en"
        else -> cleaned
    }
}

/** 从后端 `Record<locale, string>` 按当前语言取值；严禁非中文回落 `zh-Hans`。 */
fun pickCloudLocalizedText(map: Map<String, String>, lang: String): String {
    if (map.isEmpty()) return ""
    val normalized = normalizeCloudLocale(lang)
    val candidates = when {
        normalized.startsWith("zh") -> listOf(normalized, "zh-Hans", "zh", "en", "id")
        normalized == "id" -> listOf("id", "en")
        else -> listOf(normalized, "en", "id")
    }
    for (key in candidates) {
        map[key]?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    }
    return map.values.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
}
