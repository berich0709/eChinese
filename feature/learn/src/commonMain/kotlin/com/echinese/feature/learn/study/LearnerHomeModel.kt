package com.echinese.feature.learn.study

import com.echinese.core.data.api.Repositories
import com.echinese.core.data.cms.CmsPlacement
import com.echinese.core.data.cms.CmsSlots
import com.echinese.core.data.learning.CloudLearningOverviewDto
import com.echinese.core.designsystem.i18n.localDate
import com.echinese.core.model.account.Session
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.platform.api.Clock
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
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus

internal class LearnerHomeModel(
    private val repos: Repositories,
    private val clock: Clock,
    private val zone: TimeZone = TimeZone.currentSystemDefault(),
) {
    private val retryToken = MutableStateFlow(0)
    private val lastState = MutableStateFlow(LearnerHomeUiState())
    val last: LearnerHomeUiState get() = lastState.value

    fun retry() {
        retryToken.update { it + 1 }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<LearnerHomeUiState> = flow {
        emit(lastState.value)
        combine(
            repos.study.goal(),
            repos.settings.settings,
            repos.account.session,
            repos.study.knowledgeStates(),
            retryToken,
        ) { goal, settings, session, knowledge, _ ->
            HomeInputs(goal, settings, session, knowledge)
        }.flatMapLatest { inputs ->
            buildHomeFlow(inputs)
        }.collect { next ->
            lastState.value = next
            emit(next)
        }
    }.distinctUntilChanged()

    private fun buildHomeFlow(inputs: HomeInputs): Flow<LearnerHomeUiState> = flow {
        val nowMs = clock.nowMs()
        val greeting = greetingKeyFor(nowMs, zone)
        val signedIn = inputs.session != null && !inputs.session.guest
        val userName = if (signedIn) {
            inputs.session?.displayName?.takeIf { it.isNotBlank() }
                ?: inputs.session?.email?.substringBefore('@')?.takeIf { it.isNotBlank() }
        } else {
            null
        }

        // 阶段 1（Stale-While-Revalidate）：冷启动若本地 SQLite / 安装包已有目录缓存，零网络等待立即先出首屏
        var emittedCached = false
        if (!lastState.value.loaded) {
            val cachedBundle = loadCachedHomeCourses(repos)
            if (cachedBundle != null && cachedBundle.courses.isNotEmpty()) {
                emit(
                    composeHomeState(
                        inputs = inputs,
                        nowMs = nowMs,
                        greeting = greeting,
                        signedIn = signedIn,
                        userName = userName,
                        catalogBundle = cachedBundle,
                        cloudOverview = null,
                        cmsNotices = emptyList(),
                        examSnap = HomeOnlineExamSnapshot(),
                        allowRemoteHeroDetail = false,
                    ),
                )
                emittedCached = true
            }
        }

        // 阶段 2：单波次全并行网络刷新（目录 + 学习总览 + CMS 展位 + 在线考试快照并发拉取）
        val remote = coroutineScope {
            val catalogDef = async {
                try {
                    loadMergedHomeCourses(repos)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
            val overviewDef = async {
                if (signedIn) {
                    homeSafeOrNull { withTimeoutOrNull(1_500L) { repos.flushLearnEvents?.invoke() } }
                    homeSafeOrNull { repos.cloudLearning?.overview() }
                } else {
                    null
                }
            }
            val vocabCountDef = async {
                if (signedIn) homeSafeOrNull { repos.cloudLearning?.savedVocab(limit = 1)?.totalCount } else null
            }
            val mistakeCountDef = async {
                if (signedIn) homeSafeOrNull { repos.cloudLearning?.mistakes(status = "active", limit = 50)?.items?.size } else null
            }
            val cmsDef = async {
                homeSafeOrNull {
                    repos.cms?.placements(slot = "home_banner", locale = inputs.settings.uiLang, limit = 3)
                }.orEmpty()
            }
            val examDef = async { loadHomeOnlineExamSnapshot(repos, signedIn) }
            val discDef = async { loadHomeDiscoverySnapshot(repos, inputs.settings.uiLang, inputs.settings.primaryGoal) }
            HomeRemoteBatch(
                catalog = catalogDef.await(),
                cloudOverview = overviewDef.await(),
                cloudVocabCount = vocabCountDef.await(),
                cloudMistakeCount = mistakeCountDef.await(),
                cmsNotices = cmsDef.await(),
                examSnap = examDef.await(),
                discovery = discDef.await(),
            )
        }

        val catalogBundle = remote.catalog
        if (catalogBundle == null) {
            if (!emittedCached) {
                emit(
                    LearnerHomeUiState(
                        loaded = true,
                        loadFailed = true,
                        greetingKey = greeting,
                        userName = userName,
                        signedIn = signedIn,
                    ),
                )
            }
            return@flow
        }

        emit(
            composeHomeState(
                inputs = inputs,
                nowMs = nowMs,
                greeting = greeting,
                signedIn = signedIn,
                userName = userName,
                catalogBundle = catalogBundle,
                cloudOverview = remote.cloudOverview,
                cloudVocabCount = remote.cloudVocabCount,
                cloudMistakeCount = remote.cloudMistakeCount,
                cmsNotices = remote.cmsNotices,
                examSnap = remote.examSnap,
                discovery = remote.discovery,
                allowRemoteHeroDetail = true,
            ),
        )
    }

    private suspend fun composeHomeState(
        inputs: HomeInputs,
        nowMs: Long,
        greeting: String,
        signedIn: Boolean,
        userName: String?,
        catalogBundle: HomeCatalogBundle,
        cloudOverview: CloudLearningOverviewDto?,
        cloudVocabCount: Int? = null,
        cloudMistakeCount: Int? = null,
        cmsNotices: List<CmsPlacement>,
        examSnap: HomeOnlineExamSnapshot,
        discovery: HomeDiscoverySnapshot = HomeDiscoverySnapshot(),
        allowRemoteHeroDetail: Boolean,
    ): LearnerHomeUiState {
        val courses = catalogBundle.courses
        val papers = homeSafeOrNull { repos.courses.papers() }.orEmpty()
        val activeExam = examSnap.activeExam ?: findHomeActiveExamDraft(repos, papers)
        val placement = homeSafeOrNull { repos.study.lastPlacement() }?.let(::toPlacementSummary)
            ?: cloudOverview?.latestPlacement?.let(::toPlacementSummaryFromCloud)
            ?: repos.pendingPlacementClaim?.loadScoreSnapshot()?.let(::toPlacementSummaryFromScoreSnapshot)

        // 严禁在云端目录模式下对全量 11 门课程逐个调用 lessonProgress()（会触发 30+ 次全课包下载！）
        val progressPairs: List<Pair<String, List<LessonProgress>>> = if (catalogBundle.discoveredCourseIds.isEmpty()) {
            courses.map { c -> c.id to homeSafeOrNull { repos.study.lessonProgress(c.id).first() }.orEmpty() }
        } else {
            val hasLocalAttempts = homeSafeOrNull { repos.study.hasAttempts().first() } == true
            if (!hasLocalAttempts) {
                emptyList()
            } else {
                val activeCandidates = listOfNotNull(
                    cloudOverview?.preferences?.pinnedCourseId,
                    inputs.settings.pinnedCourseId,
                    inputs.settings.currentCourseId,
                ).filter { it.isNotBlank() }.distinct()
                activeCandidates.map { cid ->
                    cid to homeSafeOrNull { repos.study.lessonProgress(cid).first() }.orEmpty()
                }
            }
        }
        val progressMap = progressPairs.toMap()
        val cloudCourseById = cloudOverview?.courses.orEmpty().associateBy { it.courseId }
        val localTotalCompleted = progressMap.values.sumOf { list -> list.count { it.state == LessonStatus.DONE } }
        val totalCompleted = maxOf(localTotalCompleted, cloudOverview?.totalCompletedLessons ?: 0)
        val activeCourseId = progressPairs.firstOrNull { (_, list) ->
            list.any { it.state == LessonStatus.DONE || it.state == LessonStatus.IN_PROGRESS }
        }?.first ?: cloudOverview?.courses?.firstOrNull { it.startedLessons > 0 || it.completedLessons > 0 }?.courseId

        val onboardingCompleted = inputs.settings.onboardingCompleted ||
            inputs.goal != null ||
            inputs.settings.pinnedCourseId != null ||
            inputs.settings.selfAssessedLevel != null ||
            cloudOverview?.preferences?.onboardingCompleted == true ||
            totalCompleted > 0

        val effectivePrimaryGoal = cloudOverview?.preferences?.primaryGoal?.takeIf { it.isNotBlank() }
            ?: inputs.settings.primaryGoal
        val effectiveDailyType = cloudOverview?.preferences?.dailyGoalType?.takeIf { it.isNotBlank() }
            ?: inputs.settings.dailyGoalType
        val effectiveDailyTarget = (cloudOverview?.preferences?.dailyGoalTarget ?: inputs.settings.dailyGoalTarget)
            .coerceAtLeast(1)
        val effectiveExamDate = cloudOverview?.preferences?.targetExamDate ?: inputs.settings.targetExamDate
        val daysUntilExam = resolveDaysUntilExam(cloudOverview?.daysUntilExam, effectiveExamDate, nowMs, zone)

        val effectivePinnedId = cloudOverview?.preferences?.pinnedCourseId?.takeIf { it.isNotBlank() }
            ?: inputs.settings.pinnedCourseId
        val primaryCourse = selectHomePrimaryCourse(
            courses = courses,
            tagsByCourseId = catalogBundle.tagsByCourseId,
            pinnedId = effectivePinnedId,
            activeCourseId = activeCourseId,
            currentCourseId = inputs.settings.currentCourseId,
            primaryGoal = effectivePrimaryGoal,
            goal = inputs.goal,
            onboardingCompleted = onboardingCompleted,
        )

        val cloudDoneSet = cloudOverview?.completedLessonIds.orEmpty().toSet()
        val cloudLastActiveMs = parseIsoToEpochMs(cloudOverview?.lastActiveAt)
        val hero = primaryCourse?.let { course ->
            val cloudCourse = cloudCourseById[course.id]
            buildHomePrimaryHero(
                repos = repos,
                course = course,
                isDiscoveredBackendCourse = course.id in catalogBundle.discoveredCourseIds,
                allowRemoteDetail = allowRemoteHeroDetail,
                pinned = effectivePinnedId == course.id,
                progress = progressMap[course.id].orEmpty(),
                cloudCompleted = cloudCourse?.completedLessons ?: 0,
                cloudStarted = cloudCourse?.startedLessons ?: 0,
                cloudLastLessonId = cloudCourse?.lastLessonId,
                cloudCompletedIds = cloudDoneSet,
                cloudLastActiveMs = cloudLastActiveMs,
                totalCompletedAllCourses = totalCompleted,
                goal = inputs.goal,
                nowMs = nowMs,
            )
        }

        val todayDate = localDate(nowMs, zone)
        val fromDate = todayDate.minus(6, DateTimeUnit.DAY)
        val summaries = homeSafeOrNull { repos.study.dailySummaries(fromDate.toString(), todayDate.toString()) }
        val dayMap = summaries?.days.orEmpty().associateBy { it.date }
        val todaySummary = dayMap[todayDate.toString()]
        val cloudActiveDates = cloudOverview?.activeDates7d.orEmpty().toSet()
        val footprint = (6 downTo 0).map { offset ->
            val d = todayDate.minus(offset, DateTimeUnit.DAY)
            val key = d.toString()
            val summary = dayMap[key]
            val localActive = (summary?.minutes ?: 0) > 0 || (summary?.lessons ?: 0) > 0 || (summary?.attempts ?: 0) > 0
            FootprintDayUi(
                dateKey = key,
                weekdayIndex = sundayZeroIndex(d.dayOfWeek),
                active = localActive || key in cloudActiveDates,
                isToday = offset == 0,
            )
        }
        val activeDays = footprint.count { it.active }
        val todayLessons = maxOf(todaySummary?.lessons ?: 0, cloudOverview?.todayCompletedLessons ?: 0)
        val todayMinutes = maxOf(todaySummary?.minutes ?: 0, cloudOverview?.todayStudyMinutes ?: 0)
        val hasAnyActivity = totalCompleted > 0 || activeDays > 0 || todayMinutes > 0

        val localDue = inputs.knowledge.values.count { ks ->
            val dueAt = ks.due
            !ks.familiar && (dueAt == null || dueAt <= nowMs)
        }
        val localMistakes = inputs.knowledge.values.count { ks ->
            !ks.mastered && (ks.lapses > 0 || ks.lastWrongItemId != null)
        }
        val reviewDue = cloudOverview?.reviewSummary?.dueCount ?: localDue
        val activeMistakes = cloudMistakeCount ?: cloudOverview?.activeMistakeCount ?: localMistakes
        val savedVocab = cloudVocabCount
            ?: cloudOverview?.savedVocabCount
            ?: maxOf(inputs.settings.starredVocabIds.size, inputs.knowledge.size)

        val featuredCourse = primaryCourse ?: courses.firstOrNull()
        val featuredProgress = featuredCourse?.let { progressMap[it.id].orEmpty() }.orEmpty()
        val featuredDone = maxOf(
            featuredProgress.count { it.state == LessonStatus.DONE },
            featuredCourse?.let { cloudCourseById[it.id]?.completedLessons } ?: 0,
        )
        val featuredTotal = featuredCourse?.lessonCount?.takeIf { it > 0 } ?: hero?.totalLessons ?: 1

        val mockPaper = papers.firstOrNull { it.kind == "mock" } ?: papers.firstOrNull()
        val featuredExam = examSnap.featuredOnlineExam ?: mockPaper?.let(::toFeaturedExam)
        val secondaryCourse = courses.firstOrNull { it.id != featuredCourse?.id }
        val hasExamResult = examSnap.latestExam != null || papers.any { it.lastResult != null }

        return LearnerHomeUiState(
            loaded = true,
            greetingKey = greeting,
            userName = userName,
            signedIn = signedIn,
            onboardingCompleted = onboardingCompleted,
            activeExam = activeExam,
            latestOnlineExam = examSnap.latestExam,
            cmsNotices = cmsNotices,
            hero = hero,
            reviewDueCount = reviewDue,
            activeMistakeCount = activeMistakes,
            savedVocabCount = savedVocab,
            placement = placement,
            featuredCourse = featuredCourse,
            featuredCourseSummary = featuredCourse?.let { catalogBundle.summaryByCourseId[it.id] },
            featuredCourseCompleted = featuredDone,
            featuredCourseTotal = featuredTotal,
            featuredExam = featuredExam,
            featuredExamCoverUrl = discovery.spotlightExamCoverUrl,
            discoveryFeed = discovery.feedItems,
            secondaryCourse = secondaryCourse,
            hasAnyActivity = hasAnyActivity,
            todayLessons = todayLessons,
            dailyGoalType = effectiveDailyType,
            dailyGoalTarget = effectiveDailyTarget,
            todayMinutes = todayMinutes,
            primaryGoal = effectivePrimaryGoal,
            daysUntilExam = daysUntilExam,
            totalCompletedLessons = totalCompleted,
            activeDaysCount = activeDays,
            footprint = footprint,
            step1Done = onboardingCompleted,
            step2Done = totalCompleted > 0,
            step3Done = hasExamResult,
            explainFollowUi = inputs.settings.explainFollowUi,
            explainLang = inputs.settings.explainLang,
        )
    }

    private data class HomeRemoteBatch(
        val catalog: HomeCatalogBundle?,
        val cloudOverview: CloudLearningOverviewDto?,
        val cloudVocabCount: Int? = null,
        val cloudMistakeCount: Int? = null,
        val cmsNotices: List<CmsPlacement>,
        val examSnap: HomeOnlineExamSnapshot,
        val discovery: HomeDiscoverySnapshot = HomeDiscoverySnapshot(),
    )

    private data class HomeInputs(
        val goal: Goal?,
        val settings: UserSettings,
        val session: Session?,
        val knowledge: Map<String, KnowledgeState>,
    )
}
