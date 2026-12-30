package com.echinese.feature.profile.learnerme

import androidx.compose.ui.graphics.Color
import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.learning.CloudLearningOverviewDto
import com.echinese.core.designsystem.i18n.localDate
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.account.Session
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.study.Purpose
import com.echinese.core.platform.api.Clock
import com.echinese.core.platform.api.MediaCache
import com.echinese.core.platform.api.NoopMediaCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus

internal data class SkinOptionUi(
    val id: String,
    val customName: String?,
    val dotColor: Color,
)

internal data class CachedPackUi(
    val courseId: String,
    val title: LocalizedText,
    val estimatedMb: Int,
)

internal data class UiLangOption(
    val code: LangCode,
    val customLabel: String?,
)

internal data class LearnerMeUiState(
    val loaded: Boolean = false,
    val signedIn: Boolean = false,
    val displayName: String = "",
    val email: String = "",
    val emailVerified: Boolean = true,
    val avatarUrl: String? = null,
    val avatarInitial: String = "",
    val completedLessons: Int = 0,
    val activeDays7d: Int = 0,
    val todayMinutes: Int = 0,
    val primaryGoal: String = "self",
    val selfAssessedLevel: String? = null,
    val dailyGoalType: String = "lessons",
    val dailyGoalTarget: Int = 1,
    val uiLang: LangCode = "id",
    val uiLangOptions: List<UiLangOption> = emptyList(),
    val explainFollowUi: Boolean = false,
    val explainLang: LangCode = "id",
    val alwaysShowTranslation: Boolean = false,
    val soundOn: Boolean = true,
    val activeSkinId: String = "porcelain",
    val darkMode: Boolean = false,
    val darkModeRaw: String = Skins.DARK_MODE_SYSTEM,
    val skins: List<SkinOptionUi> = emptyList(),
    val cachedPacks: List<CachedPackUi> = emptyList(),
    val totalCachedMb: Int = 0,
    val vocabCount: Int = 0,
    val mistakesCount: Int = 0,
    val unreadNotifs: Int = 0,
)

internal class LearnerMeModel(
    private val repos: Repositories,
    private val clock: Clock,
    private val media: MediaCache = NoopMediaCache,
) {
    private val lastState = MutableStateFlow(LearnerMeUiState())
    val last: LearnerMeUiState get() = lastState.value

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<LearnerMeUiState> = flow {
        if (lastState.value.loaded) emit(lastState.value)
        combine(
            repos.account.session,
            repos.settings.settings,
            repos.config.config,
        ) { session, settings, config ->
            Triple(session, settings, config)
        }.flatMapLatest { (session, settings, config) ->
            buildStateFlow(session, settings, config)
        }.collect { next ->
            lastState.value = next
            emit(next)
        }
    }.distinctUntilChanged()

    private fun buildStateFlow(
        session: Session?,
        settings: UserSettings,
        config: AppConfig,
    ): Flow<LearnerMeUiState> = flow {
        val signedIn = session != null && !session.guest
        // 阶段 1：零网络等待立刻渲染个人资料、设置项、主题与本地资产，消除切换 Tab 空白闪烁
        emit(composeState(session, settings, config, cloudOverview = null, cloudVocabCount = null, cloudMistakesCount = null))
        if (!signedIn) return@flow
        val (cloudOverview, cloudVocabCount, cloudMistakesCount) = coroutineScope {
            val ov = async { safeOrNull { repos.cloudLearning?.overview() } }
            val voc = async { safeOrNull { repos.cloudLearning?.savedVocab(limit = 1)?.totalCount } }
            val mis = async { safeOrNull { repos.cloudLearning?.mistakes(status = "active", limit = 50)?.items?.size } }
            Triple(ov.await(), voc.await(), mis.await())
        }
        emit(composeState(session, settings, config, cloudOverview, cloudVocabCount, cloudMistakesCount))
    }

    private suspend fun composeState(
        session: Session?,
        settings: UserSettings,
        config: AppConfig,
        cloudOverview: CloudLearningOverviewDto?,
        cloudVocabCount: Int?,
        cloudMistakesCount: Int?,
    ): LearnerMeUiState {
        val signedIn = session != null && !session.guest
        val name = session?.displayName?.trim().orEmpty()
        val email = session?.email?.trim().orEmpty()
        val initial = (name.firstOrNull() ?: email.firstOrNull())
            ?.uppercaseChar()
            ?.toString()
            .orEmpty()

        val courses = safeOrNull { repos.courses.courses() }.orEmpty()
        val hasLocalAttempts = safeOrNull { repos.study.hasAttempts().firstOrNull() } == true
        val localCompletedCount = if (!hasLocalAttempts) {
            0
        } else {
            val targetIds = if (repos.catalog == null) {
                courses.map { it.id }
            } else {
                buildSet {
                    settings.pinnedCourseId?.takeIf { it.isNotBlank() }?.let(::add)
                    settings.currentCourseId?.takeIf { it.isNotBlank() }?.let(::add)
                    cloudOverview?.courses.orEmpty().forEach { c ->
                        if (c.startedLessons > 0 || c.completedLessons > 0) add(c.courseId)
                    }
                }.toList()
            }
            targetIds.sumOf { cid ->
                val progress = safeOrNull { repos.study.lessonProgress(cid).firstOrNull() }.orEmpty()
                progress.count { it.state == LessonStatus.DONE }
            }
        }
        val completedCount = maxOf(localCompletedCount, cloudOverview?.totalCompletedLessons ?: 0)

        val zone = TimeZone.currentSystemDefault()
        val today = localDate(clock.nowMs(), zone)
        val from7d = today.minus(6, DateTimeUnit.DAY)
        val summaries = safeOrNull { repos.study.dailySummaries(from7d.toString(), today.toString()) }
        val localActiveDates = summaries?.days
            ?.filter { it.minutes > 0 || it.lessons > 0 || it.attempts > 0 }
            ?.map { it.date }
            .orEmpty()
            .toSet()
        val active7d = (localActiveDates + cloudOverview?.activeDates7d.orEmpty()).size
        val localTodayMin = summaries?.days?.firstOrNull { it.date == today.toString() }?.minutes ?: 0
        val todayMin = maxOf(localTodayMin, cloudOverview?.todayStudyMinutes ?: 0)

        val skinList = Skins.available(config).map { (id, customName) ->
            val dot = Skins.resolve(id, config.skinThemes, darkMode = Skins.DARK_MODE_LIGHT).colors.brand
            SkinOptionUi(id = id, customName = customName, dotColor = dot)
        }
        val normalizedSkin = Skins.normalizeSkinId(settings.skinId) ?: "porcelain"
        val isDark = settings.darkMode == Skins.DARK_MODE_DARK
        val states = safeOrNull { repos.study.knowledgeStates().firstOrNull() }.orEmpty()
        val vocabTotal = cloudVocabCount
            ?: cloudOverview?.savedVocabCount
            ?: maxOf(states.size, settings.starredVocabIds.size)
        val localMistakes = states.values.count { !it.mastered && (it.lapses > 0 || it.lastWrongItemId != null) }
        val mistakesTotal = cloudMistakesCount
            ?: cloudOverview?.activeMistakeCount
            ?: localMistakes
        val unreadCount = if (settings.notificationsReadAt != null) {
            0
        } else {
            (3 - settings.readNotificationIds.size).coerceAtLeast(0)
        }

        val uiLangOptions = config.uiLangs.distinct().map { code ->
            UiLangOption(code = code, customLabel = config.langNames[code])
        }

        val courseById = courses.associateBy { it.id }
        val packs = settings.downloadedCourseIds.map { cid ->
            val course = courseById[cid]
            val mb = ((course?.lessonCount?.coerceAtLeast(4) ?: 6) * (if (settings.downloadIncludeVideos) 8 else 2))
            CachedPackUi(
                courseId = cid,
                title = course?.title ?: LocalizedText.of("id" to cid, "en" to cid, "zh" to cid),
                estimatedMb = mb,
            )
        }

        return LearnerMeUiState(
            loaded = true,
            signedIn = signedIn,
            displayName = name.ifBlank { email },
            email = email,
            emailVerified = session?.emailVerified != false,
            avatarUrl = session?.avatarUrl,
            avatarInitial = initial,
            completedLessons = completedCount,
            activeDays7d = active7d,
            todayMinutes = todayMin,
            primaryGoal = settings.primaryGoal.ifBlank { "self" },
            selfAssessedLevel = settings.selfAssessedLevel,
            dailyGoalType = settings.dailyGoalType.ifBlank { "lessons" },
            dailyGoalTarget = settings.dailyGoalTarget.coerceAtLeast(1),
            uiLang = settings.uiLang,
            uiLangOptions = uiLangOptions,
            explainFollowUi = settings.explainFollowUi,
            explainLang = if (settings.explainFollowUi) settings.uiLang else settings.explainLang,
            alwaysShowTranslation = settings.alwaysShowTranslation,
            soundOn = settings.soundOn,
            activeSkinId = normalizedSkin,
            darkMode = isDark,
            darkModeRaw = settings.darkMode,
            skins = skinList,
            cachedPacks = packs,
            totalCachedMb = packs.sumOf { it.estimatedMb },
            vocabCount = vocabTotal,
            mistakesCount = mistakesTotal,
            unreadNotifs = unreadCount,
        )
    }

    suspend fun setPrimaryGoal(goal: String) {
        repos.settings.update { it.copy(primaryGoal = goal) }
        val purpose = when (goal) {
            "workplace" -> Purpose.WORK
            "exam" -> Purpose.EXAM
            else -> Purpose.DAILY
        }
        val current = repos.study.goal().value
        val nextGoal = (current ?: Goal(level = 1, dailyMinutes = 15)).copy(purposes = listOf(purpose))
        safeOrNull { repos.study.setGoal(nextGoal) }
    }

    suspend fun setSelfLevel(level: String) {
        repos.settings.update { it.copy(selfAssessedLevel = level) }
    }

    suspend fun setDailyGoal(type: String, target: Int) {
        repos.settings.update { it.copy(dailyGoalType = type, dailyGoalTarget = target) }
        val minutes = if (type == "minutes") target else (target * 10)
        val current = repos.study.goal().value
        if (current != null) {
            safeOrNull { repos.study.setGoal(current.copy(dailyMinutes = minutes)) }
        }
    }

    suspend fun setUiLanguage(code: LangCode) {
        repos.settings.update { cur ->
            if (cur.explainFollowUi) cur.copy(uiLang = code, explainLang = code) else cur.copy(uiLang = code)
        }
    }

    suspend fun setExplainLanguage(code: LangCode?) {
        repos.settings.update { cur ->
            if (code == null) {
                cur.copy(explainFollowUi = true, explainLang = cur.uiLang)
            } else {
                cur.copy(explainFollowUi = false, explainLang = code)
            }
        }
    }

    suspend fun setAlwaysShowTranslation(enabled: Boolean) {
        repos.settings.update { it.copy(alwaysShowTranslation = enabled) }
    }

    suspend fun setSoundOn(enabled: Boolean) {
        repos.settings.update { it.copy(soundOn = enabled) }
    }

    suspend fun selectSkin(skinId: String) {
        repos.settings.update { it.copy(skinId = skinId) }
    }

    suspend fun setDarkModeValue(mode: String) {
        repos.settings.update { it.copy(darkMode = mode) }
    }

    suspend fun removeOfflineCourse(courseId: String) {
        repos.settings.update { it.copy(downloadedCourseIds = it.downloadedCourseIds - courseId) }
    }

    suspend fun clearAllOfflineCourses() {
        repos.settings.update { it.copy(downloadedCourseIds = emptySet()) }
        safeOrNull { media.clear() }
    }

    suspend fun signOut(authApi: AuthApi? = null) {
        val current = repos.account.session.value
        if (authApi != null && current != null && !current.guest) {
            safeOrNull { authApi.signOut(current) }
        }
        safeOrNull { repos.account.signOut() }
    }
}

private suspend fun <T> safeOrNull(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
