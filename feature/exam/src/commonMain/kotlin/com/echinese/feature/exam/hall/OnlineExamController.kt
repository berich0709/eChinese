package com.echinese.feature.exam.hall

import com.echinese.core.data.exam.ExamApi
import com.echinese.core.data.exam.ExamApiException
import com.echinese.core.data.exam.ExamAttemptStateDto
import com.echinese.core.data.exam.ExamConversionResult
import com.echinese.core.data.exam.ExamDetailDto
import com.echinese.core.data.exam.ExamPaperConverter
import com.echinese.core.data.exam.ExamResponseCodec
import com.echinese.core.data.exam.PrepareAttemptDto
import com.echinese.core.data.exam.examMediaKind
import com.echinese.core.data.exam.unsupportedExamComponents
import com.echinese.core.model.LangCode
import com.echinese.core.platform.api.Clock
import com.echinese.core.platform.api.MediaAsset
import com.echinese.core.platform.api.MediaCache
import com.echinese.feature.exam.prep.PreloadProgress
import com.echinese.feature.exam.prep.prefetchExamAsset
import com.echinese.feature.exam.prep.preloadMedia
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

/*
 * 后端正式考试全流程控制器（REQ-006，无 Compose 依赖，便于 commonTest 直接覆盖）：
 * 准备（prepare + 组件校验 + 媒体预取）→ 开考 / 接管（start / claim）→ 拉 paper.json 转换 →
 * 节流批量 saveAnswers（递增 clientSeq + 失败重试 + 409 claim 接管）→ 提前交部分 finishPart →
 * 交卷 submit → 委托 [OnlineResultPoller] 轮询出分与拉逐题解析。
 */

internal class OnlineExamController(
    private val api: ExamApi?,
    private val media: MediaCache,
    private val clock: Clock,
    private val uiLang: () -> LangCode,
    private val scope: CoroutineScope,
    private val answerThrottleMs: Long = ANSWER_THROTTLE_MS,
    private val resultPollIntervalMs: Long = RESULT_POLL_INTERVAL_MS,
) {
    private val _phase = MutableStateFlow<OnlineExamPhase>(OnlineExamPhase.Loading)
    val phase: StateFlow<OnlineExamPhase> = _phase.asStateFlow()

    private val poller = OnlineResultPoller(
        uiLang = uiLang,
        scope = scope,
        pollIntervalMs = resultPollIntervalMs,
        currentPhase = { _phase.value },
        emitPhase = { _phase.value = it },
    )
    private var mediaJob: Job? = null
    private var queue: OnlineAnswerQueue? = null

    /** 进入正式考试页面：根据状态进入准备、继续作答或成绩查看。 */
    fun load(examId: String, attemptId: String? = null) {
        poller.cancel()
        mediaJob?.cancel()
        val examApi = api
        if (examApi == null) {
            _phase.value = OnlineExamPhase.Error("exam.hall.online.unavailable", canRetry = false)
            return
        }
        scope.launch { loadInternal(examApi, examId, attemptId) }
    }

    private suspend fun loadInternal(examApi: ExamApi, examId: String, attemptId: String?) {
        _phase.value = OnlineExamPhase.Loading
        // 若指定了已交卷 / 已出分的 attemptId，直接进成绩与回看闭环。
        if (!attemptId.isNullOrBlank()) {
            val existing = try {
                examApi.attempt(attemptId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (existing != null && (existing.status == "submitted" || existing.status == "grading" || existing.status == "finalized")) {
                poller.start(examApi, existing.id, existing.examId)
                return
            }
        }
        try {
            val detail = examApi.exam(examId)
            val prep = examApi.prepare(examId)
            val unsupported = unsupportedExamComponents(prep.components)
            if (unsupported.isNotEmpty()) {
                _phase.value = OnlineExamPhase.NeedAppUpdate(unsupported)
                return
            }
            val assets = prep.media.map { m -> MediaAsset(examApi.mediaUrl(prep.attempt.id, m.assetId), examMediaKind(m.mimetype)) }
            _phase.value = OnlineExamPhase.Preparing(
                detail = detail,
                prepare = prep,
                mediaProgress = PreloadProgress(total = assets.size, done = 0),
            )
            if (assets.isNotEmpty()) startMediaPreload(assets)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ExamApiException) {
            if (e.isVerificationRequired) {
                _phase.value = OnlineExamPhase.Error("exam.hall.online.verify_required", canRetry = true, needsVerification = true)
            } else {
                val key = if (e.isUnavailable) "exam.hall.online.unavailable" else "exam.hall.online.load_failed"
                _phase.value = OnlineExamPhase.Error(key, canRetry = !e.isUnavailable)
            }
        } catch (_: Exception) {
            _phase.value = OnlineExamPhase.Error("exam.hall.online.load_failed", canRetry = true)
        }
    }

    private fun startMediaPreload(assets: List<MediaAsset>) {
        mediaJob?.cancel()
        mediaJob = scope.launch {
            preloadMedia(
                assets = assets,
                fetch = { asset -> prefetchExamAsset(media, asset) },
                onProgress = { progress ->
                    val current = _phase.value
                    if (current is OnlineExamPhase.Preparing) {
                        _phase.value = current.copy(mediaProgress = progress)
                    }
                },
            )
        }
    }

    /** 只重试下载失败的考场媒体，不阻断开考。 */
    fun retryFailedMedia() {
        val current = _phase.value as? OnlineExamPhase.Preparing ?: return
        val failed = current.mediaProgress.failed
        if (failed.isEmpty() || current.retryingMedia) return
        val total = current.mediaProgress.total
        val doneBefore = (total - failed.size).coerceAtLeast(0)
        _phase.value = current.copy(
            retryingMedia = true,
            mediaProgress = PreloadProgress(total = total, done = doneBefore),
        )
        mediaJob?.cancel()
        mediaJob = scope.launch {
            preloadMedia(
                assets = failed,
                fetch = { asset -> prefetchExamAsset(media, asset) },
                onProgress = { sub ->
                    val now = _phase.value
                    if (now is OnlineExamPhase.Preparing) {
                        _phase.value = now.copy(
                            mediaProgress = PreloadProgress(
                                total = total,
                                done = doneBefore + sub.done,
                                failed = sub.failed,
                            ),
                        )
                    }
                },
            )
            val after = _phase.value
            if (after is OnlineExamPhase.Preparing) {
                _phase.value = after.copy(retryingMedia = false)
            }
        }
    }

    /** 开考（已有未结束作答 sessionId = null 时先 claim 接管），拉 paper.json 与已有答案进入考场。 */
    fun startExam() {
        val examApi = api ?: return
        val current = _phase.value as? OnlineExamPhase.Preparing ?: return
        if (current.starting) return
        _phase.value = current.copy(starting = true, noticeKey = null)
        scope.launch { startExamInternal(examApi, current.detail, current.prepare) }
    }

    private suspend fun startExamInternal(examApi: ExamApi, detail: ExamDetailDto, prep: PrepareAttemptDto) {
        try {
            val attemptId = prep.attempt.id
            val sessionId = prep.sessionId ?: examApi.claim(attemptId).sessionId
            val started = if (prep.attempt.status == "in_progress") {
                examApi.attempt(attemptId, sessionId).state()
            } else {
                examApi.start(attemptId, sessionId)
            }
            if (started.status == "submitted" || started.status == "grading" || started.status == "finalized") {
                poller.start(examApi, started.id, detail.title)
                return
            }
            val attemptDetail = examApi.attempt(attemptId, sessionId)
            val paperJson = examApi.paper(attemptId)
            val convertedResult = ExamPaperConverter.convert(
                paperJson = paperJson,
                media = attemptDetail.media.ifEmpty { prep.media },
                mediaUrl = { assetId -> examApi.mediaUrl(attemptId, assetId) },
                uiLang = uiLang,
                declaredComponents = prep.components,
                fallbackTitle = detail.title,
            )
            when (convertedResult) {
                is ExamConversionResult.UnsupportedApp -> {
                    _phase.value = OnlineExamPhase.NeedAppUpdate(convertedResult.unsupported)
                    return
                }
                is ExamConversionResult.InvalidPaper -> {
                    _phase.value = OnlineExamPhase.Error("exam.hall.online.load_failed", canRetry = true)
                    return
                }
                is ExamConversionResult.Success -> {
                    val converted = convertedResult.converted
                    val (restored, maxSeq) = decodeRestoredAnswers(attemptDetail, converted)
                    val schedule = computeRestoredSchedule(attemptDetail.state(), converted)
                    val answerQueue = ensureQueue(examApi)
                    answerQueue.bind(attemptId, sessionId, maxSeq)
                    _phase.value = OnlineExamPhase.Running(
                        detail = detail,
                        attempt = attemptDetail.state(),
                        sessionId = sessionId,
                        converted = converted,
                        restoredPluginResponses = restored,
                        initialPosition = schedule.position,
                        initialSubmittedSections = schedule.submittedSections,
                        initialTimer = schedule.timer,
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: ExamApiException) {
            if (e.isPaperUpdated) {
                // 试卷发布新版本：自动重新 prepare 并提示用户重新点击开考。
                loadInternal(examApi, detail.id, null)
                val refreshed = _phase.value
                if (refreshed is OnlineExamPhase.Preparing) {
                    _phase.value = refreshed.copy(noticeKey = "exam.hall.online.paper_updated")
                }
            } else {
                val now = _phase.value
                if (now is OnlineExamPhase.Preparing) {
                    _phase.value = now.copy(starting = false, noticeKey = "exam.hall.online.load_failed")
                }
            }
        } catch (_: Exception) {
            val now = _phase.value
            if (now is OnlineExamPhase.Preparing) {
                _phase.value = now.copy(starting = false, noticeKey = "exam.hall.online.load_failed")
            }
        }
    }

    /** 记录某道题最新作答（客户端插件编码 JSON → 后端格式），节流批量保存。 */
    fun onPluginAnswerChanged(questionId: String, pluginJson: JsonObject?) {
        val current = _phase.value as? OnlineExamPhase.Running ?: return
        val meta = current.converted.questionMeta[questionId] ?: return
        val serverJson = ExamResponseCodec.toServerResponse(pluginJson, meta)
        scope.launch { queue?.enqueue(questionId, serverJson) }
    }

    /** 手动重试保存失败的作答批次。 */
    fun retrySyncAnswers() {
        scope.launch { queue?.flush() }
    }

    /** 收到 409 exam_session_replaced 后用户确认接管：调 claim 换新 sessionId 并重发待同步答案。 */
    fun claimReplacedSession() {
        val examApi = api ?: return
        val current = _phase.value as? OnlineExamPhase.Running ?: return
        if (current.claiming) return
        _phase.value = current.copy(claiming = true)
        scope.launch {
            try {
                val claimed = examApi.claim(current.attempt.id)
                val refreshed = examApi.attempt(current.attempt.id, claimed.sessionId)
                if (refreshed.status == "submitted" || refreshed.status == "finalized") {
                    poller.start(examApi, refreshed.id, current.detail.title)
                    return@launch
                }
                val answerQueue = ensureQueue(examApi)
                answerQueue.updateSession(claimed.sessionId)
                val (restored, _) = decodeRestoredAnswers(refreshed, current.converted)
                val schedule = computeRestoredSchedule(refreshed.state(), current.converted)
                _phase.value = current.copy(
                    attempt = refreshed.state(),
                    sessionId = claimed.sessionId,
                    restoredPluginResponses = restored,
                    initialPosition = schedule.position,
                    initialSubmittedSections = schedule.submittedSections,
                    initialTimer = schedule.timer,
                    restoreEpoch = current.restoreEpoch + 1,
                    sessionReplaced = false,
                    claiming = false,
                )
                answerQueue.flush()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                val now = _phase.value
                if (now is OnlineExamPhase.Running) {
                    _phase.value = now.copy(claiming = false, bannerKey = "exam.hall.online.load_failed")
                }
            }
        }
    }

    /** 提前结束当前倒计时部分（非最后一部分）；成功返回 true 供界面推进本地 ExamSession。 */
    suspend fun finishPart(partId: String): Boolean {
        val examApi = api ?: return false
        val current = _phase.value as? OnlineExamPhase.Running ?: return false
        val flushed = queue?.flush()
        if (flushed is FlushOutcome.SessionReplaced) return false
        return try {
            val updated = examApi.finishPart(current.attempt.id, partId, current.sessionId)
            val now = _phase.value
            if (now is OnlineExamPhase.Running) _phase.value = now.copy(attempt = updated)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: ExamApiException) {
            if (e.isSessionReplaced) markSessionReplaced()
            false
        } catch (_: Exception) {
            false
        }
    }

    /** 交卷：先 flush 未保存作答 → POST submit → 轮询 getResult 直到出分。 */
    fun submitExam() {
        val examApi = api ?: return
        val current = _phase.value as? OnlineExamPhase.Running ?: return
        if (current.submitting) return
        _phase.value = current.copy(submitting = true)
        scope.launch {
            val flushed = queue?.flush()
            if (flushed is FlushOutcome.SessionReplaced) {
                val now = _phase.value
                if (now is OnlineExamPhase.Running) _phase.value = now.copy(submitting = false)
                return@launch
            }
            try {
                val submitted = examApi.submit(current.attempt.id, current.sessionId)
                poller.start(examApi, submitted.id, current.detail.title)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ExamApiException) {
                if (e.isSessionReplaced) {
                    markSessionReplaced()
                } else {
                    val now = _phase.value
                    if (now is OnlineExamPhase.Running) {
                        _phase.value = now.copy(submitting = false, bannerKey = "exam.hall.online.load_failed")
                    }
                }
            } catch (_: Exception) {
                val now = _phase.value
                if (now is OnlineExamPhase.Running) {
                    _phase.value = now.copy(submitting = false, bannerKey = "exam.hall.online.load_failed")
                }
            }
        }
    }

    /** 手动立刻再查一次成绩（判分中页面点击刷新按钮）。 */
    fun refreshResultNow() {
        val examApi = api ?: return
        poller.checkNow(examApi)
    }

    /** 退出考场前把待保存作答尽力发出。 */
    suspend fun flushBeforeExit() {
        queue?.flush()
    }

    fun dispose() {
        poller.cancel()
        mediaJob?.cancel()
        queue?.cancel()
    }

    private fun ensureQueue(examApi: ExamApi): OnlineAnswerQueue = queue ?: OnlineAnswerQueue(
        api = examApi,
        clock = clock,
        scope = scope,
        throttleMs = answerThrottleMs,
        onStatus = { status ->
            val now = _phase.value
            if (now is OnlineExamPhase.Running) _phase.value = now.copy(syncStatus = status)
        },
        onAttemptUpdated = { attempt ->
            val now = _phase.value
            if (now is OnlineExamPhase.Running) _phase.value = now.copy(attempt = attempt)
        },
        onSessionReplaced = ::markSessionReplaced,
    ).also { queue = it }

    private fun markSessionReplaced() {
        val now = _phase.value
        if (now is OnlineExamPhase.Running) {
            _phase.value = now.copy(sessionReplaced = true, claiming = false, submitting = false)
        }
    }
}
