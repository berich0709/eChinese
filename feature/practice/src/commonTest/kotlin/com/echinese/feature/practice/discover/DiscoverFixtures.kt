package com.echinese.feature.practice.discover

import com.echinese.core.data.api.AiService
import com.echinese.core.data.api.ExploreRepository
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.ai.AiChunk
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiQuota
import com.echinese.core.model.ai.AiScenario
import com.echinese.core.model.ai.AiText
import com.echinese.core.model.explore.ExploreFeed
import com.echinese.core.model.play.Step
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonObject

/*
 * C-1 探索 / AI 对话的测试数据：不联网、不读文件。
 *
 * - FakeAiService 用内存线程模拟 AiService（thread / append / scenarios），reply 按给定 chunks 逐块发出；
 * - 内容流用 ExploreFeed 里手工构造的条目，目的 / 级别 / 类型的过滤都在条目字段上。
 */

/** 测试时钟的当前时间。 */
internal const val DISCOVER_NOW = 1_795_600_000_000L

internal fun discoverText(id: String, en: String = id, zh: String = id): LocalizedText =
    LocalizedText.of(Langs.ID to id, Langs.EN to en, Langs.ZH to zh)

/** 演示用的「在饭馆」情景：AI 扮服务员、用户扮顾客，三个目标。 */
internal fun discoverScenario(id: String = "u2"): AiScenario = AiScenario(
    id = id,
    title = discoverText("Di restoran", "At the restaurant", "在饭馆"),
    aiRole = discoverText("Pelayan", "Waiter", "服务员"),
    userRole = discoverText("Pelanggan", "Customer", "顾客"),
    goals = listOf(
        discoverText("Pesan satu hidangan", "Order a dish", "点一份菜"),
        discoverText("Minta secangkir teh", "Ask for a cup of tea", "要一杯茶"),
        discoverText("Tanyakan harganya", "Ask the price", "问价格"),
    ),
    opening = "欢迎光临！这是菜单。您想吃什么？",
    hskLevel = "HSK 1",
)

/** 内存 AiService：线程保存在内存，reply 按 [chunks] 逐块发出（测试用它验证纠正 / 失败 / 目标标记）。 */
internal class FakeAiService(
    private val scenarioList: List<AiScenario> = emptyList(),
    var chunks: List<AiChunk> = emptyList(),
) : AiService {
    override val quota: StateFlow<AiQuota> = MutableStateFlow(AiQuota())
    private val threads = MutableStateFlow<Map<String, List<AiMessage>>>(emptyMap())
    private var seq = 0

    /** 每次 append 的线程 id（验证 free / ask / scenario/<id> 约定）。 */
    val appendedThreads: MutableList<String> = mutableListOf()

    /** 每次 scenarios(courseId) 收到的课程 id。 */
    val requestedCourses: MutableList<String> = mutableListOf()

    /** 最近一次 reply 的上下文。 */
    var lastContext: AiContext? = null

    override fun reply(history: List<AiMessage>, context: AiContext): Flow<AiChunk> = flow {
        lastContext = context
        chunks.forEach { emit(it) }
    }

    override fun explain(step: Step, response: JsonObject?, answerText: String?, context: AiContext): Flow<AiChunk> =
        flow { emit(AiChunk.Done) }

    override suspend fun scenarios(courseId: String): List<AiScenario> {
        requestedCourses += courseId
        return scenarioList
    }

    override fun thread(threadId: String): Flow<List<AiMessage>> = threads.map { it[threadId].orEmpty() }

    override suspend fun append(threadId: String, message: AiMessage) {
        appendedThreads += threadId
        val normalized = message.copy(
            id = message.id.ifBlank { "m-${DISCOVER_NOW}-${seq++}" },
            atMs = if (message.atMs > 0) message.atMs else DISCOVER_NOW + seq,
        )
        threads.value = threads.value + (threadId to (threads.value[threadId].orEmpty() + normalized).sortedBy { it.atMs })
    }

    override suspend fun clearThread(threadId: String) {
        threads.value = threads.value - threadId
    }

    override suspend fun readingText(context: AiContext, knownWords: List<String>): AiText? = null
}

/** 内容流仓库：可注入 feed，或让 feed() 抛异常验证降级。 */
internal class FakeExploreRepository(
    private val feed: ExploreFeed,
    private val fail: Boolean = false,
) : ExploreRepository {
    override suspend fun feed(): ExploreFeed {
        if (fail) error("explore feed failed")
        return feed
    }
}

/** 对话页测试用的 Clock（固定时间，消息 id 由 FakeAiService 补齐）。 */
internal val DiscoverClock: Clock = Clock { DISCOVER_NOW }

/** 对话页的 route：默认 free，可换成 ask / scenario。 */
internal fun chatRoute(thread: String = "free", scenarioId: String? = null): Route.AiChatRoute =
    Route.AiChatRoute(thread = thread, scenarioId = scenarioId)
