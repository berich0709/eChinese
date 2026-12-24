package com.echinese.core.data.exam

import com.echinese.core.data.learn.ComponentInstance
import com.echinese.core.data.learn.LearnAdapterLookup
import com.echinese.core.data.learn.LearnComponentAdapters
import com.echinese.core.data.learn.LessonItemDocument
import com.echinese.core.data.learn.LessonItemDocumentListSerializer
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.platform.api.MediaAsset
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/*
 * 后端试卷文档（~/code/learn packages/edu/model/src/document.ts PaperDocument，contentSchemaVersion = 2）
 * 的宽松解析模型，以及考试时间 / 语言 / 组件版本校验辅助。
 */

internal const val EXAM_PAPER_SCHEMA_VERSION = 2

@Serializable
internal data class ExamPaperDocument(
    val id: String = "",
    val kind: String = "paper",
    val subject: String = "zh",
    val title: Map<String, String> = emptyMap(),
    val passLine: Double? = null,
    val contentSchemaVersion: Int = EXAM_PAPER_SCHEMA_VERSION,
    val contentVersion: String? = null,
    val parts: List<ExamPaperPartDoc> = emptyList(),
)

@Serializable
internal data class ExamPaperPartDoc(
    val id: String,
    val title: Map<String, String> = emptyMap(),
    val maxScore: Double = 100.0,
    val timing: ExamPaperTimingDoc = ExamPaperTimingDoc(),
    val recording: ExamPaperRecordingDoc? = null,
    val sections: List<ExamPaperSectionDoc> = emptyList(),
)

@Serializable
internal data class ExamPaperTimingDoc(
    val mode: String = "countdown",
    val seconds: Int = 0,
    val bufferSeconds: Int = 0,
)

@Serializable
internal data class ExamMediaRefDoc(
    val kind: String = "media",
    val id: String = "",
)

@Serializable
internal data class ExamRecordingCueDoc(
    val targetId: String = "",
    val startMs: Long = 0,
    val endMs: Long? = null,
)

@Serializable
internal data class ExamPaperRecordingDoc(
    val audio: ExamMediaRefDoc? = null,
    val cues: List<ExamRecordingCueDoc> = emptyList(),
    val transcripts: Map<String, String> = emptyMap(),
)

@Serializable
internal data class ExamPaperSectionDoc(
    val id: String,
    val title: Map<String, String>? = null,
    val instruction: Map<String, String>? = null,
    val pointScore: Double = 1.0,
    @Serializable(with = LessonItemDocumentListSerializer::class)
    val items: List<LessonItemDocument> = emptyList(),
)

/** 解析 ISO 8601 UTC 字符串为纪元毫秒；空串或坏格式返回 null。 */
fun parseIsoMillis(iso: String?): Long? =
    iso?.trim()?.takeIf { it.isNotEmpty() }?.let { runCatching { Instant.parse(it).toEpochMilliseconds() }.getOrNull() }

/** 纪元毫秒 → ISO 8601 UTC 字符串（与后端 z.iso.datetime() 对齐）。 */
fun formatIsoMillis(epochMs: Long): String = Instant.fromEpochMilliseconds(epochMs.coerceAtLeast(0L)).toString()

/**
 * 后端 LocalizedText（键多为 zh-Hans / en / id）标准化为客户端 [LocalizedText]（键为 zh / en / id）。
 * 同一主语言标签保留先出现的非空值。
 */
fun normalizedLocalizedText(raw: Map<String, String>?, fallback: String = ""): LocalizedText {
    if (raw.isNullOrEmpty()) {
        return if (fallback.isNotBlank()) {
            LocalizedText.of(Langs.ID to fallback, Langs.EN to fallback, Langs.ZH to fallback)
        } else {
            LocalizedText.Empty
        }
    }
    val normalized = LinkedHashMap<LangCode, String>()
    for ((locale, text) in raw) {
        val value = text.trim()
        if (value.isEmpty()) continue
        val key = normalizeLocaleKey(locale)
        if (!normalized.containsKey(key)) normalized[key] = value
    }
    if (normalized.isEmpty() && fallback.isNotBlank()) {
        return LocalizedText.of(Langs.ID to fallback, Langs.EN to fallback, Langs.ZH to fallback)
    }
    return LocalizedText(normalized)
}

/** LocalizedText 直接按相同规则标准化（后端文档内嵌套的 LocalizedText 可能含 zh-Hans）。 */
fun normalizeLocalizedText(text: LocalizedText?): LocalizedText =
    if (text == null) LocalizedText.Empty else normalizedLocalizedText(text.values)

private fun normalizeLocaleKey(raw: String): LangCode {
    val lower = raw.trim().lowercase()
    return when {
        lower == Langs.ZH || lower.startsWith("zh-") || lower.startsWith("zh_") -> Langs.ZH
        lower == Langs.EN || lower.startsWith("en-") || lower.startsWith("en_") -> Langs.EN
        lower == Langs.ID || lower.startsWith("id-") || lower.startsWith("id_") -> Langs.ID
        else -> lower.substringBefore('-').substringBefore('_').ifEmpty { Langs.ZH }
    }
}

/**
 * 准备阶段组件版本校验（对齐网页 examComponentsSupported）：
 * 任一后端声明的组件类型未注册或 payload 版本超过本客户端支持上限，均返回到结果列表中，
 * 宿主据此直接展示「需要更新 App」，不进入开考。
 */
fun unsupportedExamComponents(components: List<ExamAttemptComponentDto>): List<ExamAttemptComponentDto> =
    components.filter { component ->
        LearnComponentAdapters.resolve(component.type, component.version) is LearnAdapterLookup.Missing
    }

/** 从组件实例列表提取不支持的组件（按 type + version 去重）。 */
internal fun unsupportedInstances(instances: List<ComponentInstance>): List<ExamAttemptComponentDto> =
    instances
        .map { ExamAttemptComponentDto(it.type, it.version) }
        .distinct()
        .let(::unsupportedExamComponents)

/** 按 MIME 类型识别预取媒体分类。 */
fun examMediaKind(mimetype: String): String = when {
    mimetype.startsWith("audio/", ignoreCase = true) -> MediaAsset.Kind.AUDIO
    mimetype.startsWith("video/", ignoreCase = true) -> MediaAsset.Kind.VIDEO
    else -> MediaAsset.Kind.IMAGE
}
