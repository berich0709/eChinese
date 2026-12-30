package com.echinese.shell

import com.echinese.core.data.ai.CloudLearningAiApi
import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.cms.CmsApi
import com.echinese.core.data.cms.CmsSlots
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.discovery.DiscoveryApi
import com.echinese.core.data.discovery.DiscoverySurfaces
import com.echinese.core.data.learning.CloudDailyGoalType
import com.echinese.core.data.learning.CloudLearnerGoal
import com.echinese.core.data.learning.CloudLearningApi
import com.echinese.core.data.learning.CloudLearningPreferencesDto
import com.echinese.core.data.learning.CloudReviewSync
import com.echinese.core.data.learning.DbCloudReviewKvStore
import com.echinese.core.data.learning.MemoryCloudReviewKvStore
import com.echinese.core.data.learning.UpdateCloudPreferencesRequestDto
import com.echinese.core.data.net.ApiAuth
import com.echinese.core.data.net.createCloudLearningAiApi
import com.echinese.core.data.net.createCloudLearningApi
import com.echinese.core.data.net.createCloudPlacementApi
import com.echinese.core.data.net.createCmsApi
import com.echinese.core.data.net.createDiscoveryApi
import com.echinese.core.data.net.createLearningPathsApi
import com.echinese.core.data.paths.LearningPathsApi
import com.echinese.core.data.placement.CloudPlacementApi
import com.echinese.core.data.placement.PendingPlacementClaimStore
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * REQ-021 ~ REQ-024 后端云端服务协调器：负责创建、生命周期回填与双向偏好静默同步。
 */
internal class AppGraphCloudBridge(
    apiConfig: ApiConfig,
    db: EchineseDb?,
    private val account: AccountRepository,
    localOwner: () -> String,
    clock: Clock,
    private val ioDispatcher: CoroutineDispatcher,
    cloudLearningOverride: CloudLearningApi? = null,
) {
    val cms: CmsApi? = if (apiConfig.enabled) createCmsApi(apiConfig) { account.session.value } else null
    val discovery: DiscoveryApi? = if (apiConfig.enabled) {
        createDiscoveryApi(apiConfig) { account.session.value }
    } else {
        null
    }
    val learningPaths: LearningPathsApi? = if (apiConfig.enabled) {
        createLearningPathsApi(apiConfig) { account.session.value }
    } else {
        null
    }
    val cloudLearning: CloudLearningApi? = cloudLearningOverride ?: if (apiConfig.enabled) {
        createCloudLearningApi(apiConfig) { account.session.value }
    } else {
        null
    }
    val cloudReviewSync: CloudReviewSync? = cloudLearning?.let { api ->
        val kv = db?.let(::DbCloudReviewKvStore) ?: MemoryCloudReviewKvStore()
        CloudReviewSync(api = api, kv = kv, owner = localOwner, clock = clock)
    }
    val cloudPlacement: CloudPlacementApi? = if (apiConfig.enabled) createCloudPlacementApi(apiConfig) else null
    val pendingPlacementClaim: PendingPlacementClaimStore? = cloudPlacement?.let { api ->
        PendingPlacementClaimStore(db = db, api = api)
    }
    val cloudLearningAi: CloudLearningAiApi? = if (apiConfig.enabled) createCloudLearningAiApi(apiConfig) else null

    private val hydratedSnapshot = MutableStateFlow<Pair<String, LocalPrefSnapshot>?>(null)
    private val promptedOnboardingUsers = mutableSetOf<String>()
    private val _needsOnboardingUserId = MutableStateFlow<String?>(null)
    val needsOnboardingUserId: StateFlow<String?> = _needsOnboardingUserId.asStateFlow()
    private val _cloudReviewDueCount = MutableStateFlow<Int?>(null)
    val cloudReviewDueCount: StateFlow<Int?> = _cloudReviewDueCount.asStateFlow()

    fun consumeOnboardingPrompt(userId: String) {
        promptedOnboardingUsers += userId
        if (_needsOnboardingUserId.value == userId) {
            _needsOnboardingUserId.value = null
        }
    }

    /** 启动登录后自动认领游客摸底成绩、离线 FSRS 复习队列补发、云端偏好安全回填与本地修改静默上云。 */
    fun start(scope: CoroutineScope, study: StudyRepository, settings: SettingsRepository) {
        // 启动 900ms 后（避开首页首波并发）在后台静默预热课程广场与考试页的公开读接口到 60s 内存缓存，
        // 切换至第 2 / 3 Tab 时直接命中内存，实现 0ms 秒开。
        if (cms != null || discovery != null || learningPaths != null) {
            scope.launch(ioDispatcher) {
                delay(900L)
                val cur = settings.settings.value
                val lang = cur.uiLang
                val goal = cur.primaryGoal
                launch { runCloudQuietly { cms?.placements(slot = CmsSlots.COURSES_HERO, locale = lang, limit = 1) } }
                launch { runCloudQuietly { cms?.placements(slot = CmsSlots.EXAMS_HERO, locale = lang, limit = 3) } }
                launch { runCloudQuietly { learningPaths?.publicPaths() } }
                launch { runCloudQuietly { discovery?.surface(DiscoverySurfaces.COURSE_CATALOG, lang, goal) } }
                launch { runCloudQuietly { discovery?.surface(DiscoverySurfaces.EXAM_CENTER, lang, goal) } }
            }
        }
        if (cloudLearning == null && pendingPlacementClaim == null) return
        scope.launch {
            account.session
                .distinctUntilChanged { a, b ->
                    a?.userId == b?.userId && a?.guest == b?.guest && ApiAuth.bearerToken(a) == ApiAuth.bearerToken(b)
                }
                .collect { session ->
                    if (session == null || session.guest || ApiAuth.bearerToken(session) == null) {
                        _needsOnboardingUserId.value = null
                        _cloudReviewDueCount.value = null
                        return@collect
                    }
                    runCloudQuietly {
                        withContext(ioDispatcher) { pendingPlacementClaim?.claimPendingIfAny(session) }
                    }
                    runCloudQuietly {
                        withContext(ioDispatcher) { cloudReviewSync?.flush() }
                    }
                    val api = cloudLearning ?: return@collect
                    runCloudQuietly {
                        val overview = withContext(ioDispatcher) { api.overview() } ?: return@runCloudQuietly
                        _cloudReviewDueCount.value = overview.reviewSummary?.dueCount
                        hydrateLocalFromCloud(session.userId, overview.preferences, study, settings)
                        val isUnfinishedNewcomer = !overview.preferences.onboardingCompleted &&
                            overview.totalCompletedLessons == 0 &&
                            overview.courses.isEmpty()
                        if (isUnfinishedNewcomer && session.userId !in promptedOnboardingUsers) {
                            _needsOnboardingUserId.value = session.userId
                        } else if (_needsOnboardingUserId.value == session.userId) {
                            _needsOnboardingUserId.value = null
                        }
                    }
                }
        }
        val learningApi = cloudLearning ?: return
        scope.launch {
            var lastByUser: Pair<String, LocalPrefSnapshot>? = null
            combine(account.session, study.goal(), settings.settings) { session, goal, userSettings ->
                val authed = session?.takeIf { !it.guest && ApiAuth.bearerToken(it) != null }
                val snap = authed?.let { snapshotOf(goal, userSettings) }
                authed?.userId to snap
            }.distinctUntilChanged().collect { (userId, current) ->
                if (userId == null || current == null) {
                    if (userId == null) lastByUser = null
                    return@collect
                }
                val previous = lastByUser
                lastByUser = userId to current
                val hydrated = hydratedSnapshot.value
                if (hydrated != null && hydrated.first == userId && hydrated.second == current) {
                    hydratedSnapshot.value = null
                    return@collect
                }
                if (previous != null && previous.first == userId && previous.second != current) {
                    val request = current.toUpdateRequest(previous.second)
                    runCloudQuietly { withContext(ioDispatcher) { learningApi.updatePreferences(request) } }
                }
            }
        }
    }

    /** App 回到前台时尝试补发本机暂存的云端复习记录。 */
    fun onForeground(scope: CoroutineScope) {
        val sync = cloudReviewSync ?: return
        val session = account.session.value
        if (session == null || session.guest || ApiAuth.bearerToken(session) == null) return
        scope.launch {
            runCloudQuietly { withContext(ioDispatcher) { sync.flush() } }
        }
    }

    fun close() {
        cms?.close()
        discovery?.close()
        learningPaths?.close()
        cloudLearning?.close()
        cloudPlacement?.close()
        cloudLearningAi?.close()
    }

    private suspend fun hydrateLocalFromCloud(
        userId: String,
        cloud: CloudLearningPreferencesDto,
        study: StudyRepository,
        settings: SettingsRepository,
    ) {
        var resolvedGoal = study.goal().value
        if (resolvedGoal == null && (cloud.onboardingCompleted || cloud.primaryGoal != null || cloud.selfAssessedLevel != null)) {
            val hskLevel = when (cloud.selfAssessedLevel) {
                "intermediate" -> 3
                "beginner" -> 2
                else -> 1
            }
            val purpose = when (cloud.primaryGoal) {
                CloudLearnerGoal.WORKPLACE -> Purpose.WORK
                CloudLearnerGoal.EXAM -> Purpose.EXAM
                else -> Purpose.DAILY
            }
            val backfilled = Goal(level = hskLevel, dailyMinutes = 15, purposes = listOf(purpose))
            runCatching { study.setGoal(backfilled) }
            resolvedGoal = backfilled
        }
        settings.update { cur ->
            val nextGoal = cloud.primaryGoal?.takeIf { it in VALID_GOALS } ?: cur.primaryGoal
            val nextDailyType = cloud.dailyGoalType.takeIf {
                it == CloudDailyGoalType.LESSONS || it == CloudDailyGoalType.MINUTES
            } ?: cur.dailyGoalType
            val nextDailyTarget = cloud.dailyGoalTarget.takeIf { it in MIN_DAILY_TARGET..MAX_DAILY_TARGET } ?: cur.dailyGoalTarget
            val nextPinned = cloud.pinnedCourseId?.trim()?.takeIf { it.isNotEmpty() } ?: cur.pinnedCourseId
            val nextLevel = cur.selfAssessedLevel ?: cloud.selfAssessedLevel?.trim()?.takeIf { it.isNotEmpty() }
            val remoteSkin = cloud.themeId?.let(Skins::normalizeSkinId)
            val nextSkin = if (cur.skinId == "porcelain" && remoteSkin != null) remoteSkin else cur.skinId
            val nextDark = if (cur.darkMode == Skins.DARK_MODE_SYSTEM && cloud.colorMode in VALID_COLOR_MODES) {
                cloud.colorMode!!
            } else {
                cur.darkMode
            }
            val nextExamDate = cloud.targetExamDate?.trim()?.takeIf { ISO_DATE_REGEX.matches(it) } ?: cur.targetExamDate
            val remoteStars = cloud.starredEntryIds.orEmpty().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            val nextStars = cur.starredVocabIds + remoteStars
            val nextReadAt = cur.notificationsReadAt ?: cloud.notificationsReadAt?.trim()?.takeIf { it.isNotEmpty() }
            val nextOnboarded = cur.onboardingCompleted || cloud.onboardingCompleted
            val next = cur.copy(
                primaryGoal = nextGoal,
                dailyGoalType = nextDailyType,
                dailyGoalTarget = nextDailyTarget,
                pinnedCourseId = nextPinned,
                selfAssessedLevel = nextLevel,
                skinId = nextSkin,
                darkMode = nextDark,
                targetExamDate = nextExamDate,
                starredVocabIds = nextStars,
                notificationsReadAt = nextReadAt,
                onboardingCompleted = nextOnboarded,
            )
            if (next != cur) {
                hydratedSnapshot.value = userId to snapshotOf(resolvedGoal, next)
            }
            next
        }
    }

    private suspend inline fun runCloudQuietly(block: () -> Unit) {
        try {
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // 后台静默同步：网络异常不影响前台交互。
        }
    }

    private fun snapshotOf(goal: Goal?, s: UserSettings): LocalPrefSnapshot {
        val primary = s.primaryGoal.takeIf { it in VALID_GOALS } ?: goal?.let {
            when (Purpose.normalize(Purpose.primary(it.purposes))) {
                Purpose.WORK -> CloudLearnerGoal.WORKPLACE
                Purpose.DAILY -> CloudLearnerGoal.SELF
                else -> CloudLearnerGoal.EXAM
            }
        } ?: CloudLearnerGoal.SELF
        val dailyType = s.dailyGoalType.takeIf {
            it == CloudDailyGoalType.LESSONS || it == CloudDailyGoalType.MINUTES
        } ?: CloudDailyGoalType.LESSONS
        val dailyTarget = s.dailyGoalTarget.coerceIn(MIN_DAILY_TARGET, MAX_DAILY_TARGET)
        val pinned = s.pinnedCourseId?.trim()?.takeIf { it.length in 1..MAX_COURSE_ID_LEN }
        val level = s.selfAssessedLevel?.trim()?.takeIf { it.isNotEmpty() }
        val expLocale = if (s.explainFollowUi) {
            null
        } else {
            s.explainLang.trim().takeIf { it.length in MIN_LOCALE_LEN..MAX_LOCALE_LEN }
        }
        val theme = Skins.normalizeSkinId(s.skinId) ?: "porcelain"
        val colorMode = s.darkMode.takeIf { it in VALID_COLOR_MODES } ?: Skins.DARK_MODE_SYSTEM
        val examDate = s.targetExamDate?.trim()?.takeIf { ISO_DATE_REGEX.matches(it) }
        val stars = s.starredVocabIds.map { it.trim() }.filter { it.isNotEmpty() }.sorted()
        val readAt = s.notificationsReadAt?.trim()?.takeIf { it.isNotEmpty() }

        return LocalPrefSnapshot(
            primaryGoal = primary,
            pinnedCourseId = pinned,
            selfAssessedLevel = level,
            dailyGoalType = dailyType,
            dailyGoalTarget = dailyTarget,
            explainFollowUi = s.explainFollowUi,
            explanationLocale = expLocale,
            showTranslationByDefault = s.alwaysShowTranslation,
            themeId = theme,
            colorMode = colorMode,
            targetExamDate = examDate,
            starredEntryIds = stars,
            notificationsReadAt = readAt,
            onboardingCompleted = s.onboardingCompleted,
        )
    }

    private data class LocalPrefSnapshot(
        val primaryGoal: String,
        val pinnedCourseId: String?,
        val selfAssessedLevel: String?,
        val dailyGoalType: String,
        val dailyGoalTarget: Int,
        val explainFollowUi: Boolean,
        val explanationLocale: String?,
        val showTranslationByDefault: Boolean,
        val themeId: String,
        val colorMode: String,
        val targetExamDate: String?,
        val starredEntryIds: List<String>,
        val notificationsReadAt: String?,
        val onboardingCompleted: Boolean,
    ) {
        fun toUpdateRequest(prev: LocalPrefSnapshot): UpdateCloudPreferencesRequestDto =
            UpdateCloudPreferencesRequestDto(
                primaryGoal = primaryGoal,
                pinnedCourseId = pinnedCourseId,
                selfAssessedLevel = selfAssessedLevel,
                dailyGoalType = dailyGoalType,
                dailyGoalTarget = dailyGoalTarget,
                explanationLocale = explanationLocale,
                showTranslationByDefault = showTranslationByDefault,
                onboardingCompleted = if (onboardingCompleted && !prev.onboardingCompleted) true else null,
                themeId = themeId,
                colorMode = colorMode,
                targetExamDate = targetExamDate,
                starredEntryIds = starredEntryIds,
                notificationsReadAt = notificationsReadAt,
                clearPinnedCourseId = pinnedCourseId == null && prev.pinnedCourseId != null,
                clearExplanationLocale = explainFollowUi,
                clearTargetExamDate = targetExamDate == null && prev.targetExamDate != null,
            )
    }

    private companion object {
        const val MIN_DAILY_TARGET = 1
        const val MAX_DAILY_TARGET = 120
        const val MIN_LOCALE_LEN = 2
        const val MAX_LOCALE_LEN = 35
        const val MAX_COURSE_ID_LEN = 64
        val VALID_GOALS = setOf(
            CloudLearnerGoal.TEXTBOOK,
            CloudLearnerGoal.WORKPLACE,
            CloudLearnerGoal.SELF,
            CloudLearnerGoal.EXAM,
        )
        val VALID_COLOR_MODES = setOf(Skins.DARK_MODE_LIGHT, Skins.DARK_MODE_DARK, Skins.DARK_MODE_SYSTEM)
        val ISO_DATE_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")
    }
}
