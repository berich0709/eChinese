package com.echinese.feature.exam.hall

import com.echinese.core.data.api.Repositories
import com.echinese.core.data.exam.ExamDetailDto
import com.echinese.core.data.exam.normalizedLocalizedText
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.syllabus.Skill
import com.echinese.feature.exam.prep.loadOrNull
import com.echinese.feature.exam.run.decodePaperDraft
import com.echinese.feature.exam.run.loadPaperDraft
import kotlin.math.max
import kotlin.math.roundToInt

internal data class LearnerExamPartRowUi(
    val id: String,
    val partKind: String,
    val customTitle: LocalizedText = LocalizedText.Empty,
    val index: Int,
    val questionCount: Int,
    val durationMinutes: Int,
)

internal data class LearnerExamDetailUiState(
    val loaded: Boolean = false,
    val found: Boolean = false,
    val examId: String = "",
    val level: Int = 1,
    val title: LocalizedText = LocalizedText.Empty,
    val questionCount: Int = 0,
    val durationMinutes: Int = 1,
    val totalScore: Int = 200,
    val passLine: Int? = null,
    val parts: List<LearnerExamPartRowUi> = emptyList(),
    val hasListening: Boolean = false,
    val hasActiveDraft: Boolean = false,
    val sampleAudio: MediaRef? = null,
    val estimatedMediaMb: String = "1.8",
    val isOnline: Boolean = false,
    val activeAttemptId: String? = null,
)

internal suspend fun loadLearnerExamDetailState(
    repos: Repositories,
    examId: String,
    signedIn: Boolean,
): LearnerExamDetailUiState {
    val cloudDetail: ExamDetailDto? = repos.examApi?.let { api ->
        if (signedIn) {
            loadOrNull { api.exam(examId) } ?: loadOrNull { api.publicExam(examId) }
        } else {
            loadOrNull { api.publicExam(examId) }
        }
    }
    if (cloudDetail != null) {
        return mapCloudExamDetail(cloudDetail)
    }

    val summaries = loadOrNull { repos.courses.papers() }.orEmpty()
    val summary = summaries.firstOrNull { it.id == examId }
    val content: PaperContent? = loadOrNull { repos.courses.paper(examId) }
    if (summary == null && content == null) {
        return LearnerExamDetailUiState(loaded = true, found = false, examId = examId)
    }
    val level = content?.level ?: summary?.level ?: 1
    val levelInfo = loadOrNull { repos.syllabus.levels() }?.firstOrNull { it.level == level }
    val totalScore = defaultTotalScore(level, levelInfo, summary)
    val passLine = defaultPassLine(level, levelInfo, totalScore)
    val fallbackTotalMin = max(1, ((summary?.durationSec ?: 2100) + 59) / 60)

    val parts = if (content != null && content.parts.isNotEmpty()) {
        val perPartDefaultMin = max(1, fallbackTotalMin / content.parts.size)
        content.parts.mapIndexed { idx, part ->
            val qCount = part.groups.sumOf { it.items.size }.takeIf { it > 0 }
                ?: max(1, (summary?.questionCount ?: 40) / content.parts.size)
            val min = part.durationSec?.takeIf { it > 0 }?.let { max(1, (it + 59) / 60) } ?: perPartDefaultMin
            LearnerExamPartRowUi(
                id = part.id.ifBlank { "part-${idx + 1}" },
                partKind = part.part,
                index = idx + 1,
                questionCount = qCount,
                durationMinutes = min,
            )
        }
    } else {
        val totalQ = max(2, summary?.questionCount?.takeIf { it > 0 } ?: 40)
        val halfQ = totalQ / 2
        val halfMin = max(1, fallbackTotalMin / 2)
        listOf(
            LearnerExamPartRowUi("listening", Skill.LISTENING, index = 1, questionCount = halfQ, durationMinutes = halfMin),
            LearnerExamPartRowUi("reading", Skill.READING, index = 2, questionCount = totalQ - halfQ, durationMinutes = max(1, fallbackTotalMin - halfMin)),
        )
    }

    val sampleAudio = content?.parts?.flatMap { it.groups }?.firstNotNullOfOrNull { it.material?.audio }
    val hasListening = parts.any { it.partKind == Skill.LISTENING } || sampleAudio != null
    val totalQuestions = parts.sumOf { it.questionCount }.coerceAtLeast(1)
    val totalMinutes = parts.sumOf { it.durationMinutes }.coerceAtLeast(1)
    val draft = decodePaperDraft(loadPaperDraft(repos, examId))
    val mediaTenths = (totalQuestions * (if (hasListening) 8 else 3)).coerceIn(12, 96)

    return LearnerExamDetailUiState(
        loaded = true,
        found = true,
        examId = examId,
        level = level,
        title = content?.title?.takeIf { it != LocalizedText.Empty } ?: summary?.title ?: LocalizedText.Empty,
        questionCount = totalQuestions,
        durationMinutes = totalMinutes,
        totalScore = totalScore,
        passLine = passLine,
        parts = parts,
        hasListening = hasListening,
        hasActiveDraft = draft != null,
        sampleAudio = sampleAudio,
        estimatedMediaMb = "${mediaTenths / 10}.${mediaTenths % 10}",
        isOnline = false,
    )
}

private fun mapCloudExamDetail(detail: ExamDetailDto): LearnerExamDetailUiState {
    val level = inferLevelFromTags(emptyList(), detail.title)
    val total = detail.totalScore.roundToInt().takeIf { it > 0 } ?: 200
    val pass = detail.passLine?.roundToInt()?.takeIf { it > 0 } ?: ((total * 6) / 10)
    val parts = detail.parts.mapIndexed { idx, p ->
        val normTitle = normalizedLocalizedText(p.title)
        val kind = when {
            p.timingMode == "recording" || p.id.contains("listen", ignoreCase = true) -> Skill.LISTENING
            p.id.contains("read", ignoreCase = true) -> Skill.READING
            p.id.contains("writ", ignoreCase = true) -> Skill.WRITING
            else -> ""
        }
        LearnerExamPartRowUi(
            id = p.id,
            partKind = kind,
            customTitle = normTitle,
            index = idx + 1,
            questionCount = max(1, p.questionCount),
            durationMinutes = max(1, (p.durationSeconds.coerceAtLeast(60) + 59) / 60),
        )
    }
    val hasListening = detail.parts.any { it.timingMode == "recording" } || parts.any { it.partKind == Skill.LISTENING }
    val totalQ = parts.sumOf { it.questionCount }.coerceAtLeast(1)
    val totalMin = parts.sumOf { it.durationMinutes }.coerceAtLeast(1)
    val mediaTenths = (totalQ * (if (hasListening) 8 else 3)).coerceIn(12, 96)
    return LearnerExamDetailUiState(
        loaded = true,
        found = true,
        examId = detail.id,
        level = level,
        title = normalizedLocalizedText(detail.localizedTitle, detail.title.ifBlank { detail.id }),
        questionCount = totalQ,
        durationMinutes = totalMin,
        totalScore = total,
        passLine = pass,
        parts = parts,
        hasListening = hasListening,
        hasActiveDraft = detail.activeAttempt != null,
        estimatedMediaMb = "${mediaTenths / 10}.${mediaTenths % 10}",
        isOnline = true,
        activeAttemptId = detail.activeAttempt?.id,
    )
}

internal fun inferLevelFromTags(tags: List<String>, title: String): Int {
    for (tag in tags) {
        val digit = tag.filter { it.isDigit() }.toIntOrNull()
        if (digit != null && digit in 1..9) return digit
    }
    val match = Regex("""[Hh][Ss][Kk]\s*([1-9])""").find(title)
    return match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1
}
