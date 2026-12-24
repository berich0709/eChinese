package com.echinese.feature.profile.me

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.data.learning.CloudDailyGoalType
import com.echinese.core.data.learning.CloudLearnerGoal
import com.echinese.core.data.learning.CloudLearningApi
import com.echinese.core.data.learning.CloudLearningOverviewDto
import com.echinese.core.data.learning.CloudLearningPreferencesDto
import com.echinese.core.data.learning.UpdateCloudPreferencesRequestDto
import com.echinese.core.designsystem.i18n.localDate
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.account.Session
import com.echinese.core.model.config.SupportContact
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.study.DaySummary
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.syllabus.LevelProfiles
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus

/*
 * 「我的」Tab 的状态与计算（产品设计 v1，docs/sop/19 第 07 节 + REQ-022 云端概览与偏好同步）。
 *
 * 数据：repos 的 goal / dailySummaries / knowledgeStates / scoreEstimate / courses；昵称来自
 * AccountRepository，当前课程来自 SettingsRepository，联系渠道来自 AppConfig。
 * 已登录非游客且注入 [CloudLearningApi] 时，融合云端 7 日足迹与今日分钟数；404/离线保留本地数据。
 */

/** 「我的」页的不可变状态；[loaded] 为 false 时不渲染卡片，避免闪假数据。 */
internal data class MeUiState(
    val loaded: Boolean = false,
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val avatarUrl: String? = null,
    val emailVerified: Boolean? = null,
    val phoneNumber: String? = null,
    val hasPassword: Boolean? = null,
    val guest: Boolean = true,
    val goal: Goal? = null,
    /** 头部的「相当于 HSK x」；0 表示没有可显示的水平（不渲染）。 */
    val equivalentLevel: Int = 0,
    /** 当前级别考纲里已掌握的考点比例（0–100）；考纲还没加载或为空时为 null（只显示等级）。 */
    val levelPercent: Int? = null,
    /** 这一级能做什么（LevelProfiles 的 canDo）；没有这一级时为空。 */
    val canDo: LocalizedText = LocalizedText.Empty,
    val courseId: String = "",
    val courseTitle: LocalizedText = LocalizedText.Empty,
    /** 考试日期换算成时间戳，交给 Designs 的 formatDate 显示。 */
    val examMs: Long? = null,
    /** 本周（YYYY-Www）；周报入口用。 */
    val week: String = "",
    val weekNumber: Int? = null,
    /** 最近 14 天（含今天）的学习足迹，按日期从早到晚。 */
    val calendar: List<FootprintDay> = emptyList(),
    val streakDays: Int = 0,
    val weekMinutes: Int = 0,
    val todayMinutes: Int = 0,
    val wordsLearned: Int = 0,
    /** 联系老师渠道；都为空时整行不出现。 */
    val support: SupportContact = SupportContact(),
)

/**
 * 把 repos 记录、账号与设置拼成 [MeUiState]。
 *
 * 目标 / 登录状态 / 设置 / 掌握度 / 服务端配置任一变化都重新计算（日期、足迹与汇总都在这里算好）；
 * 任何一次辅助请求失败都按空数据降级，不阻塞整页。
 */
internal class MeModel(
    private val repos: Repositories,
    private val account: AccountRepository,
    private val settings: SettingsRepository,
    private val config: ConfigRepository,
    private val clock: Clock,
    private val zone: TimeZone = TimeZone.currentSystemDefault(),
    private val cloudLearning: CloudLearningApi? = null,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<MeUiState> = combine(
        repos.study.goal(),
        account.session,
        settings.settings,
        repos.study.knowledgeStates(),
        config.config,
    ) { goal, session, prefs, states, appConfig ->
        MeInput(
            goal = goal,
            userId = session?.userId.orEmpty(),
            displayName = session?.displayName.orEmpty(),
            email = session?.email.orEmpty(),
            avatarUrl = session?.avatarUrl,
            emailVerified = session?.emailVerified,
            phoneNumber = session?.phoneNumber,
            hasPassword = session?.hasPassword,
            guest = session == null || session.guest,
            currentCourseId = prefs.currentCourseId,
            states = states,
            support = appConfig.support,
        )
    }.mapLatest { input -> load(input) }.distinctUntilChanged()

    private suspend fun load(input: MeInput): MeUiState {
        val nowMs = clock.nowMs()
        val today = localDate(nowMs, zone)
        val weekStart = weekStartDate(today)
        val summaries = orNull { repos.study.dailySummaries(footprintStart(today).toString(), today.toString()) }
            ?: DailySummaries()
        val overview = if (!input.guest && cloudLearning != null) {
            orNull { cloudLearning.overview() }
        } else {
            null
        }
        val mergedDays = if (overview != null) {
            mergeCloudFootprintDays(summaries.days, overview, today)
        } else {
            summaries.days
        }
        val calendar = footprintDays(
            days = mergedDays,
            today = today,
            goalMinutes = input.goal?.dailyMinutes ?: DEFAULT_DAILY_MINUTES,
        )
        val plan = orNull { repos.study.weeklyPlan() }
        val estimate = orNull { repos.study.scoreEstimate().first() }
        val level = equivalentLevel(input.goal, estimate)
        // 「本级完成 y%」：当前级别考纲里已掌握的考点占全部学习考点的比例。
        val points = if (level > 0) {
            orNull { repos.syllabus.points(level, null).first() }.orEmpty()
        } else {
            emptyList()
        }
        val courses = orNull { repos.courses.courses() }.orEmpty()
        val course = pickCourse(courses, input.currentCourseId, input.goal)
        val streakDays = maxOf(summaries.streakDays, overview?.reviewSummary?.dailyStreak ?: 0)
        return MeUiState(
            loaded = true,
            userId = input.userId,
            displayName = input.displayName,
            email = input.email,
            avatarUrl = input.avatarUrl,
            emailVerified = input.emailVerified,
            phoneNumber = input.phoneNumber,
            hasPassword = input.hasPassword,
            guest = input.guest,
            goal = input.goal,
            equivalentLevel = level,
            levelPercent = levelCompletionPercent(points, input.states),
            canDo = LevelProfiles.of(level)?.canDo ?: LocalizedText.Empty,
            courseId = course?.id.orEmpty(),
            courseTitle = course?.title ?: LocalizedText.Empty,
            examMs = examDateMs(input.goal?.examDate, zone),
            week = plan?.week.orEmpty(),
            weekNumber = weekNumber(plan?.week.orEmpty()),
            streakDays = streakDays,
            weekMinutes = weekMinutes(calendar, weekStart),
            todayMinutes = calendar.lastOrNull()?.minutes ?: 0,
            wordsLearned = wordsLearned(input.states),
            calendar = calendar,
            support = input.support,
        )
    }

    /** 「学习目的」面板保存：只改 purposes，等级 / 日期 / 分钟保持不变；同时静默同步到云端偏好。 */
    suspend fun savePurposes(purposes: List<String>) {
        savePurposeSelection(repos.study, purposes)
        syncPreferencesToCloud(
            cloudLearning = cloudLearning,
            session = account.session.value,
            goal = repos.study.goal().value,
            explainLang = settings.settings.value.explainLang,
            pinnedCourseId = settings.settings.value.currentCourseId,
        )
    }

    private data class MeInput(
        val goal: Goal?,
        val userId: String,
        val displayName: String,
        val email: String,
        val avatarUrl: String?,
        val emailVerified: Boolean?,
        val phoneNumber: String?,
        val hasPassword: Boolean?,
        val guest: Boolean,
        val currentCourseId: String?,
        val states: Map<String, KnowledgeState>,
        val support: SupportContact,
    )

    /** 辅助请求失败按空数据降级；协程取消照常抛出，不吞掉。 */
    private suspend fun <T> orNull(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

/** 将云端 7 日活跃足迹与今日分钟融合进本地每日统计，离线或无云端数据时原样保留本地值。 */
internal fun mergeCloudFootprintDays(
    localDays: List<DaySummary>,
    overview: CloudLearningOverviewDto,
    today: LocalDate,
): List<DaySummary> {
    val byDate = localDays.associateBy { it.date }.toMutableMap()
    val todayKey = today.toString()
    val cloudTodayMinutes = overview.todayStudyMinutes.coerceAtLeast(0)
    val cloudTodayLessons = overview.todayCompletedLessons.coerceAtLeast(0)
    if (cloudTodayMinutes > 0 || cloudTodayLessons > 0) {
        val existing = byDate[todayKey] ?: DaySummary(date = todayKey)
        byDate[todayKey] = existing.copy(
            minutes = maxOf(existing.minutes, cloudTodayMinutes),
            lessons = maxOf(existing.lessons, cloudTodayLessons),
        )
    }
    for (activeDate in overview.activeDates7d) {
        if (activeDate.isBlank()) continue
        val existing = byDate[activeDate] ?: DaySummary(date = activeDate)
        val minMinutes = if (activeDate == todayKey) cloudTodayMinutes.coerceAtLeast(1) else 1
        if (existing.minutes < minMinutes) {
            byDate[activeDate] = existing.copy(minutes = minMinutes)
        }
    }
    return byDate.values.sortedBy { it.date }
}

/**
 * 将学习目标与讲解语偏好同步到云端（PUT /v1/learning/preferences）。
 * 未登录 / 游客 / 未配置接口 / 网络或服务端异常均静默返回 null，绝不阻断本地保存。
 */
suspend fun syncPreferencesToCloud(
    cloudLearning: CloudLearningApi?,
    session: Session?,
    goal: Goal?,
    explainLang: String?,
    pinnedCourseId: String? = null,
    onboardingCompleted: Boolean? = null,
): CloudLearningPreferencesDto? {
    if (cloudLearning == null || session == null || session.guest) return null
    val request = buildPreferencesRequest(goal, explainLang, pinnedCourseId, onboardingCompleted) ?: return null
    return try {
        cloudLearning.updatePreferences(request)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

internal fun buildPreferencesRequest(
    goal: Goal?,
    explainLang: String?,
    pinnedCourseId: String? = null,
    onboardingCompleted: Boolean? = null,
): UpdateCloudPreferencesRequestDto? {
    val primaryGoal = goal?.let { mapPurposeToCloudGoal(Purpose.primary(it.purposes)) }
    val dailyGoalType = goal?.let { CloudDailyGoalType.MINUTES }
    val dailyGoalTarget = goal?.dailyMinutes?.coerceIn(1, MAX_CLOUD_DAILY_TARGET)
    val locale = explainLang?.trim()?.takeIf { it.length in MIN_LOCALE_LEN..MAX_LOCALE_LEN }
    val pinned = pinnedCourseId?.trim()?.takeIf { it.length in 1..MAX_COURSE_ID_LEN }
    if (
        primaryGoal == null &&
        pinned == null &&
        dailyGoalType == null &&
        dailyGoalTarget == null &&
        locale == null &&
        onboardingCompleted == null
    ) {
        return null
    }
    return UpdateCloudPreferencesRequestDto(
        primaryGoal = primaryGoal,
        pinnedCourseId = pinned,
        dailyGoalType = dailyGoalType,
        dailyGoalTarget = dailyGoalTarget,
        explanationLocale = locale,
        onboardingCompleted = onboardingCompleted,
    )
}

private fun mapPurposeToCloudGoal(purpose: String): String = when (Purpose.normalize(purpose)) {
    Purpose.WORK -> CloudLearnerGoal.WORKPLACE
    Purpose.DAILY -> CloudLearnerGoal.SELF
    else -> CloudLearnerGoal.EXAM
}

private const val MAX_CLOUD_DAILY_TARGET = 120
private const val MIN_LOCALE_LEN = 2
private const val MAX_LOCALE_LEN = 35
private const val MAX_COURSE_ID_LEN = 64

/** 足迹窗口的第一天（今天往前 13 天）。 */
internal fun footprintStart(today: LocalDate): LocalDate = today.minus(FOOTPRINT_DAYS - 1, DateTimeUnit.DAY)
