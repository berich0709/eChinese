package com.echinese.feature.exam.hall

import com.echinese.core.data.exam.ExamAttemptComponentDto
import com.echinese.core.data.exam.ExamAttemptDetailDto
import com.echinese.core.data.exam.ExamAttemptResultDto
import com.echinese.core.data.exam.ExamAttemptReviewDto
import com.echinese.core.data.exam.ExamAttemptStateDto
import com.echinese.core.data.exam.ExamConvertedPaper
import com.echinese.core.data.exam.ExamDetailDto
import com.echinese.core.data.exam.ExamReviewQuestionDetail
import com.echinese.core.data.exam.PrepareAttemptDto
import com.echinese.core.data.exam.parseIsoMillis
import com.echinese.core.model.ext.Position
import com.echinese.core.model.ext.TimerState
import com.echinese.feature.exam.prep.PreloadProgress
import kotlinx.serialization.json.JsonObject

/*
 * 后端正式考试（REQ-006）的状态机与服务端计时还原纯函数。
 */

/** 答题过程中答案同步状态。 */
internal enum class AnswerSyncStatus { Idle, Syncing, Saved, Failed }

/** 正式考试全流程状态机。 */
internal sealed interface OnlineExamPhase {
    data object Loading : OnlineExamPhase

    data class NeedAppUpdate(
        val unsupported: List<ExamAttemptComponentDto>,
    ) : OnlineExamPhase

    data class Error(
        val messageKey: String,
        val canRetry: Boolean = true,
        val needsVerification: Boolean = false,
    ) : OnlineExamPhase

    data class Preparing(
        val detail: ExamDetailDto,
        val prepare: PrepareAttemptDto,
        val mediaProgress: PreloadProgress = PreloadProgress(),
        val retryingMedia: Boolean = false,
        val starting: Boolean = false,
        val noticeKey: String? = null,
    ) : OnlineExamPhase {
        val needsClaim: Boolean get() = prepare.sessionId == null
    }

    data class Running(
        val detail: ExamDetailDto,
        val attempt: ExamAttemptStateDto,
        val sessionId: String,
        val converted: ExamConvertedPaper,
        /** 后端已保存的答案（已转回客户端插件 decodeResponse JSON 形态）。 */
        val restoredPluginResponses: Map<String, JsonObject>,
        val initialPosition: Position,
        val initialSubmittedSections: Set<Int>,
        val initialTimer: TimerState,
        val restoreEpoch: Int = 0,
        val syncStatus: AnswerSyncStatus = AnswerSyncStatus.Idle,
        /** 收到 409 exam_session_replaced 时置为 true，界面弹出接管确认框。 */
        val sessionReplaced: Boolean = false,
        val claiming: Boolean = false,
        val submitting: Boolean = false,
        val bannerKey: String? = null,
    ) : OnlineExamPhase

    data class Grading(
        val attemptId: String,
        val examTitle: String,
        val submittedAt: String = "",
        val pollCount: Int = 0,
    ) : OnlineExamPhase

    data class Result(
        val result: ExamAttemptResultDto,
        val review: ExamAttemptReviewDto? = null,
        val reviewDetails: Map<String, ExamReviewQuestionDetail> = emptyMap(),
        val reviewLoading: Boolean = false,
    ) : OnlineExamPhase
}

/** 根据后端 attempt 状态与 serverTime 还原本地 ExamSession 的起始分部、已结束分部和各分部剩余秒数。 */
internal data class RestoredExamSchedule(
    val position: Position,
    val submittedSections: Set<Int>,
    val timer: TimerState,
)

internal fun computeRestoredSchedule(
    attempt: ExamAttemptStateDto,
    converted: ExamConvertedPaper,
): RestoredExamSchedule {
    val sections = converted.paper.sections
    val serverMs = parseIsoMillis(attempt.serverTime)
    val partStates = attempt.parts.associateBy { it.partId }
    val submitted = linkedSetOf<Int>()
    val remaining = linkedMapOf<String, Int>()
    var activeSectionIndex = 0

    sections.forEachIndexed { index, sec ->
        val pState = partStates[sec.id]
        val defaultSec = converted.partDurationsSec[sec.id] ?: sec.durationSec ?: 0
        if (pState?.endedAt != null) {
            submitted += index
            remaining[sec.id] = 0
        } else if (pState != null && serverMs != null) {
            val deadlineMs = parseIsoMillis(pState.deadlineAt)
            val left = if (deadlineMs != null) {
                ((deadlineMs - serverMs).coerceAtLeast(0L) + 999L) / 1000L
            } else {
                defaultSec.toLong()
            }
            remaining[sec.id] = left.toInt()
        } else {
            remaining[sec.id] = defaultSec
        }
        if (sec.id == attempt.currentPartId) activeSectionIndex = index
    }
    if (attempt.currentPartId == null) {
        activeSectionIndex = sections.indices.firstOrNull { it !in submitted } ?: 0
    }
    val activeKey = sections.getOrNull(activeSectionIndex)?.id ?: ""
    val pos = Position(section = activeSectionIndex, group = 0, item = 0)
    return RestoredExamSchedule(
        position = pos,
        submittedSections = submitted,
        timer = TimerState(remainingSec = remaining, activeKey = activeKey),
    )
}

/** 把后端 attempt 里的已保存答案解码成客户端插件可直接还原的 JSON 映射，同时返回当前最大 clientSeq。 */
internal fun decodeRestoredAnswers(
    detail: ExamAttemptDetailDto,
    converted: ExamConvertedPaper,
): Pair<Map<String, JsonObject>, Int> {
    val restored = LinkedHashMap<String, JsonObject>()
    var maxSeq = 0
    for (row in detail.answers) {
        if (row.clientSeq > maxSeq) maxSeq = row.clientSeq
        val meta = converted.questionMeta[row.questionId] ?: continue
        val pluginJson = com.echinese.core.data.exam.ExamResponseCodec.fromServerResponse(row.response, meta) ?: continue
        restored[row.questionId] = pluginJson
    }
    return restored to maxSeq
}
