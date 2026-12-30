package com.echinese.feature.learn.courses

import com.echinese.core.data.api.DiscoveredCourseDetail
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.RichCourseCatalogDiscovery
import com.echinese.core.data.cms.CmsChannel
import com.echinese.core.data.cms.CmsPlacement
import com.echinese.core.data.cms.CmsSlots
import com.echinese.core.data.discovery.DiscoverySurfaceResponseDto
import com.echinese.core.data.discovery.DiscoverySurfaces
import com.echinese.core.data.learning.CloudLearningOverviewDto
import com.echinese.core.data.paths.PublicLearningPathSummaryDto
import com.echinese.core.model.account.Session
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.study.Purpose
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
    val learningPaths: List<PublicLearningPathSummaryDto> = emptyList(),
    val activePathSlug: String? = null,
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
        // 阶段 1（Stale-While-Revalidate）：本地内存 / SQLite / 安装包有目录缓存时零网络等待立即出列表
        var emittedCached = false
        if (!lastState.value.loaded) {
            val cached = loadCachedCoursesState(repos)
            if (cached != null && cached.items.isNotEmpty()) {
                val cachedCourses = cached.items.map { it.toCourseSummary() }
                emit(
                    CoursesCatalogUiState(
                        loaded = true,
                        allCourses = cachedCourses,
                        richById = cached.items.associateBy { it.id },
                        channels = buildFallbackChannels(cachedCourses),
                    ),
                )
                emittedCached = true
            }
        }

        val signedIn = session != null && !session.guest
        coroutineScope {
            // 单波次全并行拉取：目录 + 槽位 + 云端总览（只拉一次！）+ CMS Hero + 学习路径 + 推荐展示面并发执行
            val slotsDef = async {
                try {
                    repos.courses.courses() to false
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    emptyList<CourseSummary>() to true
                }
            }
            val discoveredDef = async { loadDiscoveredDetails(repos) }
            val overviewDef = async { if (signedIn) safeOrNull { repos.cloudLearning?.overview() } else null }
            val cmsHeroDef = async {
                safeOrNull {
                    repos.cms?.placements(slot = CmsSlots.COURSES_HERO, locale = settings.uiLang, limit = 1)?.firstOrNull()
                }
            }
            val cmsChannelsDef = async {
                if (repos.discovery != null) emptyList() else safeOrNull { repos.cms?.channels(settings.uiLang) }.orEmpty()
            }
            val pathsDef = async { safeOrNull { repos.learningPaths?.publicPaths() }.orEmpty() }
            val activePathDef = async {
                if (signedIn) {
                    safeOrNull { repos.learningPaths?.activePath() }?.takeIf { it.status != "paused" }?.pathSlug
                } else {
                    null
                }
            }
            val discoveryDef = async {
                safeOrNull {
                    repos.discovery?.surface(DiscoverySurfaces.COURSE_CATALOG, settings.uiLang, settings.primaryGoal)
                }
            }

            val (slotCourses, baseProbeFailed) = slotsDef.await()
            val discoveredDetails = discoveredDef.await()
            val cloudOverview = overviewDef.await()
            val cmsHero = cmsHeroDef.await()
            val cmsChannels = cmsChannelsDef.await()
            val paths = pathsDef.await()
            val activeSlug = activePathDef.await()

            val merged = mergeCourseDetailSources(slotCourses, discoveredDetails)
            if (baseProbeFailed && merged.isEmpty()) {
                discoveryDef.cancel()
                if (!emittedCached) emit(CoursesCatalogUiState(loaded = true, loadFailed = true))
                return@coroutineScope
            }

            val baseState = composeCatalogState(
                settings = settings,
                merged = merged,
                discoveredDetails = discoveredDetails,
                cloudOverview = cloudOverview,
                cmsChannels = cmsChannels,
                cmsHero = cmsHero,
                paths = paths,
                activeSlug = activeSlug,
                discoverySurface = if (discoveryDef.isCompleted) discoveryDef.await() else null,
            )
            emit(baseState)

            // 阶段 2B：若推荐频道接口较慢，不阻塞列表与路径展示，到达后再平滑合入频道与封面
            if (!discoveryDef.isCompleted) {
                val surface = discoveryDef.await()
                if (surface != null && surface.sections.isNotEmpty()) {
                    emit(
                        applyDiscoveryChannels(
                            base = baseState,
                            cmsChannels = cmsChannels,
                            lang = settings.uiLang,
                            discoverySurface = surface,
                        ),
                    )
                }
            }
        }
    }

    private suspend fun composeCatalogState(
        settings: UserSettings,
        merged: List<MergedCourseSource>,
        discoveredDetails: List<DiscoveredCourseDetail>,
        cloudOverview: CloudLearningOverviewDto?,
        cmsChannels: List<CmsChannel>,
        cmsHero: CmsPlacement?,
        paths: List<PublicLearningPathSummaryDto>,
        activeSlug: String?,
        discoverySurface: DiscoverySurfaceResponseDto?,
    ): CoursesCatalogUiState {
        val cloudCourseById = cloudOverview?.courses.orEmpty().associateBy { it.courseId }
        val pinnedId = cloudOverview?.preferences?.pinnedCourseId?.takeIf { it.isNotBlank() }
            ?: settings.pinnedCourseId
        val detailById = discoveredDetails.associateBy { it.courseId }
        val isCloudCatalog = discoveredDetails.isNotEmpty()
        val hasLocalAttempts = if (!isCloudCatalog) true else safeOrNull { repos.study.hasAttempts().first() } == true
        val localCandidates = buildSet {
            if (!pinnedId.isNullOrBlank()) add(pinnedId)
            settings.currentCourseId?.takeIf { it.isNotBlank() }?.let(::add)
            cloudOverview?.courses.orEmpty().forEach { c ->
                if (c.startedLessons > 0 || c.completedLessons > 0) add(c.courseId)
            }
        }

        val richList = merged.map { entry ->
            val cloudDone = cloudCourseById[entry.id]?.completedLessons ?: 0
            CourseCardItem(
                id = entry.id,
                level = entry.level,
                track = entry.track,
                title = entry.title,
                totalLessons = entry.lessonCount.coerceAtLeast(1),
                doneLessons = cloudDone,
                pinned = entry.id == pinnedId,
                versionLabel = entry.versionLabel,
                packId = entry.packId,
                fromCatalog = entry.fromCatalog,
                summary = entry.summary,
                unitCount = entry.unitCount,
                estimatedMinutes = entry.estimatedMinutes,
                tags = entry.tags,
                translationLocales = entry.translationLocales,
                visibility = entry.visibility,
                coverUrl = entry.coverUrl,
                levelLabel = entry.levelLabel,
            )
        }
        val richById = richList.associateBy { it.id }
        val courses = richList.map { it.toCourseSummary() }
        val activeList = mutableListOf<ActiveCourseCardUi>()
        val seenIds = mutableSetOf<String>()
        val richCatalog = repos.catalog as? RichCourseCatalogDiscovery

        suspend fun tryPushActive(course: CourseSummary, forceInclude: Boolean) {
            if (course.id in seenIds) return
            val cloudEntry = cloudCourseById[course.id]
            val cloudStarted = (cloudEntry?.startedLessons ?: 0) > 0 || (cloudEntry?.completedLessons ?: 0) > 0
            val shouldReadLocal = hasLocalAttempts && (!isCloudCatalog || forceInclude || course.id in localCandidates)
            if (!forceInclude && !cloudStarted && !shouldReadLocal) return
            // 严禁在云端目录模式下对全量 12 门课程逐个触发 lessonProgress()/outline() 全课包下载！
            val progress = if (shouldReadLocal) {
                safeOrNull { repos.study.lessonProgress(course.id).first() }.orEmpty()
            } else {
                emptyList()
            }
            val localCompleted = progress.count { it.state == LessonStatus.DONE }
            val completed = maxOf(localCompleted, cloudEntry?.completedLessons ?: 0)
            val hasStarted = completed > 0 || cloudStarted ||
                progress.any { it.state == LessonStatus.IN_PROGRESS || it.sectionsDone.isNotEmpty() }
            if (!forceInclude && !hasStarted) return
            val doneIds = progress.filter { it.state == LessonStatus.DONE }.map { it.lessonId }.toSet()
            val cachedLessons = (detailById[course.id] ?: safeOrNull { richCatalog?.cachedCatalogCourseDetail(course.id) })
                ?.lessons.orEmpty().sortedBy { it.order }
            val targetId = cloudEntry?.lastLessonId?.takeIf { it.isNotBlank() }
                ?: cachedLessons.firstOrNull { it.lessonId !in doneIds }?.lessonId
                ?: cachedLessons.firstOrNull()?.lessonId
                ?: if (!isCloudCatalog) {
                    val outline = safeOrNull { repos.courses.outline(course.id) }
                    val ordered = outline?.units?.sortedBy { it.order }.orEmpty()
                        .flatMap { u -> u.lessons.sortedBy { it.order } }
                    ordered.firstOrNull { it.id !in doneIds }?.id ?: ordered.firstOrNull()?.id
                } else {
                    null
                }
            val total = maxOf(course.lessonCount, cachedLessons.size, completed, 1)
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
        val base = CoursesCatalogUiState(
            loaded = true,
            allCourses = orderedAll,
            richById = richById,
            activeCourses = activeList,
            activeCourseIds = activeIds,
            channels = buildFallbackChannels(orderedAll),
            cmsChannels = visibleCmsChannels(cmsChannels, richList),
            cmsHero = cmsHero,
            learningPaths = paths,
            activePathSlug = activeSlug,
        )
        return applyDiscoveryChannels(base, cmsChannels, settings.uiLang, discoverySurface)
    }

    private fun applyDiscoveryChannels(
        base: CoursesCatalogUiState,
        cmsChannels: List<CmsChannel>,
        lang: String,
        discoverySurface: DiscoverySurfaceResponseDto?,
    ): CoursesCatalogUiState {
        val byId = base.allCourses.associateBy { it.id }
        val discoveryChannels = discoverySurface?.sections.orEmpty().mapNotNull { sec ->
            val secCourses = sec.items.filter { it.kind == "course" }.mapNotNull { item ->
                byId[item.id]?.let { existing ->
                    if (existing.coverUrl == null && item.coverUrl != null) existing.copy(coverUrl = item.coverUrl) else existing
                }
            }
            if (secCourses.isEmpty()) null
            else CourseChannelUi(slug = sec.slug, labelKey = "", courses = secCourses, customLabel = sec.title)
        }
        val richList = base.richById.values.toList()
        val visibleCms = visibleCmsChannels(cmsChannels, richList)
        val channels = when {
            discoveryChannels.isNotEmpty() -> {
                val hasAll = discoveryChannels.any { ch ->
                    val sl = ch.slug.lowercase()
                    sl == "all" || sl.startsWith("all-") || sl.endsWith("-all") ||
                        (base.allCourses.isNotEmpty() && ch.courses.size >= base.allCourses.size)
                }
                if (hasAll) discoveryChannels
                else listOf(CourseChannelUi("all", "learner.courses.all_channel", base.allCourses)) + discoveryChannels
            }
            visibleCms.isNotEmpty() -> visibleCms.map { ch ->
                val matched = filterCoursesByCmsChannel(richList, ch, query = "", lang = lang)
                    .map { it.toCourseSummary() }
                CourseChannelUi(slug = ch.slug, labelKey = "", courses = matched, customLabel = ch.label)
            }
            else -> buildFallbackChannels(base.allCourses)
        }
        return base.copy(channels = channels, cmsChannels = visibleCms)
    }

    private fun buildFallbackChannels(orderedAll: List<CourseSummary>): List<CourseChannelUi> {
        if (orderedAll.isEmpty()) return emptyList()
        val result = mutableListOf(CourseChannelUi("all", "learner.courses.all_channel", orderedAll))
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
    coverUrl = coverUrl,
    levelLabel = levelLabel,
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
