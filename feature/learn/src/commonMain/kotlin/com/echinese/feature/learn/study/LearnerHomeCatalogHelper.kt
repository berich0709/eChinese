package com.echinese.feature.learn.study

import com.echinese.core.data.api.DiscoveredCourseDetail
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.RichCourseCatalogDiscovery
import com.echinese.core.data.exam.ExamSummaryDto
import com.echinese.core.data.exam.normalizedLocalizedText
import com.echinese.core.designsystem.i18n.localDate
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.study.Purpose
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlin.math.roundToInt

internal data class HomeCatalogBundle(
    val courses: List<CourseSummary>,
    val tagsByCourseId: Map<String, List<String>>,
    val summaryByCourseId: Map<String, LocalizedText> = emptyMap(),
    val discoveredCourseIds: Set<String> = emptySet(),
)

/**
 * 仅读本地内存 / SQLite / 安装包内置目录缓存，零网络等待，用于冷启动首页 <30ms 首屏快显。
 */
internal suspend fun loadCachedHomeCourses(repos: Repositories): HomeCatalogBundle? {
    val rich = repos.catalog as? RichCourseCatalogDiscovery ?: return null
    val cachedDetails = try {
        rich.cachedCatalogCourseDetails()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }
    if (cachedDetails.isEmpty()) return null
    return mergeCatalogBundle(discoveredDetails = cachedDetails, slotCourses = null)
}

/**
 * 合并选课表/本地课程与动态目录 `/v1/catalog/courses`（对齐 Web HomePage `fetchCatalogCourses`）：
 * 先拉单次 `/v1/catalog/courses` 预热目录缓存，再合并选课表槽位（零额外单课请求）；离线或无后端回退本地 `courses()`。
 */
internal suspend fun loadMergedHomeCourses(repos: Repositories): HomeCatalogBundle {
    val catalog = repos.catalog
    val discoveredDetails: List<DiscoveredCourseDetail> = try {
        when {
            catalog is RichCourseCatalogDiscovery -> catalog.catalogCourseDetails()
            catalog != null -> catalog.catalogCourses().map { dc ->
                DiscoveredCourseDetail(
                    courseId = dc.courseId,
                    packId = dc.packId,
                    title = dc.title,
                    level = dc.level,
                    contentVersion = dc.contentVersion,
                    version = dc.version,
                )
            }
            else -> emptyList()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }
    val slotCourses = try {
        repos.courses.courses()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    if (slotCourses == null && discoveredDetails.isEmpty()) {
        throw IllegalStateException("both courses and catalog failed")
    }
    return mergeCatalogBundle(discoveredDetails = discoveredDetails, slotCourses = slotCourses)
}

private fun mergeCatalogBundle(
    discoveredDetails: List<DiscoveredCourseDetail>,
    slotCourses: List<CourseSummary>?,
): HomeCatalogBundle {
    val byId = LinkedHashMap<String, CourseSummary>()
    val tagsById = LinkedHashMap<String, List<String>>()
    val summaryById = LinkedHashMap<String, LocalizedText>()
    val discoveredIds = LinkedHashSet<String>()
    val slotById = slotCourses.orEmpty().associateBy { it.id }

    for (detail in discoveredDetails) {
        val slot = slotById[detail.courseId]
        val inferredTrack = inferTrackFromTags(detail.tags, slot?.track.orEmpty())
        val isL0 = detail.levelLabel?.trim()?.equals("L0", ignoreCase = true) == true ||
            detail.tags.any { it.equals("level:l0", ignoreCase = true) }
        byId[detail.courseId] = CourseSummary(
            id = detail.courseId,
            level = if (isL0) 0 else (detail.level.takeIf { it > 0 } ?: slot?.level ?: 1).coerceAtLeast(1),
            track = inferredTrack,
            title = if (detail.title.values.isNotEmpty()) detail.title else (slot?.title ?: detail.title),
            version = detail.version,
            unitCount = detail.unitCount.takeIf { it > 0 } ?: (slot?.unitCount ?: 0),
            lessonCount = detail.lessonCount.takeIf { it > 0 } ?: (slot?.lessonCount ?: 0),
            coverUrl = detail.coverUrl ?: slot?.coverUrl,
            levelLabel = detail.levelLabel ?: slot?.levelLabel,
        )
        tagsById[detail.courseId] = detail.tags
        if (detail.summary.values.isNotEmpty()) {
            summaryById[detail.courseId] = detail.summary
        }
        discoveredIds.add(detail.courseId)
    }
    for (slot in slotCourses.orEmpty()) {
        if (!byId.containsKey(slot.id)) {
            byId[slot.id] = slot
        }
    }
    return HomeCatalogBundle(
        courses = byId.values.toList(),
        tagsByCourseId = tagsById,
        summaryByCourseId = summaryById,
        discoveredCourseIds = discoveredIds,
    )
}

private fun inferTrackFromTags(tags: List<String>, fallback: String): String {
    val lowered = tags.map { it.trim().lowercase() }
    return when {
        lowered.any { it == "scenario:workplace" || it == "purpose:work" || it == "purpose:micro" } -> Purpose.WORK
        lowered.any { it == "scenario:exam" || it == "purpose:exam" || it == "purpose:mock" } -> Purpose.EXAM
        lowered.any { it == "scenario:daily" || it == "purpose:textbook" } -> Purpose.DAILY
        else -> fallback
    }
}

/** 100% 对齐 Web HomePage 主修课选择顺序：置顶课 → 云端/本地在学课 → 职场微课优先（dewi） → 级别匹配 → 首门公开课。 */
internal fun selectHomePrimaryCourse(
    courses: List<CourseSummary>,
    tagsByCourseId: Map<String, List<String>>,
    pinnedId: String?,
    activeCourseId: String?,
    currentCourseId: String?,
    primaryGoal: String,
    goal: Goal?,
    onboardingCompleted: Boolean,
): CourseSummary? {
    if (courses.isEmpty()) return null
    if (!pinnedId.isNullOrBlank()) courses.firstOrNull { it.id == pinnedId }?.let { return it }
    if (!activeCourseId.isNullOrBlank()) courses.firstOrNull { it.id == activeCourseId }?.let { return it }
    if (onboardingCompleted && primaryGoal == "workplace") {
        courses.firstOrNull { course ->
            val tags = tagsByCourseId[course.id].orEmpty().map { it.trim().lowercase() }
            tags.any { it == "purpose:micro" || it == "scenario:workplace" } || Purpose.normalize(course.track) == Purpose.WORK
        }?.let { return it }
    }
    if (goal != null) courses.firstOrNull { it.level == goal.level }?.let { return it }
    if (onboardingCompleted) {
        if (!currentCourseId.isNullOrBlank()) courses.firstOrNull { it.id == currentCourseId }?.let { return it }
        return courses.firstOrNull()
    }
    return null
}

internal fun parseIsoToEpochMs(iso: String?): Long? {
    val trimmed = iso?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return runCatching { Instant.parse(trimmed).toEpochMilliseconds() }.getOrNull()
}

internal fun resolveDaysUntilExam(
    cloudDaysUntilExam: Int?,
    targetExamDate: String?,
    nowMs: Long,
    zone: TimeZone,
): Int? {
    if (cloudDaysUntilExam != null) return cloudDaysUntilExam.coerceAtLeast(0)
    val raw = targetExamDate?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    raw.toIntOrNull()?.let { return it.coerceAtLeast(0) }
    val parsed = runCatching { LocalDate.parse(raw) }.getOrNull() ?: return null
    return localDate(nowMs, zone).daysUntil(parsed).coerceAtLeast(0)
}

internal fun ExamSummaryDto.toFeaturedOnlineExamUi(attemptId: String?): FeaturedExamUi {
    val total = totalScore.roundToInt().takeIf { it > 0 } ?: 200
    val pass = passLine?.roundToInt()?.takeIf { it > 0 } ?: ((total * 6) / 10)
    return FeaturedExamUi(
        id = id,
        title = normalizedLocalizedText(localizedTitle, title.ifBlank { id }),
        questionCount = questionCount.takeIf { it > 0 } ?: 30,
        durationMinutes = ((totalDurationSeconds.takeIf { it > 0 } ?: 2400) + 59) / 60,
        totalScore = total,
        passLine = pass,
        isOnline = true,
        attemptId = attemptId,
    )
}

internal suspend fun findHomeActiveExamDraft(repos: Repositories, papers: List<PaperSummary>): ActiveExamDraftUi? {
    for (paper in papers) {
        val draft = try {
            repos.study.paperDraft(paper.id)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (!draft.isNullOrBlank()) return ActiveExamDraftUi(paper.id, paper.title)
    }
    return null
}

internal data class HomeOnlineExamSnapshot(
    val activeExam: ActiveExamDraftUi? = null,
    val latestExam: LatestOnlineExamUi? = null,
    val featuredOnlineExam: FeaturedExamUi? = null,
)

internal suspend fun loadHomeOnlineExamSnapshot(repos: Repositories, signedIn: Boolean): HomeOnlineExamSnapshot {
    val api = repos.examApi ?: return HomeOnlineExamSnapshot()
    if (!signedIn) {
        val pub = homeSafeOrNull { api.publicExams() }.orEmpty().firstOrNull() ?: return HomeOnlineExamSnapshot()
        return HomeOnlineExamSnapshot(featuredOnlineExam = pub.toFeaturedOnlineExamUi(null))
    }
    val (exams, attempts) = coroutineScope {
        val exDef = async { (homeSafeOrNull { api.exams() } ?: homeSafeOrNull { api.publicExams() }).orEmpty() }
        val attDef = async { homeSafeOrNull { api.attempts() }.orEmpty() }
        exDef.await() to attDef.await()
    }
    val examById = exams.associateBy { it.id }
    val activeAtt = attempts.firstOrNull { it.status == "in_progress" || it.status == "preparing" }
    val activeUi = activeAtt?.let { att ->
        val summary = examById[att.examId]
        val title = summary?.let { normalizedLocalizedText(it.localizedTitle, it.title) }
            ?: LocalizedText.of("id" to att.examTitle, "en" to att.examTitle, "zh" to att.examTitle)
        ActiveExamDraftUi(paperId = att.examId, title = title, isOnline = true, attemptId = att.id)
    }
    val completedAtt = attempts.firstOrNull {
        it.status == "grading" || ((it.status == "finalized" || it.status == "submitted") && it.total != null)
    }
    val latestUi = completedAtt?.let { att ->
        val summary = examById[att.examId]
        val title = summary?.let { normalizedLocalizedText(it.localizedTitle, it.title) }
            ?: LocalizedText.of("id" to att.examTitle, "en" to att.examTitle, "zh" to att.examTitle)
        val isGrading = att.status == "grading"
        val score = (att.total ?: 0.0).roundToInt()
        val max = (att.maxTotal ?: summary?.totalScore ?: 200.0).roundToInt().coerceAtLeast(1)
        val passLine = summary?.passLine?.roundToInt()?.takeIf { it > 0 } ?: ((max * 6) / 10)
        val passed = if (isGrading || att.total == null) null else score >= passLine
        LatestOnlineExamUi(
            examId = att.examId,
            attemptId = att.id,
            title = title,
            score = score,
            maxScore = max,
            passed = passed,
            awaitingTeacherGrading = isGrading,
        )
    }
    val topExam = exams.firstOrNull()
    val topAttemptId = topExam?.let { ex ->
        attempts.firstOrNull { it.examId == ex.id && (it.status == "in_progress" || it.status == "preparing") }?.id
    }
    return HomeOnlineExamSnapshot(
        activeExam = activeUi,
        latestExam = latestUi,
        featuredOnlineExam = topExam?.toFeaturedOnlineExamUi(topAttemptId),
    )
}

internal suspend fun buildHomePrimaryHero(
    repos: Repositories,
    course: CourseSummary,
    isDiscoveredBackendCourse: Boolean,
    allowRemoteDetail: Boolean,
    pinned: Boolean,
    progress: List<LessonProgress>,
    cloudCompleted: Int,
    cloudStarted: Int,
    cloudLastLessonId: String?,
    cloudCompletedIds: Set<String>,
    cloudLastActiveMs: Long?,
    totalCompletedAllCourses: Int,
    goal: Goal?,
    nowMs: Long,
): PrimaryCourseHeroUi {
    val orderedLessons = resolveHeroLessons(repos, course.id, isDiscoveredBackendCourse, allowRemoteDetail)
    val progressById = progress.associateBy { it.lessonId }
    val completedCount = maxOf(progress.count { it.state == LessonStatus.DONE }, cloudCompleted)
    val totalLessons = maxOf(course.lessonCount, orderedLessons.size, 1)

    fun isDone(lessonId: String, index: Int): Boolean =
        progressById[lessonId]?.state == LessonStatus.DONE ||
            lessonId in cloudCompletedIds ||
            (cloudCompletedIds.isEmpty() && index < cloudCompleted)

    val inProgressMidLesson = cloudStarted > cloudCompleted || progress.any { it.state == LessonStatus.IN_PROGRESS }
    val targetRef = (if (!cloudLastLessonId.isNullOrBlank()) {
        orderedLessons.withIndex().firstOrNull { (idx, ref) -> ref.id == cloudLastLessonId && !isDone(ref.id, idx) }?.value
    } else null)
        ?: orderedLessons.withIndex().firstOrNull { (idx, ref) -> !isDone(ref.id, idx) }?.value
        ?: cloudLastLessonId?.let { lastId -> orderedLessons.firstOrNull { it.id == lastId } }
        ?: orderedLessons.firstOrNull()

    val targetLessonId = targetRef?.id ?: cloudLastLessonId ?: goal?.startLessonId
    val localLatestMs = progress.mapNotNull { it.completedAt }.maxOrNull() ?: 0L
    val latestActiveMs = maxOf(localLatestMs, cloudLastActiveMs ?: 0L)
    val sevenDaysMs = 7L * 24L * 60L * 60L * 1000L
    val returning = totalCompletedAllCourses > 0 && latestActiveMs > 0L && (nowMs - latestActiveMs) >= sevenDaysMs
    val pills = orderedLessons.take(9).mapIndexed { idx, ref ->
        val state = when {
            ref.id == targetLessonId -> HeroPillState.Current
            isDone(ref.id, idx) -> HeroPillState.Completed
            else -> HeroPillState.Todo
        }
        HeroLessonPillUi(lessonId = ref.id, index = idx + 1, state = state)
    }
    return PrimaryCourseHeroUi(
        course = course,
        pinned = pinned,
        returningAfter7Days = returning,
        targetLessonId = targetLessonId,
        targetLessonTitle = targetRef?.title ?: course.title,
        targetUnitTitle = targetRef?.unitTitle ?: LocalizedText.Empty,
        completedCount = completedCount,
        totalLessons = totalLessons,
        lessonPills = pills,
        inProgressLesson = inProgressMidLesson,
    )
}

private data class HeroLessonRef(val id: String, val title: LocalizedText, val unitTitle: LocalizedText)

private suspend fun resolveHeroLessons(
    repos: Repositories,
    courseId: String,
    isDiscoveredBackendCourse: Boolean,
    allowRemoteDetail: Boolean,
): List<HeroLessonRef> {
    val rich = repos.catalog as? RichCourseCatalogDiscovery
    if (isDiscoveredBackendCourse && rich != null) {
        val detail = homeSafeOrNull {
            if (allowRemoteDetail) rich.catalogCourseDetail(courseId) else rich.cachedCatalogCourseDetail(courseId)
        }
        if (detail != null && detail.lessons.isNotEmpty()) {
            return detail.lessons.sortedBy { it.order }.map { ls ->
                HeroLessonRef(id = ls.lessonId, title = normalizedLocalizedText(ls.title), unitTitle = LocalizedText.Empty)
            }
        }
        if (!allowRemoteDetail) return emptyList()
    }
    val outline = homeSafeOrNull { repos.courses.outline(courseId) } ?: return emptyList()
    return outline.units.sortedBy { it.order }.flatMap { unit ->
        unit.lessons.sortedBy { it.order }.map { lesson ->
            HeroLessonRef(id = lesson.id, title = lesson.title, unitTitle = unit.title)
        }
    }
}

internal suspend fun <T> homeSafeOrNull(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
