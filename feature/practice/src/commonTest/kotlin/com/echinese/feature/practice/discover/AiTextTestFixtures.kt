package com.echinese.feature.practice.discover

import com.echinese.core.data.ai.MockReadingTexts
import com.echinese.core.data.api.AiService
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.model.Langs
import com.echinese.core.model.ai.AiChunk
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiQuota
import com.echinese.core.model.ai.AiScenario
import com.echinese.core.model.ai.AiText
import com.echinese.core.model.play.Step
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.study.PlacementResult
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.model.study.WeeklyPlan
import com.echinese.core.model.study.WeeklyReport
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.SyllabusLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.JsonObject

/*
 * C-2 AI 课文测试数据：不联网、不读文件。
 * AiTextModel 只依赖 StudyRepository（学过的词）、SyllabusRepository（考点汉字）、AiService 与 AudioPlayer，
 * 这里各给一个最小假实现；音频用 core:platform 的 FakeAudioPlayer（记录播放的 url）。
 */

internal fun aiTextGoal(level: Int = 3): Goal = Goal(level = level, purposes = listOf(Purpose.EXAM))

internal fun aiTextUserSettings(): UserSettings =
    UserSettings(currentCourseId = "hsk3", explainLang = Langs.ID)

/** 一次 readingText 调用：上下文 + 学过的词，便于断言 Model 传了什么。 */
internal data class ReadingCall(val context: AiContext, val knownWords: List<String>)

/** 按顺序返回给定课文；用完后一直返回最后一篇（null 表示离线 / 失败）。 */
internal class FakeReadingAiService(
    private val texts: List<AiText?>,
    private val curated: List<AiText> = listOf(MockReadingTexts.forLevel(1, Langs.ID)),
) : AiService {
    override val quota: StateFlow<AiQuota> = MutableStateFlow(AiQuota())
    val readingCalls: MutableList<ReadingCall> = mutableListOf()
    private var next = 0

    override suspend fun readingText(context: AiContext, knownWords: List<String>): AiText? {
        readingCalls += ReadingCall(context, knownWords)
        val text = texts.getOrNull(next) ?: texts.lastOrNull()
        next += 1
        return text
    }

    override suspend fun curatedTexts(context: AiContext): List<AiText> = curated

    override fun reply(history: List<AiMessage>, context: AiContext): Flow<AiChunk> = flowOf(AiChunk.Done)

    override fun explain(step: Step, response: JsonObject?, answerText: String?, context: AiContext): Flow<AiChunk> =
        flowOf(AiChunk.Done)

    override suspend fun scenarios(courseId: String): List<AiScenario> = emptyList()

    override fun thread(threadId: String): Flow<List<AiMessage>> = flowOf(emptyList())

    override suspend fun append(threadId: String, message: AiMessage) = Unit

    override suspend fun clearThread(threadId: String) = Unit
}

/** 学习记录：只实现 goal / knowledgeStates，其余方法在 C-2 不会调用。 */
internal class FakeAiTextStudy(
    private val goalState: MutableStateFlow<Goal?>,
    private val states: Map<String, KnowledgeState>,
    private val statesError: Throwable? = null,
) : StudyRepository {
    override fun goal(): StateFlow<Goal?> = goalState

    override suspend fun setGoal(goal: Goal) {
        goalState.value = goal
    }

    override suspend fun submitPlacement(paperId: String, attempts: List<Attempt>): PlacementResult =
        error("not used")

    override suspend fun lastPlacement(): PlacementResult? = null

    override suspend fun record(attempts: List<Attempt>): List<KnowledgeState> = emptyList()

    override suspend fun completeSection(lessonId: String, sectionKind: String, correctRate: Double?): LessonProgress =
        error("not used")

    override fun lessonProgress(courseId: String): Flow<List<LessonProgress>> = flowOf(emptyList())

    override suspend fun submitPaper(
        paperId: String,
        attempts: List<Attempt>,
        startedAt: Long,
        finishedAt: Long,
    ): PaperResult = error("not used")

    override fun knowledgeStates(): Flow<Map<String, KnowledgeState>> {
        statesError?.let { throw it }
        return flowOf(states)
    }

    override suspend fun setFamiliar(pointId: String, familiar: Boolean) = Unit

    override fun scoreEstimate(): Flow<ScoreEstimate?> = flowOf(null)

    override suspend fun scoreHistory(from: String, to: String): List<ScoreEstimate> = emptyList()

    override suspend fun today(date: String): TodayPlan = error("not used")

    override suspend fun weeklyPlan(): WeeklyPlan = error("not used")

    override suspend fun dailySummaries(from: String, to: String): DailySummaries = error("not used")

    override suspend fun weeklyReport(week: String): WeeklyReport = error("not used")

    override fun favorites(): Flow<Set<String>> = flowOf(emptySet())

    override suspend fun setFavorite(pointId: String, on: Boolean) = Unit
}

/** 考纲：pointsByIds 按 id 返回，找不到的跳过（与真实实现的约定一致）。 */
internal class FakeAiTextSyllabus(private val points: List<KnowledgePoint>) : SyllabusRepository {
    override suspend fun levels(): List<SyllabusLevel> = emptyList()

    override fun points(level: Int, kind: String?): Flow<List<KnowledgePoint>> =
        flowOf(points.filter { it.level == level && (kind == null || it is KnowledgePoint.Word) })

    override suspend fun point(pointId: String): KnowledgePoint? = points.firstOrNull { it.id == pointId }

    override suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint> =
        ids.mapNotNull { id -> points.firstOrNull { it.id == id } }

    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> = emptyList()
}
