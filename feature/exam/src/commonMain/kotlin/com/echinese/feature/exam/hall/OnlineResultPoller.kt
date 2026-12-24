package com.echinese.feature.exam.hall

import com.echinese.core.data.exam.ExamApi
import com.echinese.core.data.exam.ExamPaperConverter
import com.echinese.core.model.LangCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * 交卷后的成绩轮询与逐题回看加载器（REQ-006）：
 * result == null 时维持 Grading 状态并定时轮询；一旦出分则拉取 review + reviewContent 组装成 Result 状态。
 */

internal const val RESULT_POLL_INTERVAL_MS = 2_000L
private const val RESULT_MAX_POLLS = 30

internal class OnlineResultPoller(
    private val uiLang: () -> LangCode,
    private val scope: CoroutineScope,
    private val pollIntervalMs: Long = RESULT_POLL_INTERVAL_MS,
    private val currentPhase: () -> OnlineExamPhase,
    private val emitPhase: (OnlineExamPhase) -> Unit,
) {
    private var pollJob: Job? = null

    fun start(examApi: ExamApi, attemptId: String, examTitle: String) {
        emitPhase(OnlineExamPhase.Grading(attemptId = attemptId, examTitle = examTitle))
        pollJob?.cancel()
        pollJob = scope.launch {
            repeat(RESULT_MAX_POLLS) { index ->
                if (checkOnce(examApi, attemptId, examTitle)) return@launch
                val now = currentPhase()
                if (now is OnlineExamPhase.Grading) {
                    emitPhase(now.copy(pollCount = index + 1))
                }
                if (pollIntervalMs > 0L) delay(pollIntervalMs)
            }
        }
    }

    fun checkNow(examApi: ExamApi) {
        val (attemptId, examTitle) = when (val current = currentPhase()) {
            is OnlineExamPhase.Grading -> current.attemptId to current.examTitle
            is OnlineExamPhase.Result -> current.result.attemptId to current.result.examTitle
            else -> return
        }
        scope.launch { checkOnce(examApi, attemptId, examTitle) }
    }

    fun cancel() {
        pollJob?.cancel()
    }

    private suspend fun checkOnce(examApi: ExamApi, attemptId: String, examTitle: String): Boolean {
        val resultDto = try {
            examApi.result(attemptId)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return false
        }
        if (resultDto.result == null) {
            // 对齐 Web ExamAttemptPage：主观写作等待老师人工评分（awaiting_teacher）时立即停止轮询，展示客观题初评与待评说明。
            if (resultDto.grading?.writing == "awaiting_teacher") {
                emitPhase(OnlineExamPhase.Result(result = resultDto, reviewLoading = false))
                return true
            }
            val now = currentPhase()
            if (now is OnlineExamPhase.Grading) {
                emitPhase(
                    now.copy(
                        examTitle = resultDto.examTitle.ifBlank { examTitle },
                        submittedAt = resultDto.submittedAt,
                    ),
                )
            }
            return false
        }
        emitPhase(OnlineExamPhase.Result(result = resultDto, reviewLoading = true))
        val review = try {
            examApi.review(attemptId)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        val details = if (resultDto.reviewPolicy == "full" && review?.points != null) {
            try {
                ExamPaperConverter.extractReviewDetails(examApi.reviewContent(attemptId), uiLang())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyMap()
            }
        } else {
            emptyMap()
        }
        emitPhase(
            OnlineExamPhase.Result(
                result = resultDto,
                review = review,
                reviewDetails = details,
                reviewLoading = false,
            ),
        )
        return true
    }
}
