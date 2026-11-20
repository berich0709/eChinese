package com.echinese.feature.ai.home

import com.echinese.core.data.ai.MockAiService
import com.echinese.core.data.api.AiService
import com.echinese.core.data.api.LearningRepository
import com.echinese.core.data.mock.MockSettingsRepository
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.ai.AiAdvice
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.learning.ItemRef
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.learning.ProgressSnapshot
import com.echinese.core.model.learning.ReviewQueue
import com.echinese.core.model.score.ScoreUpdate
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** 学习页「AI 今日建议」：按天缓存、进度变化刷新、离线只隐藏 AI 标记。 */
class AdviceModelTest {
    private val now = 1_795_600_000_000L
    private val dayMs = 24L * 60 * 60 * 1000
    private val zone = TimeZone.UTC

    @Test
    fun 同一天进度不变只请求一次() = runTest {
        val learning = FakeLearning(snapshot(minutesToday = 2))
        val ai = CountingAi()
        val settings = settings()
        val cache = AdviceCache()
        val clock = FakeClock(now)

        val first = AdviceModel(ai, learning, settings, clock, MutableStateFlow(true), cache, zone)
        backgroundScope.launch { first.observe() }
        runCurrent()
        advanceUntilIdle()
        assertEquals(1, ai.adviceCalls)

        // 离开学习 Tab 再回来：模型重建但模块缓存还在，同一天不再请求。
        val second = AdviceModel(ai, learning, settings, clock, MutableStateFlow(true), cache, zone)
        backgroundScope.launch { second.observe() }
        runCurrent()
        advanceUntilIdle()
        assertEquals(1, ai.adviceCalls)
        assertEquals(first.state.value.advice, second.state.value.advice)
    }

    @Test
    fun 完成一课后进度变化会刷新() = runTest {
        val learning = FakeLearning(snapshot(minutesToday = 2))
        val ai = CountingAi()
        val model = newModel(ai, learning)

        backgroundScope.launch { model.observe() }
        runCurrent()
        advanceUntilIdle()
        assertEquals(1, ai.adviceCalls)
        assertFalse(model.state.value.loading)
        val before = model.state.value.advice

        learning.snapshots.value = snapshot(minutesToday = 12)
        runCurrent()

        assertEquals(2, ai.adviceCalls)
        assertNotEquals(before, model.state.value.advice)
    }

    @Test
    fun 同一天的其他设置变化不会重复请求() = runTest {
        val learning = FakeLearning(snapshot(minutesToday = 2))
        val ai = CountingAi()
        val settings = settings()
        val model = AdviceModel(ai, learning, settings, FakeClock(now), MutableStateFlow(true), AdviceCache(), zone)

        backgroundScope.launch { model.observe() }
        runCurrent()
        advanceUntilIdle()
        assertEquals(1, ai.adviceCalls)

        settings.update { it.copy(uiLang = Langs.EN) }
        runCurrent()

        assertEquals(1, ai.adviceCalls)
        assertEquals(Langs.EN, model.state.value.lang)
    }

    @Test
    fun 第二天会重新请求() = runTest {
        val learning = FakeLearning(snapshot(minutesToday = 2))
        val ai = CountingAi()
        val settings = settings()
        val clock = FakeClock(now)
        val model = AdviceModel(ai, learning, settings, clock, MutableStateFlow(true), AdviceCache(), zone)

        backgroundScope.launch { model.observe() }
        runCurrent()
        advanceUntilIdle()
        assertEquals(1, ai.adviceCalls)

        settings.update { it.copy(uiLang = Langs.EN) }
        runCurrent()
        assertEquals(1, ai.adviceCalls)

        clock.now += dayMs
        settings.update { it.copy(uiLang = Langs.ZH) }
        runCurrent()

        assertEquals(2, ai.adviceCalls)
        assertEquals(Langs.ZH, model.state.value.lang)
    }

    @Test
    fun 离线只隐藏标记不重复请求且仍有本地建议() = runTest {
        val learning = FakeLearning(snapshot(minutesToday = 2))
        val ai = CountingAi()
        val online = MutableStateFlow(true)
        val model = AdviceModel(ai, learning, settings(), FakeClock(now), online, AdviceCache(), zone)

        backgroundScope.launch { model.observe() }
        runCurrent()
        advanceUntilIdle()
        assertEquals(1, ai.adviceCalls)
        assertTrue(model.state.value.online)

        online.value = false
        runCurrent()

        assertEquals(1, ai.adviceCalls)
        assertFalse(model.state.value.online)
        assertTrue(model.state.value.advice != null)
    }

    @Test
    fun 文案三语一致() {
        assertTrue(AdviceStrings.problems().isEmpty(), AdviceStrings.problems().toString())
    }

    private fun newModel(ai: AiService, learning: LearningRepository): AdviceModel =
        AdviceModel(ai, learning, settings(), FakeClock(now), MutableStateFlow(true), AdviceCache(), zone)

    private fun settings() = MockSettingsRepository(
        UserSettings(uiLang = Langs.ID, explainLang = Langs.ID, currentCourseId = "hsk1"),
    )

    private fun snapshot(
        minutesToday: Int,
        dailyGoalMinutes: Int = 10,
        reviewDue: Int = 0,
        completion: Float = 0.2f,
    ): ProgressSnapshot = ProgressSnapshot(
        courseId = "hsk1",
        dailyGoalMinutes = dailyGoalMinutes,
        minutesToday = minutesToday,
        reviewDue = reviewDue,
        completion = completion,
    )
}

/** 记录 advice 被调用几次；其余行为转发给真实的 Mock 服务。 */
private class CountingAi(
    private val delegate: AiService = MockAiService(MutableStateFlow(true), FakeClock()),
) : AiService by delegate {
    var adviceCalls = 0
        private set

    override suspend fun advice(courseId: String, snapshot: ProgressSnapshot, context: AiContext): AiAdvice {
        adviceCalls++
        return delegate.advice(courseId, snapshot, context)
    }
}

/** 只驱动进度流的仓库；建议卡片不碰其它方法。 */
private class FakeLearning(initial: ProgressSnapshot) : LearningRepository {
    val snapshots = MutableStateFlow(initial)

    override suspend fun record(event: LearningEvent) = Unit

    override fun progress(courseId: String): StateFlow<ProgressSnapshot> = snapshots

    override fun reviewQueue(): Flow<ReviewQueue> = flowOf(ReviewQueue())

    override suspend fun practiceLesson(source: String): Lesson = Lesson("practice-$source", steps = emptyList())

    override fun wrongBook(): Flow<List<ItemRef>> = flowOf(emptyList())

    override fun wordBook(): Flow<List<ItemRef>> = flowOf(emptyList())

    override suspend fun addWord(item: ItemRef) = Unit

    override fun scoreUpdates(): Flow<ScoreUpdate> = emptyFlow()
}
