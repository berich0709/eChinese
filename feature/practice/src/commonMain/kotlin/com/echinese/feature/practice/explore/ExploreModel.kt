package com.echinese.feature.practice.explore

import com.echinese.core.data.api.Repositories
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.PointKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlin.math.roundToInt

/*
 * 探索 Tab 的状态与分组逻辑（纯函数 + 一个只读仓库的 Model）。
 *
 * 数据只来自 Repositories：syllabus.points(级别, 类别) 给词 / 字 / 主题，study.knowledgeStates() 给掌握状态。
 * 词汇按 Word.topicIds 归到 Topic；没有 topicIds、或 topicIds 都指向不存在的主题的词进「其他」。
 * 一个词可以属于多个主题（多个组各算一次），但页头「已掌握 x / 总 y」按词去重。
 * 级别切换只在 1–9 中有考纲数据的级别之间循环；当前状态和筛选都是不可变数据，界面只读 [ExploreUiState]。
 */

/** 探索的三个子页；[key] 用于文案键 explore.page.<key>。 */
internal enum class ExplorePage(val key: String) {
    Words("words"),
    Pinyin("pinyin"),
    Hanzi("hanzi"),
}

/** 页面自己的筛选状态（不可变，单向数据流）。 */
internal data class ExploreFilters(
    val level: Int? = null,
    val page: ExplorePage = ExplorePage.Words,
    /** null = 主题组列表；非 null = 某个主题的词列表。 */
    val topicId: String? = null,
)

/** 一组词的掌握进度：已掌握数 / 总数。 */
internal data class ExploreProgressUi(val mastered: Int = 0, val total: Int = 0) {
    val fraction: Float get() = if (total <= 0) 0f else (mastered.toFloat() / total).coerceIn(0f, 1f)
    val percent: Int get() = (fraction * 100).roundToInt()
}

/** 词列表的一行：汉字、拼音、释义与掌握度。 */
internal data class ExploreWordRowUi(
    val id: String,
    val hanzi: String,
    val pinyin: String,
    val meaning: LocalizedText = LocalizedText.Empty,
    val mastery: Double = 0.0,
    val mastered: Boolean = false,
) {
    val percent: Int get() = (mastery.coerceIn(0.0, 1.0) * 100).roundToInt()
}

/** 主题组：标题为空时是「其他」（界面用 explore.words.other）。 */
internal data class ExploreWordGroupUi(
    val id: String,
    val title: LocalizedText = LocalizedText.Empty,
    val other: Boolean = false,
    val rows: List<ExploreWordRowUi> = emptyList(),
) {
    val mastered: Int get() = rows.count { it.mastered }
    val total: Int get() = rows.size
    val fraction: Float get() = if (total <= 0) 0f else mastered.toFloat() / total
    val percent: Int get() = (fraction * 100).roundToInt()
}

/** 汉字格子：字、拼音、掌握度。 */
internal data class ExploreCharUi(
    val id: String,
    val char: String,
    val pinyin: String,
    val mastery: Double = 0.0,
    val mastered: Boolean = false,
) {
    val fraction: Float get() = mastery.coerceIn(0.0, 1.0).toFloat()
    val percent: Int get() = (fraction * 100).roundToInt()
}

/** 探索页的不可变状态；[loaded] 为 false 时只显示壳层，不渲染假数据。 */
internal data class ExploreUiState(
    val loaded: Boolean = false,
    /** 没有目标：整页一张引导卡（没有目标就不知道默认级别）。 */
    val goalMissing: Boolean = false,
    val level: Int = 0,
    /** 有考纲数据的级别（1–9），用于 ⇄ 切换。 */
    val levels: List<Int> = emptyList(),
    val page: ExplorePage = ExplorePage.Words,
    val wordGroups: List<ExploreWordGroupUi> = emptyList(),
    val chars: List<ExploreCharUi> = emptyList(),
    val selectedTopicId: String? = null,
    val wordsProgress: ExploreProgressUi = ExploreProgressUi(),
    val hanziProgress: ExploreProgressUi = ExploreProgressUi(),
) {
    /** 当前选中的主题组；不在组列表里（换级别 / 换页）时为 null。 */
    val selectedGroup: ExploreWordGroupUi? get() = wordGroups.firstOrNull { it.id == selectedTopicId }

    /** 页头的掌握进度按当前子页取；拼音没有掌握概念，返回 0 / 0（界面隐藏进度行）。 */
    val progress: ExploreProgressUi
        get() = when (page) {
            ExplorePage.Words -> wordsProgress
            ExplorePage.Hanzi -> hanziProgress
            ExplorePage.Pinyin -> ExploreProgressUi()
        }
}

/** 「其他」组的 id（不会和 Topic 的 T- 前缀冲突）。 */
internal const val OTHER_TOPIC_ID = "other"

/** HSK 级别范围（探索只允许在 1–9 里切换）。 */
internal const val MIN_EXPLORE_LEVEL = 1
internal const val MAX_EXPLORE_LEVEL = 9

/** 本地拼写分隔符：字有多个读音时用「 / 」连接（与知识库一致，不是界面文案）。 */
private const val PINYIN_SEPARATOR = " / "

/**
 * 把词按主题分组：按 [topics] 的顺序输出有词的主题，最后输出「其他」；
 * 没有 topicIds、或 topicIds 都不存在的词归入「其他」；一个词有多个主题时在每个组都出现。
 */
internal fun exploreWordGroups(
    words: List<KnowledgePoint>,
    topics: List<KnowledgePoint>,
    states: Map<String, KnowledgeState>,
): List<ExploreWordGroupUi> {
    val topicPoints = topics.filterIsInstance<KnowledgePoint.Topic>()
    val knownTopics = topicPoints.associateBy { it.id }
    val grouped = LinkedHashMap<String, MutableList<KnowledgePoint.Word>>()
    topicPoints.forEach { topic -> grouped[topic.id] = mutableListOf() }
    val other = mutableListOf<KnowledgePoint.Word>()

    words.filterIsInstance<KnowledgePoint.Word>().forEach { word ->
        val ids = word.topicIds.distinct().filter { it in knownTopics }
        if (ids.isEmpty()) {
            other += word
        } else {
            ids.forEach { id -> grouped.getValue(id) += word }
        }
    }

    val result = topicPoints.mapNotNull { topic ->
        val rows = grouped[topic.id].orEmpty()
        if (rows.isEmpty()) {
            null
        } else {
            ExploreWordGroupUi(
                id = topic.id,
                title = topic.title,
                rows = rows.map { word -> exploreWordRow(word, states[word.id]) },
            )
        }
    }.toMutableList()
    if (other.isNotEmpty()) {
        result += ExploreWordGroupUi(
            id = OTHER_TOPIC_ID,
            other = true,
            rows = other.map { word -> exploreWordRow(word, states[word.id]) },
        )
    }
    return result
}

/** 一个词 → 一行；掌握 = 有状态且 KnowledgeState.mastered（含「已熟悉」）。 */
internal fun exploreWordRow(word: KnowledgePoint.Word, state: KnowledgeState?): ExploreWordRowUi = ExploreWordRowUi(
    id = word.id,
    hanzi = word.hanzi,
    pinyin = word.pinyin,
    meaning = word.meaning,
    mastery = (state?.mastery ?: 0.0).coerceIn(0.0, 1.0),
    mastered = state?.mastered == true,
)

/** 本级词汇进度：按词去重（一个词挂多个主题也只算一次）。 */
internal fun exploreWordProgress(
    words: List<KnowledgePoint>,
    states: Map<String, KnowledgeState>,
): ExploreProgressUi {
    val all = words.filterIsInstance<KnowledgePoint.Word>()
    return ExploreProgressUi(
        mastered = all.count { word -> states[word.id]?.mastered == true },
        total = all.size,
    )
}

/** 本级汉字列表；多个读音用「 / 」连接，空读音跳过。 */
internal fun exploreChars(
    chars: List<KnowledgePoint>,
    states: Map<String, KnowledgeState>,
): List<ExploreCharUi> = chars.filterIsInstance<KnowledgePoint.Char>().map { point ->
    ExploreCharUi(
        id = point.id,
        char = point.char,
        pinyin = point.pinyin.filter { it.isNotBlank() }.joinToString(PINYIN_SEPARATOR),
        mastery = (states[point.id]?.mastery ?: 0.0).coerceIn(0.0, 1.0),
        mastered = states[point.id]?.mastered == true,
    )
}

/** 本级汉字进度。 */
internal fun exploreCharProgress(
    chars: List<KnowledgePoint>,
    states: Map<String, KnowledgeState>,
): ExploreProgressUi {
    val all = chars.filterIsInstance<KnowledgePoint.Char>()
    return ExploreProgressUi(
        mastered = all.count { point -> states[point.id]?.mastered == true },
        total = all.size,
    )
}

/** 把仓库数据拼成整页状态（纯函数，单测直接调用）。 */
internal fun exploreUiState(
    level: Int,
    levels: List<Int>,
    filters: ExploreFilters,
    words: List<KnowledgePoint>,
    chars: List<KnowledgePoint>,
    topics: List<KnowledgePoint>,
    states: Map<String, KnowledgeState>,
): ExploreUiState {
    val groups = exploreWordGroups(words, topics, states)
    return ExploreUiState(
        loaded = true,
        level = level,
        levels = levels,
        page = filters.page,
        wordGroups = groups,
        chars = exploreChars(chars, states),
        selectedTopicId = filters.topicId?.takeIf { id -> groups.any { it.id == id } },
        wordsProgress = exploreWordProgress(words, states),
        hanziProgress = exploreCharProgress(chars, states),
    )
}

/** 默认级别：目标级别有数据就用它；否则用不超过目标的最高级别；都没有时用第一个。 */
internal fun defaultExploreLevel(goalLevel: Int, levels: List<Int>): Int {
    if (levels.isEmpty()) return goalLevel.coerceIn(MIN_EXPLORE_LEVEL, MAX_EXPLORE_LEVEL)
    return when {
        goalLevel in levels -> goalLevel
        else -> levels.lastOrNull { it <= goalLevel } ?: levels.first()
    }
}

/** ⇄ 切换：在 [levels] 里循环；当前级别不在列表里时回到第一个。 */
internal fun nextExploreLevel(levels: List<Int>, current: Int): Int {
    if (levels.isEmpty()) return current
    val index = levels.indexOf(current)
    return if (index < 0) levels.first() else levels[(index + 1) % levels.size]
}

/**
 * 探索页的 Model：目标变化时重新取级别与数据，筛选（级别 / 子页 / 主题）变化只重算状态。
 * 任何一次读仓库失败都按空数据降级，不阻塞整页；协程取消照常抛出。
 */
internal class ExploreModel(private val repos: Repositories) {
    private val filters = MutableStateFlow(ExploreFilters())

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<ExploreUiState> = repos.study.goal()
        .flatMapLatest { goal ->
            if (goal == null) flowOf(ExploreUiState(loaded = true, goalMissing = true)) else exploreFlow(goal)
        }
        .distinctUntilChanged()

    /** 切级别时清空选中的主题（不同级别的主题组不一样）。 */
    fun selectLevel(level: Int) {
        if (level !in MIN_EXPLORE_LEVEL..MAX_EXPLORE_LEVEL) return
        filters.update { it.copy(level = level, topicId = null) }
    }

    /** 切子页时回到主题组列表，避免从词列表切到拼音再切回来还停在旧组。 */
    fun selectPage(page: ExplorePage) {
        filters.update { it.copy(page = page, topicId = null) }
    }

    fun selectTopic(topicId: String?) {
        filters.update { it.copy(topicId = topicId) }
    }

    fun backToGroups() {
        selectTopic(null)
    }

    private fun exploreFlow(goal: Goal): Flow<ExploreUiState> = flow {
        val levels = dataLevels()
        val fallbackLevel = defaultExploreLevel(goal.level, levels)
        emitAll(
            filters.flatMapLatest { filter ->
                val level = filter.level?.takeIf { it in levels } ?: fallbackLevel
                combine(
                    pointsFlow(level, PointKind.WORD),
                    pointsFlow(level, PointKind.CHAR),
                    pointsFlow(level, PointKind.TOPIC),
                    knowledgeStatesFlow(),
                ) { words, chars, topics, states ->
                    exploreUiState(level, levels, filter.copy(level = level), words, chars, topics, states)
                }
            },
        )
    }

    /** 1–9 里有考纲数据的级别；声明了级别但没有考点的（比如 4–9 的空档）不参与切换。 */
    private suspend fun dataLevels(): List<Int> {
        val declared = loadExploreOrNull { repos.syllabus.levels() }.orEmpty()
            .map { info -> info.level }
            .filter { level -> level in MIN_EXPLORE_LEVEL..MAX_EXPLORE_LEVEL }
        val candidates = (declared + (MIN_EXPLORE_LEVEL..MAX_EXPLORE_LEVEL)).distinct().sorted()
        return candidates.filter { level ->
            val points = loadExploreOrNull { repos.syllabus.points(level, null).first() }
            points != null && points.any { point -> point !is KnowledgePoint.Unknown }
        }
    }

    private fun pointsFlow(level: Int, kind: String): Flow<List<KnowledgePoint>> = exploreFlowOf(
        block = { repos.syllabus.points(level, kind) },
        empty = emptyList(),
    )

    private fun knowledgeStatesFlow(): Flow<Map<String, KnowledgeState>> = exploreFlowOf(
        block = { repos.study.knowledgeStates() },
        empty = emptyMap(),
    )
}

/** 辅助流失败降级为 [empty]；协程取消照常抛出。 */
internal fun <T> exploreFlowOf(block: () -> Flow<T>, empty: T): Flow<T> = try {
    block().catch { error ->
        if (error is CancellationException) throw error
        emit(empty)
    }
} catch (error: CancellationException) {
    throw error
} catch (_: Exception) {
    flowOf(empty)
}

/** 辅助请求失败返回 null；协程取消照常抛出。 */
internal suspend fun <T> loadExploreOrNull(block: suspend () -> T): T? = try {
    block()
} catch (error: CancellationException) {
    throw error
} catch (_: Exception) {
    null
}
