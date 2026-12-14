package com.echinese.feature.exam.run

import com.echinese.core.data.api.Repositories
import com.echinese.core.model.EJson
import com.echinese.core.model.play.Step
import com.echinese.core.model.play.Paper
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.AttemptContext
import com.echinese.core.model.study.AttemptSource
import com.echinese.engine.exam.api.ExamResult
import com.echinese.engine.exam.api.ExamState
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepResolver
import com.echinese.engine.step.api.encodeResponse as encodePluginResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/*
 * V-16：交卷 → repos 成绩。
 *
 * 引擎（engine:exam）只认识 v1 Paper / ExamResult；这里把交卷结果转成 repos 的 Attempt：
 * - 只写「作答过」的题（ExamState.responses 里有作答）：未作答的题不算一次作答；
 * - 作答转成插件编码后的 JSON（与学习模式上报的格式一致），判分结果取引擎的 Graded（待出分为 null）；
 * - 考点快照取题目上的 knowledge（Item.toStep 写入的主考点 + 辅考点），source = paper、id = 试卷 id；
 * - atMs 用交卷时刻：引擎不记录每题时间，一次交卷视为同一时刻。
 *
 * 写入失败（离线、内容缺失）返回 false，由调用方留在已交卷的作答页（可关闭退出）。
 */

/** 交卷后把作答写成 repos 的 Attempt 并调用仓库；返回是否写成功。v1 试卷不会走到这里。 */
internal suspend fun submitPaperResult(
    repos: Repositories,
    paper: Paper,
    result: ExamResult,
    state: ExamState,
    catalog: StepCatalog,
): Boolean {
    val attempts = paper.recordedAttempts(result, state, catalog)
    return trySubmitPaper(repos, paper.id, attempts, state.startedAtMs, finishedAtOf(state))
}

/**
 * RB-5（P0-5）：交卷写成绩；失败时把成绩放进本机待提交，下次打开备考页补写。
 * 交卷后删除考试草稿（练习模式不动考试草稿）；成功后清掉同卷的待提交记录。
 */
internal suspend fun submitPaperResultWithPending(
    repos: Repositories,
    paper: Paper,
    result: ExamResult,
    state: ExamState,
    catalog: StepCatalog,
): Boolean {
    val attempts = paper.recordedAttempts(result, state, catalog)
    val startedAt = state.startedAtMs
    val finishedAt = finishedAtOf(state)
    val pending = PendingPaperResult(paper.id, attempts, startedAt, finishedAt)
    if (!state.practice) withContext(NonCancellable) { clearPaperDraft(repos, paper.id) }
    return try {
        repos.study.submitPaper(paper.id, attempts, startedAt, finishedAt)
        withContext(NonCancellable) { clearPendingPaperResult(repos, paper.id) }
        true
    } catch (e: CancellationException) {
        // 页面被关掉时结果也不能丢：先落待提交再继续取消。
        withContext(NonCancellable) {
            persistPendingPaperResult(repos, pending)
        }
        throw e
    } catch (_: Exception) {
        persistPendingPaperResult(repos, pending)
        false
    }
}

/** 本机待提交的一次交卷：补写时直接按原交卷时刻提交同一批作答（Attempt id 幂等）。 */
internal data class PendingPaperResult(
    val paperId: String,
    val attempts: List<Attempt>,
    val startedAtMs: Long,
    val finishedAtMs: Long,
)

internal fun encodePendingPaperResult(pending: PendingPaperResult): String = try {
    buildJsonObject {
        put("paperId", pending.paperId)
        put("startedAtMs", pending.startedAtMs)
        put("finishedAtMs", pending.finishedAtMs)
        put("attempts", EJson.encodeToJsonElement(ListSerializer(Attempt.serializer()), pending.attempts))
    }.toString()
} catch (_: Exception) {
    ""
}

internal fun decodePendingPaperResult(json: String): PendingPaperResult? {
    if (json.isBlank()) return null
    val obj = runCatching { EJson.parseToJsonElement(json) as? JsonObject }.getOrNull() ?: return null
    val paperId = (obj["paperId"] as? JsonPrimitive)?.contentOrNull ?: return null
    val startedAtMs = (obj["startedAtMs"] as? JsonPrimitive)?.longOrNull ?: return null
    val finishedAtMs = (obj["finishedAtMs"] as? JsonPrimitive)?.longOrNull ?: return null
    val attemptsJson = obj["attempts"] as? JsonArray ?: return null
    val attempts = runCatching {
        EJson.decodeFromJsonElement(ListSerializer(Attempt.serializer()), attemptsJson)
    }.getOrNull() ?: return null
    return PendingPaperResult(
        paperId = paperId,
        attempts = attempts,
        startedAtMs = startedAtMs,
        finishedAtMs = finishedAtMs,
    )
}

/**
 * RB-5（P0-5）：打开备考页时补写待提交成绩。逐条尝试，成功就删除那条，失败的留到下次。
 * 返回本次补写成功的条数。
 */
internal suspend fun syncPendingPaperResults(repos: Repositories): Int {
    val pending = try {
        repos.study.pendingPaperResults()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        return 0
    }
    var synced = 0
    for ((paperId, json) in pending) {
        val item = decodePendingPaperResult(json) ?: continue
        val saved = trySubmitPaper(repos, paperId, item.attempts, item.startedAtMs, item.finishedAtMs)
        if (saved) {
            clearPendingPaperResult(repos, paperId)
            synced++
        }
    }
    return synced
}

internal suspend fun clearPaperDraft(repos: Repositories, paperId: String) {
    ignoreStorageFailure { repos.study.putPaperDraft(paperId, null) }
}

private suspend fun clearPendingPaperResult(repos: Repositories, paperId: String) {
    ignoreStorageFailure { repos.study.putPendingPaperResult(paperId, null) }
}

private suspend fun persistPendingPaperResult(repos: Repositories, pending: PendingPaperResult) {
    val json = encodePendingPaperResult(pending)
    if (json.isNotEmpty()) ignoreStorageFailure { repos.study.putPendingPaperResult(pending.paperId, json) }
}

private suspend fun trySubmitPaper(
    repos: Repositories,
    paperId: String,
    attempts: List<Attempt>,
    startedAtMs: Long,
    finishedAtMs: Long,
): Boolean = try {
    repos.study.submitPaper(paperId, attempts, startedAtMs, finishedAtMs)
    true
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    false
}

private suspend fun ignoreStorageFailure(block: suspend () -> Unit) {
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // 本机存储失败不影响考试主流程。
    }
}

/** 播放协议试卷（由 PaperAssembler 从内容试卷转换）+ 引擎状态 → 学习记录作答（纯函数，单测可覆盖）。 */
internal fun Paper.recordedAttempts(
    result: ExamResult,
    state: ExamState,
    catalog: StepCatalog,
): List<Attempt> {
    val steps = sections
        .flatMap { section -> section.groups }
        .flatMap { group -> group.items }
        .associateBy { it.id }
    val finishedAt = finishedAtOf(state)
    return result.items.mapNotNull { (itemId, score) ->
        val step = steps[itemId] ?: return@mapNotNull null
        val response = state.responses[itemId] ?: return@mapNotNull null
        val encoded = encodeAttemptResponse(step, response, catalog) ?: return@mapNotNull null
        val graded = score as? ScoreResult.Graded
        Attempt(
            id = attemptId(id, itemId, finishedAt),
            atMs = finishedAt,
            itemId = step.itemId ?: step.id,
            itemVersion = step.itemVersion ?: step.version,
            // 主考点在前（Item.toStep 写进 knowledge）；空列表也照写，服务端按 id 补。
            pointIds = step.knowledge,
            response = encoded,
            correct = graded?.correct,
            score = graded?.score,
            durationMs = 0,
            context = AttemptContext(source = AttemptSource.PAPER, id = id),
        )
    }
}

/** 同一张卷同一次交卷内唯一：试卷 id + 题 id + 交卷时刻（服务端按 id 幂等去重）。 */
internal fun attemptId(paperId: String, itemId: String, finishedAt: Long): String =
    "$paperId:$itemId:$finishedAt"

private fun finishedAtOf(state: ExamState): Long =
    state.finishedAtMs.takeIf { it > 0L } ?: state.startedAtMs

/** 插件作答 → JSON；插件不支持这道题时跳过（不写一条没有作答内容的记录）。 */
private fun encodeAttemptResponse(step: Step, response: Any, catalog: StepCatalog): JsonObject? {
    val playable = StepResolver.resolve(step, catalog, StepMode.Exam) as? Resolution.Playable ?: return null
    return try {
        encodePluginResponse(playable.plugin, response)
    } catch (_: Exception) {
        null
    }
}
