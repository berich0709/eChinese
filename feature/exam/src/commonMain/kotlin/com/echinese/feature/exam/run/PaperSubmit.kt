package com.echinese.feature.exam.run

import com.echinese.core.data.api.Repositories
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
import kotlinx.serialization.json.JsonObject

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
    return try {
        repos.study.submitPaper(paper.id, attempts, state.startedAtMs, finishedAtOf(state))
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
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
