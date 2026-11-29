package com.echinese.feature.profile.me

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.designsystem.i18n.localDate
import com.echinese.core.model.LangCode
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus

/*
 * 「我的」repos（P24）的状态与计算。
 *
 * 数据：repos 的 goal / weeklyPlan / dailySummaries / scoreHistory / favorites；账号昵称与设置仍来自 v1
 * （AccountRepository / SettingsRepository）；语言列表来自 v1 的 ConfigRepository（服务端 AppConfig）。
 * 当前时间用注入的 Clock，日期按设备时区算日历日；界面只渲染 [MeUiState]，不含任何仓库调用。
 */

/** 7 天柱状的一根：分钟数与「是不是今天」。 */
internal data class DayBarUi(val minutes: Int = 0, val today: Boolean = false)

/** 提分曲线上的一个点：x / y 已归一化到 0–1，[total] 是原始预计分数。 */
internal data class CurvePoint(val x: Float, val y: Float, val total: Double)

/** 近 8 周提分曲线：点、及格线位置和首尾差。 */
internal data class ScoreCurveUi(
    val points: List<CurvePoint> = emptyList(),
    val passFraction: Float? = null,
    /** 及格线的原始分数，用于「虚线：及格约 180」；没有及格线时为 null。 */
    val passLine: Int? = null,
    val delta: Int? = null,
)

/** 设置行右侧显示的当前值。 */
internal data class MeSettingsUi(
    val uiLang: LangCode = "id",
    val explainLang: LangCode = "id",
    val pinyinDisplay: String = "new_words",
    /** 皮肤 id：内置 jade / sky / batik，或服务端 AppConfig.skinThemes 下发的 id。 */
    val skinId: String = "jade",
    val soundOn: Boolean = true,
    val hapticsOn: Boolean = true,
    val reminderMinuteOfDay: Int? = null,
)

/** 「我的」页的不可变状态；[loaded] 为 false 时不渲染卡片，避免闪假数据。 */
internal data class MeUiState(
    val loaded: Boolean = false,
    val displayName: String = "",
    val guest: Boolean = true,
    val goal: Goal? = null,
    /** 考试日期换算成时间戳，交给 Designs 的 formatDate 显示。 */
    val examMs: Long? = null,
    /** 本周（YYYY-Www）；周报入口用。 */
    val week: String = "",
    val weekNumber: Int? = null,
    val weekBars: List<DayBarUi> = emptyList(),
    val weekMinutes: Int = 0,
    val streakDays: Int = 0,
    val curve: ScoreCurveUi = ScoreCurveUi(),
    val favorites: Int = 0,
    val settings: MeSettingsUi = MeSettingsUi(),
    /** 服务端下发的可选界面语言 / 讲解语言与显示名（设置页语言列表）。 */
    val uiLangs: List<LangCode> = AppConfig().uiLangs,
    val explainLangs: List<LangCode> = AppConfig().explainLangs,
    val langNames: Map<LangCode, String> = AppConfig().langNames,
    /** 服务端配置：皮肤列表 / 皮肤定义（主题面板用 Skins.available / resolve）。 */
    val config: AppConfig = AppConfig(),
)

/**
 * 把 repos 记录、账号与设置拼成 [MeUiState]。
 *
 * 目标 / 登录状态 / 设置 / 收藏任一变化都重新计算（日期、汇总与曲线都在这里算好）；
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
        repos.study.favorites(),
        config.config,
    ) { goal, session, prefs, favorites, appConfig ->
        MeInput(
            goal = goal,
            displayName = session?.displayName.orEmpty(),
            guest = session == null || session.guest,
            prefs = MeSettingsUi(
                uiLang = prefs.uiLang,
                explainLang = prefs.explainLang,
                pinyinDisplay = prefs.pinyinDisplay,
                skinId = prefs.skinId,
                soundOn = prefs.soundOn,
                hapticsOn = prefs.hapticsOn,
                reminderMinuteOfDay = prefs.reminderMinuteOfDay,
            ),
            favorites = favorites.size,
            appConfig = appConfig,
        )
    }.mapLatest { input -> load(input) }.distinctUntilChanged()

    private suspend fun load(input: MeInput): MeUiState {
        val nowMs = clock.nowMs()
        val today = localDate(nowMs, zone)
        val weekStart = weekStartDate(today)
        val todayIndex = (today.toEpochDays() - weekStart.toEpochDays()).toInt()
        val plan = orNull { repos.study.weeklyPlan() }
        val summaries = orNull { repos.study.dailySummaries(weekStart.toString(), today.toString()) }
            ?: DailySummaries()
        val history = orNull {
            repos.study.scoreHistory(weekStart.minus(CURVE_DAYS, DateTimeUnit.DAY).toString(), today.toString())
        }.orEmpty()
        val bars = weekBars(summaries.days, weekStart, todayIndex)
        return MeUiState(
            loaded = true,
            displayName = input.displayName,
            guest = input.guest,
            goal = input.goal,
            examMs = examDateMs(input.goal?.examDate, zone),
            week = plan?.week.orEmpty(),
            weekNumber = weekNumber(plan?.week.orEmpty()),
            weekBars = bars,
            weekMinutes = bars.sumOf { it.minutes },
            streakDays = summaries.streakDays,
            curve = curveUi(history, weekStart.minus(CURVE_DAYS, DateTimeUnit.DAY), today),
            favorites = input.favorites,
            settings = input.prefs,
            uiLangs = input.appConfig.uiLangs,
            explainLangs = input.appConfig.explainLangs,
            langNames = input.appConfig.langNames,
            config = input.appConfig,
        )
    }

    suspend fun selectUiLang(lang: LangCode) {
        settings.update { it.copy(uiLang = lang) }
    }

    /** 「学习目的」面板保存：只改 purposes，等级 / 日期 / 分钟保持不变；没有目标时等待引导先建目标。 */
    suspend fun savePurposes(purposes: List<String>) {
        val goal = repos.study.goal().value ?: return
        val normalized = purposes.filter { it in Purpose.ALL }.distinct().take(ME_MAX_PURPOSES)
        if (normalized == goal.purposes) return
        repos.study.setGoal(goal.copy(purposes = normalized))
    }

    suspend fun selectExplainLang(lang: LangCode) {
        settings.update { it.copy(explainLang = lang) }
    }

    suspend fun selectPinyinDisplay(value: String) {
        settings.update { it.copy(pinyinDisplay = value) }
    }

    /** 皮肤 id 写回设置；App 根观察设置流后用 Skins.resolve 换主题。 */
    suspend fun selectSkin(skinId: String) {
        settings.update { it.copy(skinId = skinId) }
    }

    suspend fun selectSoundOn(value: Boolean) {
        settings.update { it.copy(soundOn = value) }
    }

    suspend fun selectHapticsOn(value: Boolean) {
        settings.update { it.copy(hapticsOn = value) }
    }

    suspend fun selectReminderMinute(minuteOfDay: Int?) {
        settings.update { it.copy(reminderMinuteOfDay = minuteOfDay) }
    }

    private data class MeInput(
        val goal: Goal?,
        val displayName: String,
        val guest: Boolean,
        val prefs: MeSettingsUi,
        val favorites: Int,
        val appConfig: AppConfig,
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

/** 本周第一天（周一）的设备时区日历日。 */
internal fun weekStartDate(today: LocalDate): LocalDate =
    today.minus(today.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)

/** 近 8 周曲线的起点：本周周一再往前 7 周。 */
internal const val CURVE_DAYS: Int = 49
