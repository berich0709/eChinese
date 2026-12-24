package com.echinese.core.data.study

import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.AttemptSource
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.study.PlacementResult
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.model.study.WeeklyPlan
import com.echinese.core.model.study.WeeklyReport
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import kotlin.math.roundToInt

/*
 * LocalStudyRepository 的定级 / 交卷 / 计划 / 报告（V-04）。
 * 挪到单独文件是为了让 LocalStudyRepository.kt 保持在 lint 的 400 行以内；
 * 所有 SQLite 读写都在 repo.io 上（P1-13）。
 */

internal fun LocalStudyRepository.computeStates(): Map<String, KnowledgeState> =
    knowledgeStates(store.all(), cache.familiar, clock.nowMs())

/**
 * 当前预计分数。没有考纲级别时返回 null（界面按「暂无估算」处理）；
 * Q-06 ②：每次重算都覆盖当天快照，周报 / 曲线读到的就是当天最新值。
 */
internal suspend fun LocalStudyRepository.currentEstimate(goal: Goal): ScoreEstimate? = withContext(io) {
    val level = content.level(goal.level) ?: return@withContext null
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
    estimate
}

internal fun LocalStudyRepository.rememberSectionCompletion(lessonId: String, sectionKind: String, atMs: Long) {
    val current = cache.sectionLog
    if (current.any { it.lessonId == lessonId && it.sectionKind == sectionKind }) return
    val updated = current + SectionCompletion(lessonId = lessonId, sectionKind = sectionKind, atMs = atMs)
    val version = cache.nextVersion()
    saveSectionLog(store, updated)
    cache.update(version) { it.copy(sectionLog = updated) }
}

internal suspend fun LocalStudyRepository.submitPlacementReport(
    paperId: String,
    attempts: List<Attempt>,
): PlacementResult = withContext(io) {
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
    val purpose = existing?.let { Purpose.primary(it.purposes) }
    // REQ-014：全部答错 / 全点「还不认识」（correct == 0）时，定级结果稳定落为最低级别（HSK 1）。
    val zeroCorrect = correct == 0
    val estimatedLevel = if (zeroCorrect) DEFAULT_STUDY_LEVEL else level
    val outline = content.outlineFor(estimatedLevel, purpose) ?: content.outlineFor(level, purpose)
    val startLessonId = placementStartLesson(outline, correctRate >= PLACEMENT_PASS_RATE)
        ?: existing?.startLessonId.orEmpty()
    val goal = (existing ?: Goal(level = estimatedLevel)).copy(startLessonId = startLessonId)
    setGoal(goal)

    val today = localDateString(clock.nowMs(), zone)
    val estimate = if (zeroCorrect) {
        emptyEstimateFor(DEFAULT_STUDY_LEVEL, content.level(DEFAULT_STUDY_LEVEL), today)
    } else {
        currentEstimate(goal) ?: emptyEstimateFor(level, content.level(level), today)
    }
    val result = PlacementResult(
        estimate = estimate,
        startLessonId = startLessonId,
        plan = weeklyPlan(),
    )
    lock.withLock { savePlacement(store, result) }
    result
}

internal suspend fun LocalStudyRepository.lastPlacementReport(): PlacementResult? =
    withContext(io) { loadPlacement(store) }

internal suspend fun LocalStudyRepository.submitPaperReport(
    paperId: String,
    attempts: List<Attempt>,
    startedAt: Long,
    finishedAt: Long,
): PaperResult = withContext(io) {
    val paper = courses.paper(paperId)
    // Q-06 ⑤：漏答的题补成 correct = false，按卷面题数算正确率。
    val answered = completePaperAttempts(paper, attempts, finishedAt)
    record(answered)
    val totalMax = content.level(paper.level)?.totalMax ?: 0
    val result = computePaperResult(paper, answered, totalMax, finishedAt)
    lock.withLock { savePaperResult(store, paperId, result) }
    result
}

internal suspend fun LocalStudyRepository.paperResults(paperId: String, limit: Int): List<PaperResult> =
    if (limit <= 0) emptyList() else withContext(io) { loadPaperResults(store, paperId).take(limit) }

internal suspend fun LocalStudyRepository.scoreHistoryReport(from: String, to: String): List<ScoreEstimate> =
    withContext(io) {
        val start = parseDate(from) ?: return@withContext emptyList()
        val end = parseDate(to) ?: return@withContext emptyList()
        dateRange(start, end).mapNotNull { loadScoreSnapshot(store, it.toString()) }
    }

internal suspend fun LocalStudyRepository.todayReport(date: String): TodayPlan = withContext(io) {
    val goal = cache.goal
    val purpose = goal?.let { Purpose.primary(it.purposes) }
    val outline = content.outlineFor(goal?.level, purpose) ?: return@withContext TodayPlan(date = date, minutes = 0)
    val estimate = goal?.let { currentEstimate(it) }
    buildTodayPlan(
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

internal suspend fun LocalStudyRepository.weeklyPlanReport(): WeeklyPlan = withContext(io) {
    val goal = cache.goal
    val purpose = goal?.let { Purpose.primary(it.purposes) }
    val outline = content.outlineFor(goal?.level, purpose)
    val progress = outline?.let { content.progress(it) }.orEmpty()
    val estimate = goal?.let { currentEstimate(it) }
    val level = goal?.let { content.level(it.level) }
    val totalMax = level?.totalMax ?: estimate?.totalMax?.toInt() ?: 0
    buildWeeklyPlan(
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

internal suspend fun LocalStudyRepository.dailySummariesReport(from: String, to: String): DailySummaries = withContext(io) {
    val start = parseDate(from) ?: return@withContext DailySummaries()
    val end = parseDate(to) ?: return@withContext DailySummaries()
    buildDailySummaries(
        from = start,
        to = end,
        attempts = store.all(),
        completions = cache.sectionLog,
        today = localDateOf(clock.nowMs(), zone),
        zone = zone,
    )
}

internal suspend fun LocalStudyRepository.weeklyReportReport(week: String): WeeklyReport = withContext(io) {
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
    buildWeeklyReport(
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
