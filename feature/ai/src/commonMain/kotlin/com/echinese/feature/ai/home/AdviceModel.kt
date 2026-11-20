package com.echinese.feature.ai.home

import com.echinese.core.data.api.AiService
import com.echinese.core.data.api.LearningRepository
import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.designsystem.i18n.localDate
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.ai.AiAdvice
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.learning.ProgressSnapshot
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

/**
 * 卡片界面状态（不可变）。[advice] 为空且 [loading] 为 true 时画骨架；
 * [lang] 是界面语言，动作按钮的文案按它取（[com.echinese.core.model.ai.AiAction.label] 是三语内容）。
 */
data class AdviceUiState(
    val advice: AiAdvice? = null,
    val lang: LangCode = Langs.ID,
    val online: Boolean = true,
    val loading: Boolean = true,
)

/**
 * 一次请求的缓存键：日期 + 课程 + 讲解语言 + 建议真正用到的进度字段。
 * 只放这四个进度字段（minutesToday / dailyGoalMinutes / reviewDue / completion），
 * 这样完成一课会刷新建议，而 XP、连续天数变化不会白白多花一次 AI 请求。
 */
internal data class AdviceKey(
    val day: LocalDate,
    val courseId: String,
    val lang: LangCode,
    val minutesToday: Int,
    val dailyGoalMinutes: Int,
    val reviewDue: Int,
    val completion: Float,
)

/**
 * 建议的内存缓存：同一天、同样的输入只问一次 AI。
 * 实例挂在 [AdviceModule] 上，切 Tab / 重建组合时保留；App 结束即释放。
 */
internal class AdviceCache {
    private var cachedKey: AdviceKey? = null
    private var cachedAdvice: AiAdvice? = null

    fun get(key: AdviceKey): AiAdvice? = cachedAdvice?.takeIf { cachedKey == key }

    fun put(key: AdviceKey, advice: AiAdvice) {
        cachedKey = key
        cachedAdvice = advice
    }
}

/**
 * 学习页「AI 今日建议」的数据：当前课程 + 进度 → [AiService.advice] → [AdviceUiState]。
 *
 * - 课程和讲解语言来自设置；设置里的课程为空时不显示卡片。
 * - 同一天、同一进度只请求一次（[AdviceCache]）；完成一课等进度变化后重新请求。
 * - 离线时 advice 返回本地规则建议，卡片照常显示，只是界面按 [StateFlow] online 隐藏 AI 标记。
 */
internal class AdviceModel(
    private val ai: AiService,
    private val learning: LearningRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
    private val online: StateFlow<Boolean>,
    private val cache: AdviceCache = AdviceCache(),
    private val zone: TimeZone = TimeZone.currentSystemDefault(),
) {
    private val _state = MutableStateFlow(AdviceUiState(online = online.value))
    val state: StateFlow<AdviceUiState> = _state.asStateFlow()

    /** 一直收集设置 + 进度；界面在 LaunchedEffect 里启动，离开时随之取消。 */
    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun observe() {
        settings.settings.flatMapLatest { userSettings ->
            val courseId = userSettings.currentCourseId
            val progress: Flow<ProgressSnapshot?> =
                if (courseId == null) flowOf(null) else learning.progress(courseId).map { it }
            combine(progress, online) { snapshot, isOnline ->
                AdviceInput(courseId, snapshot, userSettings, isOnline)
            }
        }.collect { update(it) }
    }

    private suspend fun update(input: AdviceInput) {
        val courseId = input.courseId
        val snapshot = input.snapshot
        val lang = input.settings.uiLang
        if (courseId == null || snapshot == null) {
            _state.value = AdviceUiState(lang = lang, online = input.online, loading = false)
            return
        }
        val key = AdviceKey(
            day = localDate(clock.nowMs(), zone),
            courseId = courseId,
            lang = input.settings.explainLang,
            minutesToday = snapshot.minutesToday,
            dailyGoalMinutes = snapshot.dailyGoalMinutes,
            reviewDue = snapshot.reviewDue,
            completion = snapshot.completion,
        )
        cache.get(key)?.let { cached ->
            _state.value = AdviceUiState(advice = cached, lang = lang, online = input.online, loading = false)
            return
        }
        _state.value = _state.value.copy(lang = lang, online = input.online, loading = true)
        val advice = request(courseId, snapshot, key.lang)
        if (advice != null) cache.put(key, advice)
        _state.value = AdviceUiState(
            advice = advice ?: _state.value.advice,
            lang = lang,
            online = input.online,
            loading = false,
        )
    }

    /** 代理异常时保留上一条建议（没有就隐藏卡片），首页不因为一张建议卡崩溃。 */
    private suspend fun request(courseId: String, snapshot: ProgressSnapshot, lang: LangCode): AiAdvice? = try {
        ai.advice(courseId, snapshot, AiContext(lang = lang, courseId = courseId))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
}

/** 一次输入：课程、进度、设置、是否在线。 */
private data class AdviceInput(
    val courseId: String?,
    val snapshot: ProgressSnapshot?,
    val settings: UserSettings,
    val online: Boolean,
)
