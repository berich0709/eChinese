package com.echinese.feature.profile.me

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.designsystem.i18n.localDate
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.config.SupportContact
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.KnowledgeState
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
 * 「我的」Tab 的状态与计算（产品设计 v1，docs/sop/19 第 07 节）。
 *
 * 数据：repos 的 goal / dailySummaries / knowledgeStates / scoreEstimate / courses；昵称来自
 * AccountRepository，当前课程来自 SettingsRepository，联系渠道来自 AppConfig。
 * 当前时间用注入的 Clock，日期按设备时区算日历日；界面只渲染 [MeUiState]，不含任何仓库调用。
 */

/** 「我的」页的不可变状态；[loaded] 为 false 时不渲染卡片，避免闪假数据。 */
internal data class MeUiState(
    val loaded: Boolean = false,
    val displayName: String = "",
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
            displayName = session?.displayName.orEmpty(),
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
        val calendar = footprintDays(
            days = summaries.days,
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
        return MeUiState(
            loaded = true,
            displayName = input.displayName,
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
            streakDays = summaries.streakDays,
            weekMinutes = weekMinutes(calendar, weekStart),
            wordsLearned = wordsLearned(input.states),
            calendar = calendar,
            support = input.support,
        )
    }

    /** 「学习目的」面板保存：只改 purposes，等级 / 日期 / 分钟保持不变；没有目标时等待引导先建目标。 */
    suspend fun savePurposes(purposes: List<String>) {
        val goal = repos.study.goal().value ?: return
        val normalized = normalizePurposes(purposes)
        if (normalized == goal.purposes) return
        repos.study.setGoal(goal.copy(purposes = normalized))
    }

    private data class MeInput(
        val goal: Goal?,
        val displayName: String,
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
    } catch (e: Exception) {
        null
    }
}

/** 足迹窗口的第一天（今天往前 13 天）。 */
internal fun footprintStart(today: LocalDate): LocalDate = today.minus(FOOTPRINT_DAYS - 1, DateTimeUnit.DAY)
