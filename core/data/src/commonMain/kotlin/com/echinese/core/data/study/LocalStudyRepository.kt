package com.echinese.core.data.study

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.data.dataIoDispatcher
import com.echinese.core.model.EJson
import com.echinese.core.model.learn.LearnLessonProgress
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.study.PlacementResult
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.model.study.WeeklyPlan
import com.echinese.core.model.study.WeeklyReport
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone

/*
 * StudyRepository 的本机实现（V-03 基础 + V-04 预计分数 / 计划 / 记录 / 定级 / 交卷）。
 *
 * - 作答写 attempt 表，掌握度从本机作答现算；知识库、课页、预计分数都吃这口数据；
 * - 目标 / 已熟悉 / 收藏 / 每课环节进度 / 环节完成时间 / 预计分数快照存 kv（JSON）；
 * - 预计分数、今日计划、周计划、每日汇总、周报都是本机估算，结构与服务端一致；
 *   每次重算都覆盖当天快照（score:<yyyy-MM-dd>），作为提分曲线与周报的来源；
 * - 内容读取与缓存见 [StudyContentLoader]；日期按注入的 [zone]，[clock] 只管快照与「今天」；
 * - P1-13：所有 store / SQLite 读写与 Flow.map 都在注入的 [io] 上，主线程不做 SQLite IO。
 */

class LocalStudyRepository(
    internal val store: StudyStore,
    internal val courses: CourseRepository,
    internal val syllabus: SyllabusRepository,
    internal val clock: Clock = defaultStudyClock(),
    internal val zone: TimeZone = TimeZone.currentSystemDefault(),
    internal val io: CoroutineDispatcher = dataIoDispatcher(),
    /** 启动时在后台读初始快照的作用域；null 表示构造时同步读（单测 / 预览）。 */
    scope: CoroutineScope? = null,
) : PaperDraftRepository(store, io), PaperHistory, LessonProgressMerger {

    /** 本机学习数据每变化一次 +1：知识状态、预计分数、课进度的流据此重算。 */
    private val revision = MutableStateFlow(0L)

    /** 串行化 kv 的读改写，避免连续两次修改互相覆盖。 */
    internal val lock = Mutex()

    internal val content = StudyContentLoader(store, courses, syllabus)

    /** ⑤：目标 / 已熟悉 / 收藏 / 环节记录的缓存带版本号，reload 与写入并发时旧版本不会覆盖新版本。 */
    internal val cache = StudyCache(if (scope == null) readSnapshot() else StudyCacheSnapshot())
    private val readyFlow = MutableStateFlow(scope == null)

    /** 启动快照是否已读完（App 等它为 true 再决定首次引导，避免把「还没读完」当成没有目标）。 */
    val ready: StateFlow<Boolean> = readyFlow

    init {
        // 学习数据也可能由同进程内的其它写入方改动（演示数据工具直接写 store）；
        // 收到通知后从 store 重新读目标 / 收藏 / 环节记录，并让依赖作答的流重算。
        store.observe { reloadFromStore() }
        if (scope != null) scope.launch { loadInitial() }
    }

    private fun readSnapshot(): StudyCacheSnapshot = StudyCacheSnapshot(
        goal = loadGoal(store),
        familiar = loadStrings(store, KEY_FAMILIAR),
        favorites = loadStrings(store, KEY_FAVORITES),
        sectionLog = loadSectionLog(store),
    )

    private fun reloadFromStore() {
        // ⑤：reload 是 observe 的同步回调，不能挂起去拿 lock。先领版本号再读 store；
        // 读的过程中若 setGoal 等已写入更新的版本，这次读到的旧值会被 replace 丢弃。
        val version = cache.nextVersion()
        cache.replace(version, readSnapshot())
        bumpRevision()
    }

    private suspend fun loadInitial() {
        val version = cache.nextVersion()
        val snapshot = try {
            withContext(io) { readSnapshot() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            StudyCacheSnapshot()
        }
        cache.replace(version, snapshot)
        bumpRevision()
        readyFlow.value = true
    }

    // ── 目标 ──

    override fun goal(): StateFlow<Goal?> = cache.goalFlow

    override suspend fun setGoal(goal: Goal) = withContext(io) {
        lock.withLock {
            val version = cache.nextVersion()
            store.put(KEY_GOAL, EJson.encodeToString(Goal.serializer(), goal))
            cache.update(version) { it.copy(goal = goal) }
            bumpRevision()
        }
    }

    // ── 作答与掌握度 ──

    override suspend fun record(attempts: List<Attempt>): List<KnowledgeState> = withContext(io) {
        if (attempts.isEmpty()) return@withContext emptyList()
        store.transaction { attempts.forEach { store.put(it) } }
        bumpRevision()
        // 返回受影响考点的新状态（课完成页「掌握 +x」）；只写了跳过 / 展示类的作答时可能为空。
        val states = computeStates()
        attempts.flatMap { it.pointIds }.distinct().mapNotNull { states[it] }
    }

    override fun knowledgeStates(): Flow<Map<String, KnowledgeState>> =
        revision.map { computeStates() }.distinctUntilChanged().flowOn(io)

    override fun hasAttempts(): Flow<Boolean> =
        revision.map { store.all().isNotEmpty() }.distinctUntilChanged().flowOn(io)

    override suspend fun setFamiliar(pointId: String, familiar: Boolean) {
        val changed = withContext(io) {
            lock.withLock {
                val current = cache.familiar
                val updated = if (familiar) current + pointId else current - pointId
                if (updated == current) {
                    false
                } else {
                    val version = cache.nextVersion()
                    store.put(KEY_FAMILIAR, encodeStrings(updated))
                    cache.update(version) { it.copy(familiar = updated) }
                    true
                }
            }
        }
        if (changed) bumpRevision()
    }

    // ── 课进度 ──

    override suspend fun completeSection(lessonId: String, sectionKind: String, correctRate: Double?): LessonProgress =
        withContext(io) {
            val now = clock.nowMs()
            val updated = lock.withLock {
                val current = loadLessonProgress(store, lessonId) ?: LessonProgress(lessonId = lessonId)
                val sectionsDone = current.sectionsDone.toMutableList()
                val newSection = sectionKind.isNotEmpty() && sectionKind !in sectionsDone
                if (newSection) sectionsDone += sectionKind

                // 本课的环节按大纲算：后端课的环节 kind 是 se_…，不是固定五种。
                val allDone = current.state == LessonStatus.DONE || requiredSections(lessonId).all { it in sectionsDone }
                // P0-7：DONE 单调——远端合并只补了完成时间（不补 sectionsDone），再完成任一环节不能回退。
                val state = when {
                    current.state == LessonStatus.DONE || allDone -> LessonStatus.DONE
                    sectionsDone.isEmpty() -> LessonStatus.AVAILABLE
                    else -> LessonStatus.IN_PROGRESS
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
                    completedAt = if (state == LessonStatus.DONE) current.completedAt ?: now else null,
                )
                // 课进度与环节记录同一事务写入，只触发一次学习数据通知。
                store.transaction {
                    saveLessonProgress(store, progress)
                    if (newSection) rememberSectionCompletion(lessonId, sectionKind, now)
                }
                progress
            }
            bumpRevision()
            updated
        }

    /**
     * 这节课大纲里的环节 kind（按大纲顺序）；本地演示课 / 旧内容的大纲没写环节，
     * 或大纲取不到、课不在大纲里时回退固定的 5 个环节。
     */
    private suspend fun requiredSections(lessonId: String): List<String> {
        val summaries = tryOrNull { courses.courses() }.orEmpty()
        for (summary in summaries.distinctBy { it.id }) {
            val outline = tryOrNull { courses.outline(summary.id) } ?: continue
            val lesson = outline.units
                .flatMap { it.lessons }
                .firstOrNull { it.id == lessonId }
                ?: continue
            val kinds = lesson.sections.map { it.kind }.filter { it.isNotBlank() }.distinct()
            if (kinds.isNotEmpty()) return kinds
        }
        return SectionKind.ALL
    }

    override fun lessonProgress(courseId: String): Flow<List<LessonProgress>> =
        revision.map { content.courseProgress(courseId) }.distinctUntilChanged().flowOn(io)

    /** 远端课级进度：只补「已完成」，不覆盖本地已有完成时间（CT-3 第 ④ 条）。 */
    override suspend fun mergeCompleted(progress: List<LearnLessonProgress>) {
        if (progress.isEmpty()) return
        val changed = withContext(io) {
            lock.withLock {
                var any = false
                store.transaction {
                    for (remote in progress) {
                        if (mergeCompletedProgress(store, remote)) any = true
                    }
                }
                any
            }
        }
        if (changed) bumpRevision()
    }

    // ── 收藏 ──

    override fun favorites(): Flow<Set<String>> = cache.favoritesFlow

    override suspend fun setFavorite(pointId: String, on: Boolean) = withContext(io) {
        lock.withLock {
            val current = cache.favorites
            val updated = if (on) current + pointId else current - pointId
            if (updated == current) return@withLock
            val version = cache.nextVersion()
            store.put(KEY_FAVORITES, encodeStrings(updated))
            cache.update(version) { it.copy(favorites = updated) }
        }
    }

    // ── 定级 / 交卷 / 计划 / 报告（实现在 LocalStudyRepositoryReports.kt，主文件保持在 400 行以内） ──

    override suspend fun submitPlacement(paperId: String, attempts: List<Attempt>): PlacementResult =
        submitPlacementReport(paperId, attempts)

    override suspend fun lastPlacement(): PlacementResult? = lastPlacementReport()

    override suspend fun submitPaper(
        paperId: String,
        attempts: List<Attempt>,
        startedAt: Long,
        finishedAt: Long,
    ): PaperResult = submitPaperReport(paperId, attempts, startedAt, finishedAt)

    /** 该卷最近 [limit] 次成绩（报告页的「上次」）；最新在前，没交过卷时为空。 */
    override suspend fun results(paperId: String, limit: Int): List<PaperResult> = paperResults(paperId, limit)

    // ── 预计分数 ──

    override fun scoreEstimate(): Flow<ScoreEstimate?> =
        combine(revision, cache.goalFlow) { _, goal -> goal }
            .map { goal -> goal?.let { currentEstimate(it) } }
            .distinctUntilChanged()
            .flowOn(io)

    override suspend fun scoreHistory(from: String, to: String): List<ScoreEstimate> = scoreHistoryReport(from, to)

    // ── 今日 / 本周 / 记录 ──

    override suspend fun today(date: String): TodayPlan = todayReport(date)

    override suspend fun weeklyPlan(): WeeklyPlan = weeklyPlanReport()

    override suspend fun dailySummaries(from: String, to: String): DailySummaries = dailySummariesReport(from, to)

    override suspend fun weeklyReport(week: String): WeeklyReport = weeklyReportReport(week)

    private fun bumpRevision() {
        revision.update { it + 1 }
    }
}

/** 默认时钟只用于没有平台服务的单测 / 预览；生产环境由壳注入。 */
internal fun defaultStudyClock(): Clock = Clock { kotlin.time.Clock.System.now().toEpochMilliseconds() }
