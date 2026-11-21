package com.echinese.core.data.study

import com.echinese.core.data.api.CourseRepositoryV2
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.model.EJson
import com.echinese.core.model.v2.Attempt
import com.echinese.core.model.v2.DailySummaries
import com.echinese.core.model.v2.Goal
import com.echinese.core.model.v2.KnowledgeState
import com.echinese.core.model.v2.LessonProgress
import com.echinese.core.model.v2.LessonState
import com.echinese.core.model.v2.PaperResult
import com.echinese.core.model.v2.PlacementResult
import com.echinese.core.model.v2.ScoreEstimate
import com.echinese.core.model.v2.SectionKind
import com.echinese.core.model.v2.TodayPlanV2
import com.echinese.core.model.v2.WeeklyPlan
import com.echinese.core.model.v2.WeeklyReport
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/*
 * V-03：StudyRepository 的本机实现（第一部分）。
 *
 * - 作答写 attempt 表（[StudyStore]），掌握度从本机作答现算，知识库、课页、预计分数都吃这口数据；
 * - 目标 / 已熟悉 / 收藏 / 每课环节进度存 kv（JSON）；
 * - 预计分数、今日 / 周计划、每日汇总、周报、定级、交卷由 V-04 补，本卡先返回空结构（不是 TODO）。
 *
 * 流在每次 write 后统一 +1 revision 并重新读库，界面订阅到的是最新数据；
 * 没有注入 scope，所以用冷流（每次订阅重新读一次，代价是一次小表扫描）。
 */

class LocalStudyRepository(
    private val store: StudyStore,
    private val courses: CourseRepositoryV2,
    private val clock: Clock = defaultStudyClock(),
) : StudyRepository {

    /** 本机学习数据每变化一次 +1：知识状态、课进度的流据此重算。 */
    private val revision = MutableStateFlow(0L)

    /** 串行化 kv 的读改写，避免连续两次修改互相覆盖。 */
    private val lock = Mutex()

    private val _goal = MutableStateFlow(loadGoal())
    private val _familiar = MutableStateFlow(loadStrings(KEY_FAMILIAR))
    private val _favorites = MutableStateFlow(loadStrings(KEY_FAVORITES))

    // ── 目标 ──

    override fun goal(): StateFlow<Goal?> = _goal.asStateFlow()

    override suspend fun setGoal(goal: Goal) {
        lock.withLock {
            store.put(KEY_GOAL, EJson.encodeToString(Goal.serializer(), goal))
            _goal.value = goal
        }
    }

    // ── 作答与掌握度 ──

    override suspend fun record(attempts: List<Attempt>): List<KnowledgeState> {
        if (attempts.isEmpty()) return emptyList()
        attempts.forEach { store.put(it) }
        bumpRevision()
        // 返回受影响考点的新状态（课完成页「掌握 +x」）；只写了跳过 / 展示类的作答时可能为空。
        val states = computeStates()
        return attempts.flatMap { it.pointIds }.distinct().mapNotNull { states[it] }
    }

    override fun knowledgeStates(): Flow<Map<String, KnowledgeState>> =
        revision.map { computeStates() }.distinctUntilChanged()

    override suspend fun setFamiliar(pointId: String, familiar: Boolean) {
        val changed = lock.withLock {
            val current = _familiar.value
            val updated = if (familiar) current + pointId else current - pointId
            if (updated == current) {
                false
            } else {
                _familiar.value = updated
                store.put(KEY_FAMILIAR, encodeStrings(updated))
                true
            }
        }
        if (changed) bumpRevision()
    }

    // ── 课进度 ──

    override suspend fun completeSection(lessonId: String, sectionKind: String, correctRate: Double?): LessonProgress {
        val updated = lock.withLock {
            val current = loadLessonProgress(lessonId) ?: LessonProgress(lessonId = lessonId)
            val sectionsDone = current.sectionsDone.toMutableList()
            if (sectionKind.isNotEmpty() && sectionKind !in sectionsDone) sectionsDone += sectionKind

            val allDone = SectionKind.ALL.all { it in sectionsDone }
            val state = when {
                allDone -> LessonState.DONE
                sectionsDone.isEmpty() -> LessonState.AVAILABLE
                else -> LessonState.IN_PROGRESS
            }
            // 星级只看该课 quiz 环节的首轮正确率，只升不降；quiz 还没完成时保持原值（初始 0）。
            val stars = if (sectionKind == SectionKind.QUIZ && correctRate != null) {
                maxOf(current.stars, starsFor(correctRate))
            } else {
                current.stars
            }
            val progress = current.copy(
                sectionsDone = sectionsDone,
                stars = stars,
                state = state,
                completedAt = if (allDone) current.completedAt ?: clock.nowMs() else null,
            )
            store.put(lessonProgressKey(lessonId), EJson.encodeToString(LessonProgress.serializer(), progress))
            progress
        }
        bumpRevision()
        return updated
    }

    override fun lessonProgress(courseId: String): Flow<List<LessonProgress>> =
        revision.map { loadCourseProgress(courseId) }.distinctUntilChanged()

    // ── 收藏 ──

    override fun favorites(): Flow<Set<String>> = _favorites.asStateFlow()

    override suspend fun setFavorite(pointId: String, on: Boolean) {
        lock.withLock {
            val current = _favorites.value
            val updated = if (on) current + pointId else current - pointId
            if (updated == current) return@withLock
            _favorites.value = updated
            store.put(KEY_FAVORITES, encodeStrings(updated))
        }
    }

    // ── 以下由 V-04 实现：先返回空结构（不能用 TODO 占位，界面在过渡期也要能渲染） ──

    override suspend fun submitPlacement(paperId: String, attempts: List<Attempt>): PlacementResult =
        PlacementResult(
            estimate = ScoreEstimate(level = _goal.value?.level ?: 0, total = 0.0, totalMax = 0.0),
            startLessonId = _goal.value?.startLessonId.orEmpty(),
        )

    override suspend fun lastPlacement(): PlacementResult? = null

    override suspend fun submitPaper(
        paperId: String,
        attempts: List<Attempt>,
        startedAt: Long,
        finishedAt: Long,
    ): PaperResult = PaperResult(paperId = paperId, total = 0.0, atMs = finishedAt)

    override fun scoreEstimate(): Flow<ScoreEstimate?> = flowOf(null)

    override suspend fun scoreHistory(from: String, to: String): List<ScoreEstimate> = emptyList()

    override suspend fun today(date: String): TodayPlanV2 = TodayPlanV2(date = date, minutes = 0)

    override suspend fun weeklyPlan(): WeeklyPlan = WeeklyPlan()

    override suspend fun dailySummaries(from: String, to: String): DailySummaries = DailySummaries()

    override suspend fun weeklyReport(week: String): WeeklyReport = WeeklyReport(week = week)

    // ── 内部 ──

    private fun bumpRevision() {
        revision.update { it + 1 }
    }

    private fun computeStates(): Map<String, KnowledgeState> =
        knowledgeStates(store.all(), _familiar.value, clock.nowMs())

    /** 课程大纲里每课一条；没有存过进度的课是 available（解锁规则由服务端 / 界面判断）。 */
    private suspend fun loadCourseProgress(courseId: String): List<LessonProgress> =
        courses.outline(courseId).units
            .flatMap { it.lessons }
            .map { outline -> loadLessonProgress(outline.id) ?: LessonProgress(lessonId = outline.id) }

    private fun loadLessonProgress(lessonId: String): LessonProgress? {
        val raw = store.get(lessonProgressKey(lessonId)) ?: return null
        return runCatching { EJson.decodeFromString(LessonProgress.serializer(), raw) }.getOrNull()
    }

    private fun loadGoal(): Goal? {
        val raw = store.get(KEY_GOAL) ?: return null
        return runCatching { EJson.decodeFromString(Goal.serializer(), raw) }.getOrNull()
    }

    private fun loadStrings(key: String): Set<String> {
        val raw = store.get(key) ?: return emptySet()
        return runCatching {
            EJson.decodeFromString(ListSerializer(String.serializer()), raw).toSet()
        }.getOrDefault(emptySet())
    }

    private fun encodeStrings(values: Collection<String>): String =
        EJson.encodeToString(ListSerializer(String.serializer()), values.sorted())

    private fun lessonProgressKey(lessonId: String) = LESSON_PROGRESS_PREFIX + lessonId

    /** 星级规则（docs/sop/09-一课的详细设计.md 完成页）：≥ 90% 三星、≥ 70% 两星、其余一星。 */
    private fun starsFor(correctRate: Double): Int = when {
        correctRate >= 0.9 -> 3
        correctRate >= 0.7 -> 2
        else -> 1
    }

    private companion object {
        const val KEY_GOAL = "study.goal"
        const val KEY_FAMILIAR = "study.familiar"
        const val KEY_FAVORITES = "study.favorites"
        const val LESSON_PROGRESS_PREFIX = "study.lesson_progress/"
    }
}

/** 默认时钟只用于没有平台服务的单测 / 预览；生产环境由壳注入。 */
internal fun defaultStudyClock(): Clock = Clock { kotlin.time.Clock.System.now().toEpochMilliseconds() }
