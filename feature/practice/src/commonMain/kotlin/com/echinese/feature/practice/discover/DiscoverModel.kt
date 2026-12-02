package com.echinese.feature.practice.discover

import com.echinese.core.data.api.AiService
import com.echinese.core.data.api.ExploreRepository
import com.echinese.core.model.ai.AiScenario
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.explore.ExploreFeed
import com.echinese.core.model.explore.ExploreItem
import com.echinese.core.model.explore.ExploreKind
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

/*
 * 探索首页（产品设计 v1，docs/sop/19 第 06 节）的状态与取数。
 *
 * 内容流来自 [ExploreRepository.feed]，按当前目标的目的与级别、以及用户选的筛选（推荐 / 视频 / 阅读 / 文化 / 考试）过滤；
 * 情景对话列表来自 [AiService.scenarios]（当前课程 id），在用户点「情景对话」时才加载。
 * 页面只读 [DiscoverUiState]，不在组合函数里取数；任何一次取数失败都按内置示例 / 空列表降级，不阻塞整页。
 */

/** 内容流的五个筛选；[kind] 为 null 表示推荐（不按类型过滤）。 */
internal enum class ExploreFilter(val kind: ExploreKind?, val labelKey: String) {
    All(null, "discover.filter.all"),
    Video(ExploreKind.Video, "discover.filter.video"),
    Reading(ExploreKind.Reading, "discover.filter.reading"),
    Culture(ExploreKind.Culture, "discover.filter.culture"),
    Exam(ExploreKind.ExamNews, "discover.filter.exam"),
}

/** 探索首页的不可变状态；[loaded] 为 false 时只显示页头。 */
internal data class DiscoverUiState(
    val loaded: Boolean = false,
    val purpose: String = Purpose.EXAM,
    val level: Int = MIN_DISCOVER_LEVEL,
    val filter: ExploreFilter = ExploreFilter.All,
    val items: List<ExploreItem> = emptyList(),
    val scenarios: List<AiScenario> = emptyList(),
    val scenariosVisible: Boolean = false,
    val scenariosLoaded: Boolean = false,
)

/** 情景的六个大类（sop/21 第 03 节，Chinesia 的分法）；category 为空或未知归「其他」。 */
internal val ScenarioCategoryOrder = listOf("self_intro", "food", "shopping", "transport", "family", "work")

/** 不属于六大类的场景都归到这里（排在最后）。 */
internal const val SCENARIO_CATEGORY_OTHER = "other"

/** 一个情景分组：大类 id + 这个大类下的情景（保持 AiService 给的顺序）。 */
internal data class ScenarioGroupUi(val category: String, val scenarios: List<AiScenario>)

/**
 * 分组顺序：六大类按产品顺序，其他类排最后；主目的 work 时职场沟通置顶，daily 时家庭日常置顶。
 * 纯函数，探索页与单测共用。
 */
internal fun scenarioGroupOrder(purpose: String): List<String> {
    val preferred = when (purpose) {
        Purpose.WORK -> "work"
        Purpose.DAILY -> "family"
        else -> null
    }
    return buildList {
        if (preferred != null) add(preferred)
        addAll(ScenarioCategoryOrder.filter { it != preferred })
        add(SCENARIO_CATEGORY_OTHER)
    }
}

/** 把情景列表按 [scenarioGroupOrder] 分组；空组不显示，未知 / 空 category 归「其他」。 */
internal fun scenarioGroups(scenarios: List<AiScenario>, purpose: String): List<ScenarioGroupUi> {
    val byCategory = scenarios.groupBy { scenario ->
        scenario.category?.takeIf { it in ScenarioCategoryOrder } ?: SCENARIO_CATEGORY_OTHER
    }
    return scenarioGroupOrder(purpose).mapNotNull { category ->
        byCategory[category]?.takeIf { it.isNotEmpty() }?.let { ScenarioGroupUi(category, it) }
    }
}

/** HSK 级别范围（内容流的级别过滤用；与目标级别的有效范围一致）。 */
internal const val MIN_DISCOVER_LEVEL = 1
internal const val MAX_DISCOVER_LEVEL = 9

/**
 * 把目标、筛选与内容流拼成整页状态（纯函数，单测直接调用）。
 * 没有目标时按考级目的与 HSK 1 处理（内置示例里仍有文化 / 阅读内容可看）。
 */
internal fun discoverUiState(
    goal: Goal?,
    filter: ExploreFilter,
    feed: ExploreFeed,
    scenarios: List<AiScenario> = emptyList(),
    scenariosVisible: Boolean = false,
    scenariosLoaded: Boolean = false,
): DiscoverUiState {
    val purpose = goal?.let { Purpose.primary(it.purposes) } ?: Purpose.EXAM
    val level = (goal?.level ?: MIN_DISCOVER_LEVEL).coerceIn(MIN_DISCOVER_LEVEL, MAX_DISCOVER_LEVEL)
    return DiscoverUiState(
        loaded = true,
        purpose = purpose,
        level = level,
        filter = filter,
        items = feed.itemsFor(purpose, level, filter.kind),
        scenarios = scenarios,
        scenariosVisible = scenariosVisible,
        scenariosLoaded = scenariosLoaded,
    )
}

/**
 * 探索首页的 Model：目标变化时重算内容流，筛选变化只换列表。
 * 情景对话单独加载（打开面板时才请求），失败按空列表显示。
 */
internal class DiscoverModel(
    private val goal: StateFlow<Goal?>,
    private val settings: StateFlow<UserSettings>,
    private val explore: ExploreRepository,
    private val ai: AiService,
) {
    private val filter = MutableStateFlow(ExploreFilter.All)
    private val scenarios = MutableStateFlow<List<AiScenario>>(emptyList())
    private val scenariosVisible = MutableStateFlow(false)
    private val scenariosLoaded = MutableStateFlow(false)

    /** 已经按哪门课取过情景对话；课程变化后再次打开面板会重新取。 */
    private var scenariosCourseId: String? = null

    val state: Flow<DiscoverUiState> = flow {
        emit(DiscoverUiState())
        val feed = loadDiscoverOrNull { explore.feed() } ?: ExploreFeed.DEFAULT
        combine(goal, filter, scenarios, scenariosVisible, scenariosLoaded) { currentGoal, currentFilter, list, visible, loaded ->
            discoverUiState(currentGoal, currentFilter, feed, list, visible, loaded)
        }.collect { emit(it) }
    }.distinctUntilChanged()

    /** 切换内容流筛选（推荐 / 视频 / 阅读 / 文化 / 考试）。 */
    fun selectFilter(next: ExploreFilter) {
        filter.value = next
    }

    /** 打开情景对话面板，并按当前课程取一次列表；同一门课只取一次。 */
    suspend fun openScenarios() {
        scenariosVisible.value = true
        val courseId = settings.value.currentCourseId.orEmpty()
        if (scenariosLoaded.value && scenariosCourseId == courseId) return
        scenariosCourseId = courseId
        scenarios.value = loadDiscoverOrNull { ai.scenarios(courseId) }.orEmpty()
        scenariosLoaded.value = true
    }

    /** 收起情景对话面板（列表保留，下次打开不再请求）。 */
    fun closeScenarios() {
        scenariosVisible.value = false
    }
}

/** 辅助请求失败返回 null；协程取消照常抛出。 */
internal suspend fun <T> loadDiscoverOrNull(block: suspend () -> T): T? = try {
    block()
} catch (error: CancellationException) {
    throw error
} catch (_: Exception) {
    null
}
