package com.echinese.feature.learn.study

import com.echinese.core.data.cms.CmsPlacement
import com.echinese.core.data.discovery.DiscoveryItemDto
import com.echinese.core.data.learning.CloudPlacementBriefDto
import com.echinese.core.data.placement.CloudPlacementScoreResponseDto
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.study.PlacementResult
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

internal enum class HeroPillState { Completed, Current, Todo }

internal data class HeroLessonPillUi(
    val lessonId: String,
    val index: Int,
    val state: HeroPillState,
)

internal data class PrimaryCourseHeroUi(
    val course: CourseSummary,
    val pinned: Boolean,
    val returningAfter7Days: Boolean,
    val targetLessonId: String?,
    val targetLessonTitle: LocalizedText,
    val targetUnitTitle: LocalizedText,
    val completedCount: Int,
    val totalLessons: Int,
    val lessonPills: List<HeroLessonPillUi>,
    val inProgressLesson: Boolean = false,
)

internal data class FeaturedExamUi(
    val id: String,
    val title: LocalizedText,
    val questionCount: Int,
    val durationMinutes: Int,
    val totalScore: Int,
    val passLine: Int,
    val isOnline: Boolean = false,
    val attemptId: String? = null,
)

internal data class PlacementSummaryUi(
    val oralBand: String,
    val literacyBand: String,
    val profileKey: String,
)

internal data class FootprintDayUi(
    val dateKey: String,
    val weekdayIndex: Int,
    val active: Boolean,
    val isToday: Boolean,
)

internal data class ActiveExamDraftUi(
    val paperId: String,
    val title: LocalizedText,
    val isOnline: Boolean = false,
    val attemptId: String? = null,
)

internal data class LatestOnlineExamUi(
    val examId: String,
    val attemptId: String,
    val title: LocalizedText,
    val score: Int,
    val maxScore: Int,
    val passed: Boolean? = null,
    val awaitingTeacherGrading: Boolean = false,
)

internal data class LearnerHomeUiState(
    val loaded: Boolean = false,
    val loadFailed: Boolean = false,
    val greetingKey: String = "learner.home.greeting_morning",
    val userName: String? = null,
    val signedIn: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val activeExam: ActiveExamDraftUi? = null,
    val latestOnlineExam: LatestOnlineExamUi? = null,
    val cmsNotices: List<CmsPlacement> = emptyList(),
    val hero: PrimaryCourseHeroUi? = null,
    val reviewDueCount: Int = 0,
    val activeMistakeCount: Int = 0,
    val savedVocabCount: Int = 0,
    val placement: PlacementSummaryUi? = null,
    val featuredCourse: CourseSummary? = null,
    val featuredCourseSummary: LocalizedText? = null,
    val featuredCourseCompleted: Int = 0,
    val featuredCourseTotal: Int = 0,
    val featuredExam: FeaturedExamUi? = null,
    val featuredExamCoverUrl: String? = null,
    val discoveryFeed: List<DiscoveryItemDto> = emptyList(),
    val secondaryCourse: CourseSummary? = null,
    val hasAnyActivity: Boolean = false,
    val todayLessons: Int = 0,
    val dailyGoalType: String = "lessons",
    val dailyGoalTarget: Int = 1,
    val todayMinutes: Int = 0,
    val primaryGoal: String = "self",
    val daysUntilExam: Int? = null,
    val totalCompletedLessons: Int = 0,
    val activeDaysCount: Int = 0,
    val footprint: List<FootprintDayUi> = emptyList(),
    val step1Done: Boolean = false,
    val step2Done: Boolean = false,
    val step3Done: Boolean = false,
    val explainFollowUi: Boolean = false,
    val explainLang: String = "id",
) {
    val dailyGoalMet: Boolean
        get() = if (dailyGoalType == "minutes") {
            todayMinutes >= dailyGoalTarget.coerceAtLeast(1)
        } else {
            todayLessons >= dailyGoalTarget.coerceAtLeast(1)
        }
}

internal fun greetingKeyFor(nowMs: Long, zone: TimeZone): String {
    val hour = Instant.fromEpochMilliseconds(nowMs).toLocalDateTime(zone).hour
    return when {
        hour < 12 -> "learner.home.greeting_morning"
        hour < 18 -> "learner.home.greeting_afternoon"
        else -> "learner.home.greeting_evening"
    }
}

internal fun sundayZeroIndex(dayOfWeek: DayOfWeek): Int = when (dayOfWeek) {
    DayOfWeek.SUNDAY -> 0
    DayOfWeek.MONDAY -> 1
    DayOfWeek.TUESDAY -> 2
    DayOfWeek.WEDNESDAY -> 3
    DayOfWeek.THURSDAY -> 4
    DayOfWeek.FRIDAY -> 5
    DayOfWeek.SATURDAY -> 6
    else -> 0
}

internal fun toFeaturedExam(paper: PaperSummary): FeaturedExamUi {
    val mins = ((paper.durationSec ?: 2400) / 60).coerceAtLeast(1)
    val totalScore = if (paper.level <= 2) 200 else 300
    val passLine = if (paper.level <= 2) 120 else 180
    return FeaturedExamUi(
        id = paper.id,
        title = paper.title,
        questionCount = paper.questionCount.coerceAtLeast(20),
        durationMinutes = mins,
        totalScore = totalScore,
        passLine = passLine,
    )
}

internal fun toPlacementSummary(placement: PlacementResult): PlacementSummaryUi {
    val level = placement.estimate.level.coerceIn(1, 6)
    val listening = placement.estimate.parts["listening"] ?: 60.0
    val reading = placement.estimate.parts["reading"] ?: 60.0
    val oralLevel = if (listening >= reading + 15.0) (level + 1).coerceAtMost(6) else level
    val litLevel = if (reading >= listening + 15.0) (level + 1).coerceAtMost(6) else level
    val profileKey = when {
        listening >= reading + 12.0 -> "learner.home.placement_profile_oral"
        reading >= listening + 12.0 -> "learner.home.placement_profile_literacy"
        else -> "learner.home.placement_profile_balanced"
    }
    return PlacementSummaryUi(
        oralBand = "HSK $oralLevel",
        literacyBand = "HSK $litLevel",
        profileKey = profileKey,
    )
}

internal fun toPlacementSummaryFromCloud(dto: CloudPlacementBriefDto): PlacementSummaryUi {
    val profileKey = when (dto.profileKind.lowercase()) {
        "oral_ahead", "oral" -> "learner.home.placement_profile_oral"
        "literacy_ahead", "literacy" -> "learner.home.placement_profile_literacy"
        else -> "learner.home.placement_profile_balanced"
    }
    return PlacementSummaryUi(
        oralBand = dto.oralBand.ifBlank { "L1" },
        literacyBand = dto.literacyBand.ifBlank { "L1" },
        profileKey = profileKey,
    )
}

internal fun toPlacementSummaryFromScoreSnapshot(snap: CloudPlacementScoreResponseDto): PlacementSummaryUi {
    val profileKey = when (snap.profileKind.lowercase()) {
        "oral_ahead", "oral" -> "learner.home.placement_profile_oral"
        "literacy_ahead", "literacy" -> "learner.home.placement_profile_literacy"
        else -> "learner.home.placement_profile_balanced"
    }
    return PlacementSummaryUi(
        oralBand = snap.oral.band.ifBlank { "L0" },
        literacyBand = snap.literacy.band.ifBlank { "L0" },
        profileKey = profileKey,
    )
}
