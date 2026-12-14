package com.echinese.core.data.study

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.model.EJson
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.AttemptSource
import com.echinese.core.model.learn.LearnLessonProgress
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlin.math.roundToInt

/*
 * StudyRepository 的本机实现（V-03 基础 + V-04 预计分数 / 计划 / 记录 / 定级 / 交卷）。
 *
 * - 作答写 attempt 表，掌握度从本机作答现算；知识库、课页、预计分数都吃这口数据；
 * - 目标 / 已熟悉 / 收藏 / 每课环节进度 / 环节完成时间 / 预计分数快照存 kv（JSON）；
 * - 预计分数、今日计划、周计划、每日汇总、周报都是本机估算，结构与服务端一致；
 *   每次重算都覆盖当天快照（score:<yyyy-MM-dd>），作为提分曲线与周报的来源；
 * - 内容读取与缓存见 [StudyContentLoader]；日期按注入的 [zone]，[clock] 只管快照与「今天」。
 */

class LocalStudyRepository(
    private val store: StudyStore,
    private val courses: CourseRepository,
    private val syllabus: SyllabusRepository,
    private val clock: Clock = defaultStudyClock(),
    private val zone: TimeZone = TimeZone.currentSystemDefault(),
) : StudyRepository, PaperHistory, LessonProgressMerger {

    /** 本机学习数据每变化一次 +1：知识状态、预计分数、课进度的流据此重算。 */
    private val revision = MutableStateFlow(0L)

    /** 串行化 kv 的读改写，避免连续两次修改互相覆盖。 */
    private val lock = Mutex()

    private val content = StudyContentLoader(store, courses, syllabus)

    /** ⑤：目标 / 已熟悉 / 收藏 / 环节记录的缓存带版本号，reload 与写入并发时旧版本不会覆盖新版本。 */
    private val cache = StudyCache(
        StudyCacheSnapshot(
            goal = loadGoal(store), familiar = loadStrings(store, KEY_FAMILIAR),
            favorites = loadStrings(store, KEY_FAVORITES), sectionLog = loadSectionLog(store),
        ),
    )

    init {
        // 学习数据也可能由同进程内的其它写入方改动（演示数据工具直接写 store）；
        // 收到通知后从 store 重新读目标 / 收藏 / 环节记录，并让依赖作答的流重算。
        store.observe { reloadFromStore() }
    }

    private fun reloadFromStore() {
        // ⑤：reload 是 observe 的同步回调，不能挂起去拿 lock。先领版本号再读 store；
        // 读的过程中若 setGoal 等已写入更新的版本，这次读到的旧值会被 replace 丢弃。
        val version = cache.nextVersion()
        val goal = loadGoal(store)
        val familiar = loadStrings(store, KEY_FAMILIAR)
        val favorites = loadStrings(store, KEY_FAVORITES)
        val sectionLog = loadSectionLog(store)
        cache.replace(
            version,
            StudyCacheSnapshot(goal = goal, familiar = familiar, favorites = favorites, sectionLog = sectionLog),
        )
        bumpRevision()
    }

    // ── 目标 ──

    override fun goal(): StateFlow<Goal?> = cache.goalFlow

    override suspend fun setGoal(goal: Goal) {
        lock.withLock {
            val version = cache.nextVersion()
            store.put(KEY_GOAL, EJson.encodeToString(Goal.serializer(), goal))
            cache.update(version) { it.copy(goal = goal) }
            bumpRevision()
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

    override fun knowledgeStates(): Flow<Map<String, KnowledgeState>> = revision.map { computeStates() }.distinctUntilChanged()

    override fun hasAttempts(): Flow<Boolean> = revision.map { store.all().isNotEmpty() }.distinctUntilChanged()

    override suspend fun setFamiliar(pointId: String, familiar: Boolean) {
        val changed = lock.withLock {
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
        if (changed) bumpRevision()
    }

    // ── 课进度 ──

    override suspend fun completeSection(lessonId: String, sectionKind: String, correctRate: Double?): LessonProgress {
        val now = clock.nowMs()
        val updated = lock.withLock {
            val current = loadLessonProgress(store, lessonId) ?: LessonProgress(lessonId = lessonId)
            val sectionsDone = current.sectionsDone.toMutableList()
            if (sectionKind.isNotEmpty() && sectionKind !in sectionsDone) {
                sectionsDone += sectionKind
                rememberSectionCompletion(lessonId, sectionKind, now)
            }

            val allDone = SectionKind.ALL.all { it in sectionsDone }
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
            saveLessonProgress(store, progress)
            progress
        }
        bumpRevision()
        return updated
    }

    override fun lessonProgress(courseId: String): Flow<List<LessonProgress>> =
        revision.map { content.courseProgress(courseId) }.distinctUntilChanged()

    /** 远端课级进度：只补「已完成」，不覆盖本地已有完成时间（CT-3 第 ④ 条）。 */
    override suspend fun mergeCompleted(progress: List<LearnLessonProgress>) {
        if (progress.isEmpty()) return
        val changed = lock.withLock {
            var any = false
            for (remote in progress) {
                if (mergeCompletedProgress(store, remote)) any = true
            }
            any
        }
        if (changed) bumpRevision()
    }

    // ── 收藏 ──

    override fun favorites(): Flow<Set<String>> = cache.favoritesFlow

    override suspend fun setFavorite(pointId: String, on: Boolean) {
        lock.withLock {
            val current = cache.favorites
            val updated = if (on) current + pointId else current - pointId
            if (updated == current) return@withLock
            val version = cache.nextVersion()
            store.put(KEY_FAVORITES, encodeStrings(updated))
            cache.update(version) { it.copy(favorites = updated) }
        }
    }

    // ── 定级 ──

    override suspend fun submitPlacement(paperId: String, attempts: List<Attempt>): PlacementResult {
        val existing = cache.goal
        val paper = tryOrNull { courses.paper(paperId) }
        val level = existing?.level ?: paper?.level ?: DEFAULT_STUDY_LEVEL
        // 快速测试的作答统一标成 placement；Q-06 ⑤：AttemptRecorder 已在播放时按事件写过这些作答
        // （id 不同），这里只用来计算起点课，不再写库，避免题型正确率重复计入。
        val stamped = attempts.map { attempt ->
            attempt.copy(
                context = attempt.context.copy(
                    source = AttemptSource.PLACEMENT,
                    id = attempt.context.id ?: paperId,
                ),
            )
        }

        val judged = stamped.count { it.correct != null }
        val correct = stamped.count { it.correct == true }
        val correctRate = if (judged == 0) 0.0 else correct.toDouble() / judged
        val outline = content.outlineFor(level)
        val startLessonId = placementStartLesson(outline, correctRate >= PLACEMENT_PASS_RATE)
            ?: existing?.startLessonId.orEmpty()
        val goal = (existing ?: Goal(level = level)).copy(startLessonId = startLessonId)
        setGoal(goal)

        val estimate = currentEstimate(goal) ?: emptyEstimateFor(level, content.level(level), localDateString(clock.nowMs(), zone))
        val result = PlacementResult(
            estimate = estimate,
            startLessonId = startLessonId,
            plan = weeklyPlan(),
        )
        lock.withLock { savePlacement(store, result) }
        return result
    }

    override suspend fun lastPlacement(): PlacementResult? = loadPlacement(store)

    // ── 交卷 ──

    override suspend fun submitPaper(
        paperId: String,
        attempts: List<Attempt>,
        startedAt: Long,
        finishedAt: Long,
    ): PaperResult {
        val paper = courses.paper(paperId)
        // Q-06 ⑤：漏答的题补成 correct = false，按卷面题数算正确率。
        val answered = completePaperAttempts(paper, attempts, finishedAt)
        record(answered)
        val totalMax = content.level(paper.level)?.totalMax ?: 0
        val result = computePaperResult(paper, answered, totalMax, finishedAt)
        lock.withLock { savePaperResult(store, paperId, result) }
        return result
    }

    /** 该卷最近 [limit] 次成绩（报告页的「上次」）；最新在前，没交过卷时为空。 */
    override suspend fun results(paperId: String, limit: Int): List<PaperResult> =
        if (limit <= 0) emptyList() else loadPaperResults(store, paperId).take(limit)

    // ── 预计分数 ──

    override fun scoreEstimate(): Flow<ScoreEstimate?> =
        combine(revision, cache.goalFlow) { _, goal -> goal }
            .map { goal -> goal?.let { currentEstimate(it) } }
            .distinctUntilChanged()

    override suspend fun scoreHistory(from: String, to: String): List<ScoreEstimate> {
        val start = parseDate(from) ?: return emptyList()
        val end = parseDate(to) ?: return emptyList()
        return dateRange(start, end).mapNotNull { loadScoreSnapshot(store, it.toString()) }
    }

    // ── 今日 / 本周 / 记录 ──

    override suspend fun today(date: String): TodayPlan {
        val goal = cache.goal
        val outline = content.outlineFor(goal?.level) ?: return TodayPlan(date = date, minutes = 0)
        val estimate = goal?.let { currentEstimate(it) }
        return buildTodayPlan(
            TodayPlanInput(
                date = date,
                goal = goal,
                outline = outline,
                lessons = content.lessons(outline),
                progress = content.progress(outline),
                states = computeStates(),
                estimate = estimate,
                sectionItems = content.sectionItems(goal?.level),
                nowMs = clock.nowMs(),
            ),
        )
    }

    override suspend fun weeklyPlan(): WeeklyPlan {
        val goal = cache.goal
        val outline = content.outlineFor(goal?.level)
        val progress = outline?.let { content.progress(it) }.orEmpty()
        val estimate = goal?.let { currentEstimate(it) }
        val level = goal?.let { content.level(it.level) }
        val totalMax = level?.totalMax ?: estimate?.totalMax?.toInt() ?: 0
        return buildWeeklyPlan(
            today = localDateOf(clock.nowMs(), zone),
            goal = goal,
            outline = outline,
            progress = progress,
            currentScore = estimate?.total?.roundToInt(),
            totalMax = totalMax,
            passLine = level?.passLine?.toDouble(),
            zone = zone,
        )
    }

    override suspend fun dailySummaries(from: String, to: String): DailySummaries {
        val start = parseDate(from) ?: return DailySummaries()
        val end = parseDate(to) ?: return DailySummaries()
        return buildDailySummaries(
            from = start,
            to = end,
            attempts = store.all(),
            completions = cache.sectionLog,
            today = localDateOf(clock.nowMs(), zone),
            zone = zone,
        )
    }

    override suspend fun weeklyReport(week: String): WeeklyReport {
        val goal = cache.goal
        val todayDate = localDateOf(clock.nowMs(), zone)
        // scoreTo 需要今天的快照（没有 collector 时也补一次）；基线多读周一前一天（B-22）。
        if (weekContains(week, todayDate)) goal?.let { currentEstimate(it) }
        val start = isoWeekStart(week)
        val snapshots = if (start == null) {
            emptyMap()
        } else {
            dateRange(start.plus(-1, DateTimeUnit.DAY), start.plus(6, DateTimeUnit.DAY))
                .mapNotNull { date -> loadScoreSnapshot(store, date.toString())?.let { date.toString() to it } }
                .toMap()
        }
        return buildWeeklyReport(
            week = week,
            goal = goal,
            level = goal?.let { content.level(it.level) },
            points = goal?.let { content.pointsUpTo(it.level) }.orEmpty(),
            attempts = store.all(),
            completions = cache.sectionLog,
            familiar = cache.familiar,
            snapshots = snapshots,
            nowMs = clock.nowMs(),
            zone = zone,
        )
    }

    // ── 内部 ──

    /**
     * 当前预计分数。没有考纲级别时返回 null（界面按「暂无估算」处理）；
     * Q-06 ②：每次重算都覆盖当天快照，周报 / 曲线读到的就是当天最新值。
     */
    private suspend fun currentEstimate(goal: Goal): ScoreEstimate? {
        val level = content.level(goal.level) ?: return null
        val attempts = store.all()
        val estimate = computeScoreEstimate(
            level = level,
            points = content.pointsUpTo(goal.level),
            states = knowledgeStates(attempts, cache.familiar, clock.nowMs()),
            attempts = attempts,
            qtypeOfItem = content.qtypeIndex(attempts),
            at = localDateString(clock.nowMs(), zone),
        )
        lock.withLock { saveScoreSnapshot(store, estimate) }
        return estimate
    }

    private fun computeStates(): Map<String, KnowledgeState> =
        knowledgeStates(store.all(), cache.familiar, clock.nowMs())

    private fun rememberSectionCompletion(lessonId: String, sectionKind: String, atMs: Long) {
        val current = cache.sectionLog
        if (current.any { it.lessonId == lessonId && it.sectionKind == sectionKind }) return
        val updated = current + SectionCompletion(lessonId = lessonId, sectionKind = sectionKind, atMs = atMs)
        val version = cache.nextVersion()
        saveSectionLog(store, updated)
        cache.update(version) { it.copy(sectionLog = updated) }
    }

    private fun bumpRevision() {
        revision.update { it + 1 }
    }

}

/** 默认时钟只用于没有平台服务的单测 / 预览；生产环境由壳注入。 */
internal fun defaultStudyClock(): Clock = Clock { kotlin.time.Clock.System.now().toEpochMilliseconds() }
