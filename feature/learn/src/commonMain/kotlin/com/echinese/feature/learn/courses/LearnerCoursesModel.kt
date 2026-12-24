package com.echinese.feature.learn.courses

import com.echinese.core.data.api.Repositories
import com.echinese.core.data.cms.CmsChannel
import com.echinese.core.data.cms.CmsPlacement
import com.echinese.core.model.account.Session
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.study.Purpose
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update

internal enum class CourseCoverTone { Navy, Porcelain, Emerald }

internal data class ActiveCourseCardUi(
    val course: CourseSummary,
    val monogram: String,
    val pinned: Boolean,
    val completedLessons: Int,
    val totalLessons: Int,
    val targetLessonId: String?,
)

internal data class CourseChannelUi(
    val slug: String,
    val labelKey: String,
    val courses: List<CourseSummary>,
    val customLabel: String? = null,
)

internal data class CoursesCatalogUiState(
    val loaded: Boolean = false,
    val loadFailed: Boolean = false,
    val allCourses: List<CourseSummary> = emptyList(),
    val richById: Map<String, CourseCardItem> = emptyMap(),
    val activeCourses: List<ActiveCourseCardUi> = emptyList(),
    val activeCourseIds: Set<String> = emptySet(),
    val channels: List<CourseChannelUi> = emptyList(),
    val cmsChannels: List<CmsChannel> = emptyList(),
    val cmsHero: CmsPlacement? = null,
)

internal class LearnerCoursesModel(private val repos: Repositories) {
    private val retryToken = MutableStateFlow(0)
    private val lastState = MutableStateFlow(CoursesCatalogUiState())
    val last: CoursesCatalogUiState get() = lastState.value

    fun retry() {
        retryToken.update { it + 1 }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<CoursesCatalogUiState> = flow {
        emit(lastState.value)
        combine(repos.settings.settings, repos.account.session, retryToken) { settings, session, _ ->
            settings to session
        }.flatMapLatest { (settings, session) ->
            loadCatalogFlow(settings, session)
        }.collect { next ->
            lastState.value = next
            emit(next)
        }
    }.distinctUntilChanged()

    private fun loadCatalogFlow(settings: UserSettings, session: Session?): Flow<CoursesCatalogUiState> = flow {
        val baseProbeFailed = try {
            repos.courses.courses()
            false
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            true
        }

        val cmsState = loadCoursesState(repos, cmsApi = repos.cms, locale = settings.uiLang)
        if (baseProbeFailed && cmsState.items.isEmpty()) {
            emit(CoursesCatalogUiState(loaded = true, loadFailed = true))
            return@flow
        }

        val signedIn = session != null && !session.guest
        val cloudOverview = if (signedIn) safeOrNull { repos.cloudLearning?.overview() } else null
        val cloudCourseById = cloudOverview?.courses.orEmpty().associateBy { it.courseId }
        val pinnedId = settings.pinnedCourseId ?: cloudOverview?.preferences?.pinnedCourseId

        val richById = cmsState.items.associateBy { it.id }
        val courses = cmsState.items.map { it.toCourseSummary() }
        val activeList = mutableListOf<ActiveCourseCardUi>()
        val seenIds = mutableSetOf<String>()

        suspend fun tryPushActive(course: CourseSummary, forceInclude: Boolean) {
            if (course.id in seenIds) return
            val progress = safeOrNull { repos.study.lessonProgress(course.id).first() }.orEmpty()
            val localCompleted = progress.count { it.state == LessonStatus.DONE }
            val cloudEntry = cloudCourseById[course.id]
            val completed = maxOf(localCompleted, cloudEntry?.completedLessons ?: 0)
            val hasStarted = completed > 0 ||
                (cloudEntry?.startedLessons ?: 0) > 0 ||
                progress.any { it.state == LessonStatus.IN_PROGRESS || it.sectionsDone.isNotEmpty() }
            if (!forceInclude && !hasStarted) return
            val outline = safeOrNull { repos.courses.outline(course.id) }
            val orderedLessons = outline?.units?.sortedBy { it.order }.orEmpty()
                .flatMap { u -> u.lessons.sortedBy { it.order } }
            val doneIds = progress.filter { it.state == LessonStatus.DONE }.map { it.lessonId }.toSet()
            val targetId = orderedLessons.firstOrNull { it.id !in doneIds }?.id
                ?: cloudEntry?.lastLessonId
                ?: orderedLessons.firstOrNull()?.id
            val total = maxOf(course.lessonCount, orderedLessons.size, completed, 1)
            seenIds += course.id
            activeList += ActiveCourseCardUi(
                course = course,
                monogram = monogramFor(course),
                pinned = pinnedId == course.id,
                completedLessons = completed,
                totalLessons = total,
                targetLessonId = targetId,
            )
        }

        if (!pinnedId.isNullOrBlank()) {
            courses.firstOrNull { it.id == pinnedId }?.let { tryPushActive(it, forceInclude = true) }
        }
        for (course in courses) {
            tryPushActive(course, forceInclude = false)
        }

        val activeIds = activeList.map { it.course.id }.toSet()
        val orderedAll = courses.filter { it.id !in activeIds } + courses.filter { it.id in activeIds }
        val visibleCms = visibleCmsChannels(cmsState.cmsChannels, cmsState.items)
        val channels = if (visibleCms.isNotEmpty()) {
            visibleCms.map { ch ->
                val matched = filterCoursesByCmsChannel(cmsState.items, ch, query = "", lang = settings.uiLang)
                    .map { it.toCourseSummary() }
                CourseChannelUi(slug = ch.slug, labelKey = "", courses = matched, customLabel = ch.label)
            }
        } else {
            buildFallbackChannels(orderedAll)
        }

        emit(
            CoursesCatalogUiState(
                loaded = true,
                allCourses = orderedAll,
                richById = richById,
                activeCourses = activeList,
                activeCourseIds = activeIds,
                channels = channels,
                cmsChannels = visibleCms,
                cmsHero = cmsState.cmsHero,
            ),
        )
    }

    private fun buildFallbackChannels(orderedAll: List<CourseSummary>): List<CourseChannelUi> {
        if (orderedAll.isEmpty()) return emptyList()
        val result = mutableListOf(
            CourseChannelUi("all", "learner.courses.all_channel", orderedAll),
        )
        val basic = orderedAll.filter { it.level in 1..2 }
        if (basic.isNotEmpty() && basic.size < orderedAll.size) {
            result += CourseChannelUi("basic", "learner.courses.channel_hsk_basic", basic)
        }
        val inter = orderedAll.filter { it.level >= 3 }
        if (inter.isNotEmpty() && inter.size < orderedAll.size) {
            result += CourseChannelUi("inter", "learner.courses.channel_hsk_inter", inter)
        }
        val practical = orderedAll.filter {
            val norm = Purpose.normalize(it.track)
            norm == Purpose.WORK || norm == Purpose.DAILY
        }
        if (practical.isNotEmpty() && practical.size < orderedAll.size) {
            result += CourseChannelUi("practical", "learner.courses.channel_practical", practical)
        }
        return result
    }

    private suspend fun <T> safeOrNull(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

private fun CourseCardItem.toCourseSummary(): CourseSummary = CourseSummary(
    id = id,
    level = level,
    track = track,
    title = title,
    lessonCount = totalLessons,
)

internal fun monogramFor(course: CourseSummary): String {
    if (course.level > 0) return "H${course.level}"
    val raw = course.id.trim().uppercase()
    return if (raw.length >= 2) raw.take(2) else "CN"
}

internal fun coverToneForIndex(index: Int): CourseCoverTone = when (index % 3) {
    1 -> CourseCoverTone.Porcelain
    2 -> CourseCoverTone.Emerald
    else -> CourseCoverTone.Navy
}

internal fun summaryKeyForTrack(track: String): String = when (Purpose.normalize(track)) {
    Purpose.WORK -> "learner.courses.summary_work"
    Purpose.DAILY -> "learner.courses.summary_daily"
    else -> "learner.courses.summary_exam"
}
