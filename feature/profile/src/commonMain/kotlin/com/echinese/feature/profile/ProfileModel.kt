package com.echinese.feature.profile

import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.account.LearningGoal
import com.echinese.core.model.account.Session
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.content.Course
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.learning.ProgressSnapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/** 「我的」页的不可变界面状态。 */
internal data class ProfileUiState(
    val session: Session? = null,
    val goal: LearningGoal? = null,
    val progress: ProgressSnapshot? = null,
    val entitlementCount: Int = 0,
    val usedBytes: Long = 0L,
    /** 生词本里的词数（「我的」的生词本入口）。 */
    val wordCount: Int = 0,
    /** 第一个班的机构名简称；没有班级时为 null。 */
    val orgShortName: String? = null,
    val uiLang: LangCode = Langs.ID,
    val explainLang: LangCode = Langs.ID,
    /** all / new_words / off，见 [PinyinDisplay]。 */
    val pinyinDisplay: String = "new_words",
    val skinId: String = "jade",
    /** 「声音与震动」：关闭后引擎不播对应音效 / 不震动。 */
    val soundOn: Boolean = true,
    val hapticsOn: Boolean = true,
    /** 每日学习提醒时间（当天第几分钟）；null 表示关闭。 */
    val reminderMinuteOfDay: Int? = DEFAULT_REMINDER_MINUTE,
    /** 服务端下发的可选界面语言 / 讲解语言与显示名（Settings 的语言列表）。 */
    val uiLangs: List<LangCode> = AppConfig().uiLangs,
    val explainLangs: List<LangCode> = AppConfig().explainLangs,
    val langNames: Map<LangCode, String> = AppConfig().langNames,
    /** 服务端配置：皮肤列表 / 皮肤定义（[Skins.available] / [Skins.resolve] 用），换肤不发版。 */
    val config: AppConfig = AppConfig(),
)

/**
 * 把账号、目标、当前课程进度、权益、下载、班级、设置和服务端配置拼成 [ProfileUiState]。
 *
 * 当前课程与学习 Tab 用同一条规则：设置里的 currentCourseId，没有就取第一门主线课。
 * 设置流与配置流在 [flatMapLatest] 外层，换语言 / 换肤 / 服务端新增语言后整页状态会重新拼一次。
 */
internal class ProfileModel(
    private val repos: Repositories,
    private val subjectId: String = DEFAULT_SUBJECT,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<ProfileUiState> =
        combine(
            repos.settings.settings,
            repos.courses.courses(subjectId),
            repos.config.config,
        ) { settings, courses, config ->
            ProfileInput(settings, pickCurrentCourse(courses, settings.currentCourseId), config)
        }.flatMapLatest { input ->
            val settings = input.settings
            val course = input.course
            val config = input.config
            val progress = course?.let { repos.learning.progress(it.id) } ?: flowOf(EMPTY_PROGRESS)
            val counts = combine(
                repos.entitlements.entitlements,
                repos.downloads.usedBytes,
                repos.learning.wordBook(),
            ) { entitlements, bytes, words ->
                Counts(entitlements.size, bytes, words.size)
            }
            combine(
                repos.account.session,
                repos.account.goal,
                counts,
                repos.classes.classes(),
                progress,
            ) { session, goal, countAndBytes, classes, snapshot ->
                ProfileUiState(
                    session = session,
                    goal = goal,
                    progress = snapshot,
                    entitlementCount = countAndBytes.entitlements,
                    usedBytes = countAndBytes.usedBytes,
                    wordCount = countAndBytes.words,
                    orgShortName = classes.firstOrNull()?.orgName?.let(::shortOrgName),
                    uiLang = settings.uiLang,
                    explainLang = settings.explainLang,
                    pinyinDisplay = settings.pinyinDisplay,
                    skinId = settings.skinId,
                    soundOn = settings.soundOn,
                    hapticsOn = settings.hapticsOn,
                    reminderMinuteOfDay = settings.reminderMinuteOfDay,
                    uiLangs = config.uiLangs,
                    explainLangs = config.explainLangs,
                    langNames = config.langNames,
                    config = config,
                )
            }
        }

    suspend fun selectUiLang(lang: LangCode) {
        repos.settings.update { it.copy(uiLang = lang) }
    }

    suspend fun selectExplainLang(lang: LangCode) {
        repos.settings.update { it.copy(explainLang = lang) }
    }

    suspend fun selectPinyinDisplay(value: String) {
        repos.settings.update { it.copy(pinyinDisplay = value) }
    }

    suspend fun selectSkin(skinId: String) {
        repos.settings.update { it.copy(skinId = skinId) }
    }

    /** 「声音与震动」：界面音效开关。 */
    suspend fun selectSoundOn(value: Boolean) {
        repos.settings.update { it.copy(soundOn = value) }
    }

    /** 「声音与震动」：震动开关。 */
    suspend fun selectHapticsOn(value: Boolean) {
        repos.settings.update { it.copy(hapticsOn = value) }
    }

    /** null 表示关闭提醒；通知调度由 shell 观察设置流后调用平台服务。 */
    suspend fun selectReminderMinute(minuteOfDay: Int?) {
        repos.settings.update { it.copy(reminderMinuteOfDay = minuteOfDay) }
    }

    private data class ProfileInput(
        val settings: UserSettings,
        val course: Course?,
        val config: AppConfig,
    )

    private data class Counts(val entitlements: Int, val usedBytes: Long, val words: Int)

    companion object {
        /** 与学习 Tab 一致：HSK 学科。 */
        const val DEFAULT_SUBJECT: String = "hsk"

        private val EMPTY_PROGRESS = ProgressSnapshot(courseId = "")
    }
}

/** 当前课程：设置里的 id 优先，否则第一门主线课，最后退回第一门课。 */
internal fun pickCurrentCourse(courses: List<Course>, currentId: String?): Course? =
    courses.firstOrNull { it.id == currentId } ?: courses.firstOrNull { it.kind == "main" } ?: courses.firstOrNull()

/**
 * 机构名简称：取机构名最后一个词（「Lembaga Mandarin Jaya」→「Jaya」）。
 * 协议没有单独的简称字段，原型行里展示的也是最后一个词。
 */
internal fun shortOrgName(orgName: String): String =
    orgName.trim().split(WHITESPACE).lastOrNull().orEmpty()

private val WHITESPACE = Regex("\\s+")

/** XP 千分位：印尼语用点、英语用逗号、中文不分隔（与任务卡一致）。 */
internal fun formatXp(value: Int, lang: LangCode): String = groupThousands(value, xpSeparator(lang))

internal fun xpSeparator(lang: LangCode): String = when (lang) {
    Langs.ID -> "."
    Langs.EN -> ","
    else -> ""
}

internal fun groupThousands(value: Int, separator: String): String {
    if (separator.isEmpty()) return value.toString()
    val negative = value < 0
    val digits = if (negative) (-value.toLong()).toString() else value.toLong().toString()
    val grouped = digits.reversed().chunked(3).joinToString(separator).reversed()
    return if (negative) "-$grouped" else grouped
}

/** 学习时长按完整小时向下取整；不足一小时按 0 小时显示。 */
internal fun studyHours(minutes: Int): Int = minutes.coerceAtLeast(0) / 60

/** 下载占用按十进制 MB 显示（186_000_000 B → 186 MB）。 */
internal fun downloadMegabytes(bytes: Long): Long = bytes.coerceAtLeast(0L) / BYTES_PER_MB

private const val MINUTES_PER_HOUR = 60
private const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR

/** 提醒面板里的常用时间（原型只要求五个固定选项，够覆盖早上 / 中午 / 晚上）。 */
internal val REMINDER_TIME_OPTIONS: List<Int> = listOf(7, 12, 19, 20, 21).map { it * MINUTES_PER_HOUR }

/** 设置默认值 20:00（与 UserSettings.reminderMinuteOfDay 的默认值一致）：开关打开时用它。 */
internal const val DEFAULT_REMINDER_MINUTE: Int = 20 * MINUTES_PER_HOUR

/** 分钟数 → 「HH:mm」；非法值收敛，不会出现 25:00 这类文本。 */
internal fun formatReminderMinute(minuteOfDay: Int): String {
    val minute = minuteOfDay.coerceIn(0, MINUTES_PER_DAY - 1)
    return "${(minute / MINUTES_PER_HOUR).toString().padStart(2, '0')}:${(minute % MINUTES_PER_HOUR).toString().padStart(2, '0')}"
}

/** 设置行右侧的值：时间或「关闭」；文案来自 LocalStrings。 */
internal fun reminderValueText(minuteOfDay: Int?, strings: Strings): String =
    if (minuteOfDay == null) strings["profile.reminder.off"] else formatReminderMinute(minuteOfDay)

private const val BYTES_PER_MB = 1_000_000L
