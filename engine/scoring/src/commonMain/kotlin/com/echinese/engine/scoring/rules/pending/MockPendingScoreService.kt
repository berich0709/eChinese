package com.echinese.engine.scoring.rules.pending

import com.echinese.core.model.score.Grader
import com.echinese.core.model.score.ScoreResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlin.random.Random

/** Mock 服务回填分数所用的延时（毫秒）。 */
const val MOCK_REMOTE_BACKFILL_DELAY_MS: Long = 2_000L

/**
 * 分数回填通知：工单号 + 回填后的判分结果。
 *
 * 字段与 `core:data` 的 `ScoreUpdate` 一致，但 `engine:scoring` 不能依赖数据层，
 * 所以这里保留一份同构类型；数据层接线时直接按字段映射即可。
 */
data class PendingScoreUpdate(val ticket: String, val result: ScoreResult)

/**
 * 待出分的 Mock 回填服务，用于演示「服务端 2 秒后出分」和「待老师评分」。
 *
 * - [Grader.Remote]：提交后 [MOCK_REMOTE_BACKFILL_DELAY_MS] 毫秒，算出 70–95 的随机分
 *   和逐字问题标注（见 [MockRemoteGrading]），从 [updates] 发出 [PendingScoreUpdate]；
 * - [Grader.Teacher]：永不回填，成绩页一直保持「待老师评分」。
 *
 * [updates] 是热流、没有重放：调用方先订阅，再 [submit]；回填只发一次。
 *
 * @param scope 承载延时任务的作用域，由调用方负责在页面/会话结束时取消。
 * @param random 分数和问题字的随机源，测试传固定种子即可复现。
 * @param delayMs 回填延时，默认 2 秒，测试可调小。
 */
class MockPendingScoreService(
    private val scope: CoroutineScope,
    private val random: Random = Random.Default,
    private val delayMs: Long = MOCK_REMOTE_BACKFILL_DELAY_MS,
) {
    private val _updates = MutableSharedFlow<PendingScoreUpdate>(extraBufferCapacity = 8)

    /** 所有工单的分数回填通知；没有订阅者时回填结果会丢弃，不积压。 */
    val updates: SharedFlow<PendingScoreUpdate> = _updates.asSharedFlow()

    /**
     * 提交一个待出分工单。没有 ticket 的工单无法匹配回填，直接忽略。
     * teacher 工单只登记「待老师评分」，不会排期。
     */
    fun submit(
        pending: ScoreResult.Pending,
        spec: JsonObject = JsonObject(emptyMap()),
        response: JsonObject = JsonObject(emptyMap()),
    ) {
        val ticket = pending.ticket ?: return
        if (pending.by != Grader.Remote) return
        scope.launch {
            delay(delayMs)
            _updates.emit(PendingScoreUpdate(ticket, MockRemoteGrading.grade(spec, response, random)))
        }
    }
}
