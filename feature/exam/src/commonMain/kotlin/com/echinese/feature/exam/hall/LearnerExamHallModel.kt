package com.echinese.feature.exam.hall

import com.echinese.core.data.api.Repositories
import com.echinese.core.data.exam.ExamAttemptListItemDto
import com.echinese.core.data.exam.ExamSummaryDto
import com.echinese.core.data.exam.normalizedLocalizedText
import com.echinese.core.data.exam.parseIsoMillis
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.localDate
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.syllabus.Skill
import com.echinese.core.model.syllabus.SyllabusLevel
import com.echinese.feature.exam.prep.PAPER_KIND_MOCK
import com.echinese.feature.exam.prep.loadOrNull
import com.echinese.feature.exam.run.decodePaperDraft
import com.echinese.feature.exam.run.loadPaperDraft
import com.echinese.feature.exam.run.syncPendingPaperResults
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlin.math.max
import kotlin.math.roundToInt

internal data class LearnerExamCardUi(
    val id: String,
    val level: Int,
    val title: LocalizedText,
    val questionCount: Int,
    val durationMinutes: Int,
    val totalScore: Int,
    val passLine: Int?,
    val hasActiveDraft: Boolean = false,
    val isOnline: Boolean = false,
    val activeAttemptId: String? = null,
)

internal data class LearnerExamAttemptUi(
    val paperId: String,
    val level: Int,
    val title: LocalizedText,
    val startedOrFinishedAtMs: Long,
    val totalScore: Int?,
    val maxScore: Int?,
    val passLine: Int?,
    val inProgress: Boolean,
    val isOnline: Boolean = false,
    val attemptId: String? = null,
    val awaitingGrading: Boolean = false,
) {
    val passed: Boolean?
        get() {
            val score = totalScore ?: return null
            val line = passLine ?: return null
            return score >= line
        }
}

internal data class LearnerExamHallUiState(
    val loaded: Boolean = false,
    val failed: Boolean = false,
    val exams: List<LearnerExamCardUi> = emptyList(),
    val attempts: List<LearnerExamAttemptUi> = emptyList(),
    val activeAttempt: LearnerExamAttemptUi? = null,
)

internal fun resolveExamTitle(title: LocalizedText, level: Int, s: Strings): String {
    val raw = title[s.lang].trim()
    return raw.ifBlank { s.format("learner.exam.fallback_title", max(1, level)) }
}

internal fun resolvePartTitle(
    partKind: String,
    index: Int,
    s: Strings,
    customTitle: LocalizedText = LocalizedText.Empty,
): String {
    val custom = customTitle[s.lang].trim()
    if (custom.isNotEmpty()) return custom
    return when (partKind) {
        Skill.LISTENING -> s["learner.exam.part_listening"]
        Skill.READING -> s["learner.exam.part_reading"]
        Skill.WRITING -> s["learner.exam.part_writing"]
        Skill.SPEAKING -> s["learner.exam.part_speaking"]
        else -> s.format("learner.exam.part_fallback", index)
    }
}

internal fun computeTargetExamIso(nowMs: Long, plusDays: Int, zone: TimeZone = TimeZone.currentSystemDefault()): String =
    localDate(nowMs, zone).plus(plusDays, DateTimeUnit.DAY).toString()

internal fun parseTargetExamCountdown(
    raw: String?,
    nowMs: Long,
    zone: TimeZone = TimeZone.currentSystemDefault(),
): Pair<String?, Int?> {
    val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null to null
    trimmed.toIntOrNull()?.let { days -> return null to days.coerceAtLeast(0) }
    val parsed = runCatching { LocalDate.parse(trimmed) }.getOrNull() ?: return null to null
    val today = localDate(nowMs, zone)
    val left = today.daysUntil(parsed).coerceAtLeast(0)
    return parsed.toString() to left
}

internal fun defaultTotalScore(level: Int, levelInfo: SyllabusLevel?, summary: PaperSummary?): Int {
    val fromResult = summary?.lastResult?.totalMax?.roundToInt()?.takeIf { it > 0 }
    val fromSyllabus = levelInfo?.totalMax?.takeIf { it > 0 }
    return fromResult ?: fromSyllabus ?: if (level <= 2) 200 else 300
}

internal fun defaultPassLine(level: Int, levelInfo: SyllabusLevel?, totalScore: Int): Int =
    levelInfo?.passLine ?: ((totalScore * 6) / 10).coerceAtLeast(if (level <= 2) 120 else 180)

internal suspend fun loadLearnerExamHallState(repos: Repositories, signedIn: Boolean): LearnerExamHallUiState {
    loadOrNull { syncPendingPaperResults(repos) }
    val levelsByNum = loadOrNull { repos.syllabus.levels() }.orEmpty().associateBy { it.level }

    val examApi = repos.examApi
    val cloudExams: List<ExamSummaryDto>? = examApi?.let { api ->
        if (signedIn) {
            loadOrNull { api.exams() } ?: loadOrNull { api.publicExams() }
        } else {
            loadOrNull { api.publicExams() }
        }
    }
    val cloudAttempts: List<ExamAttemptListItemDto> = if (signedIn && examApi != null) {
        loadOrNull { examApi.attempts() }.orEmpty()
    } else {
        emptyList()
    }

    val mockPapers = loadOrNull { repos.courses.papers(kind = PAPER_KIND_MOCK) }
    val allPapers = when {
        mockPapers == null && cloudExams == null -> return LearnerExamHallUiState(loaded = true, failed = true)
        !mockPapers.isNullOrEmpty() -> mockPapers
        else -> loadOrNull { repos.courses.papers() }.orEmpty().filter { it.kind != "quick" }
    }

    val activeCloudByExam = cloudAttempts
        .filter { it.status == "in_progress" || it.status == "preparing" }
        .associateBy { it.examId }

    val cloudCards = cloudExams.orEmpty().map { exam ->
        val lvl = inferLevelFromTags(exam.tags, exam.title)
        val total = exam.totalScore.roundToInt().takeIf { it > 0 } ?: if (lvl <= 2) 200 else 300
        val pass = exam.passLine?.roundToInt()?.takeIf { it > 0 } ?: ((total * 6) / 10)
        val mins = max(1, ((exam.totalDurationSeconds.takeIf { it > 0 } ?: 2400) + 59) / 60)
        val activeAtt = activeCloudByExam[exam.id]
        LearnerExamCardUi(
            id = exam.id,
            level = lvl,
            title = normalizedLocalizedText(exam.localizedTitle, exam.title.ifBlank { exam.id }),
            questionCount = max(1, exam.questionCount.takeIf { it > 0 } ?: 30),
            durationMinutes = mins,
            totalScore = total,
            passLine = pass,
            hasActiveDraft = activeAtt != null,
            isOnline = true,
            activeAttemptId = activeAtt?.id,
        )
    }
    val cloudIds = cloudCards.map { it.id }.toSet()
    val cloudExamMap = cloudExams.orEmpty().associateBy { it.id }

    val localPapers = allPapers.filter { it.id !in cloudIds }
    val draftByPaper = buildMap {
        for (paper in localPapers) {
            val draft = decodePaperDraft(loadPaperDraft(repos, paper.id))
            if (draft != null) put(paper.id, draft)
        }
    }
    val localCards = localPapers.map { paper ->
        val lvl = levelsByNum[paper.level]
        val totalScore = defaultTotalScore(paper.level, lvl, paper)
        val passLine = defaultPassLine(paper.level, lvl, totalScore)
        val minutes = max(1, ((paper.durationSec ?: 2100) + 59) / 60)
        val questions = max(1, paper.questionCount.takeIf { it > 0 } ?: 40)
        LearnerExamCardUi(
            id = paper.id,
            level = paper.level,
            title = paper.title,
            questionCount = questions,
            durationMinutes = minutes,
            totalScore = totalScore,
            passLine = passLine,
            hasActiveDraft = paper.id in draftByPaper,
            isOnline = false,
        )
    }

    val attempts = buildList {
        for (att in cloudAttempts) {
            val ex = cloudExamMap[att.examId]
            val lvl = inferLevelFromTags(ex?.tags.orEmpty(), att.examTitle.ifBlank { ex?.title.orEmpty() })
            val maxTotal = (att.maxTotal ?: ex?.totalScore)?.roundToInt()?.takeIf { it > 0 } ?: 200
            val pass = ex?.passLine?.roundToInt()?.takeIf { it > 0 } ?: ((maxTotal * 6) / 10)
            val inProg = att.status == "in_progress" || att.status == "preparing"
            val gradingWait = att.status == "grading" || (att.status == "submitted" && att.total == null)
            val ts = parseIsoMillis(att.submittedAt ?: att.startedAt) ?: 0L
            val title = ex?.let { normalizedLocalizedText(it.localizedTitle, it.title) }
                ?: normalizedLocalizedText(null, att.examTitle.ifBlank { att.examId })
            add(
                LearnerExamAttemptUi(
                    paperId = att.examId,
                    level = lvl,
                    title = title,
                    startedOrFinishedAtMs = ts,
                    totalScore = att.total?.roundToInt(),
                    maxScore = maxTotal,
                    passLine = pass,
                    inProgress = inProg,
                    isOnline = true,
                    attemptId = att.id,
                    awaitingGrading = gradingWait,
                ),
            )
        }
        for (paper in localPapers) {
            val lvl = levelsByNum[paper.level]
            val totalScore = defaultTotalScore(paper.level, lvl, paper)
            val passLine = defaultPassLine(paper.level, lvl, totalScore)
            draftByPaper[paper.id]?.let { draft ->
                add(
                    LearnerExamAttemptUi(
                        paperId = paper.id,
                        level = paper.level,
                        title = paper.title,
                        startedOrFinishedAtMs = draft.savedAtMs,
                        totalScore = null,
                        maxScore = totalScore,
                        passLine = passLine,
                        inProgress = true,
                    ),
                )
            }
            paper.lastResult?.let { last ->
                add(
                    LearnerExamAttemptUi(
                        paperId = paper.id,
                        level = paper.level,
                        title = paper.title,
                        startedOrFinishedAtMs = last.atMs,
                        totalScore = last.total.roundToInt(),
                        maxScore = last.totalMax.roundToInt().takeIf { it > 0 } ?: totalScore,
                        passLine = passLine,
                        inProgress = false,
                    ),
                )
            }
        }
    }.sortedWith(compareByDescending<LearnerExamAttemptUi> { it.inProgress }.thenByDescending { it.startedOrFinishedAtMs })

    return LearnerExamHallUiState(
        loaded = true,
        exams = cloudCards + localCards,
        attempts = attempts,
        activeAttempt = attempts.firstOrNull { it.inProgress },
    )
}
