package com.echinese.core.data.learn

import com.echinese.core.data.study.defaultStudyClock
import com.echinese.core.model.account.LocalOwner
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.EJson
import com.echinese.core.model.learn.LearnEvent
import com.echinese.core.model.learn.LearnEventOutcome
import com.echinese.core.model.learn.LearnEventType
import com.echinese.core.model.learn.LearnScorePoint
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray
import kotlin.random.Random
import kotlin.time.Instant

/*
 * 引擎学习事件 → 后端学习记录（CT-3）。
 *
 * 只处理后端课程（课时 id 以 ls_ 开头、课程 id 以 cr_ 开头）：
 * - 整课 / 单环节播放：开始、每题作答、完成都上报；
 * - 今日计划 / 题组练习里的后端题：只上报 activity_answered（不算开始 / 完成）；
 * - 本地演示课、考试、游客都不上报。
 *
 * 映射（docs/sop/24 第 3.4 节）：
 * - 第一次收到某节课的事件 → lesson_started（引擎没有单独的 start 事件）；
 * - 判分过的后端题（itemId 以 q_ 开头、ScoreResult.Graded）→ activity_answered（后端事件 v2）：
 *   payload 带逐计分点 points（来自判分结果 detail.points，由 scoring 规则按适配器写进 spec 的后端点 id 产出），
 *   不再带旧 outcome；没有判分结果或 points 为空的作答不入队；讲解卡、字词卡（view）不上报；
 * - 整课播放的 complete → lesson_completed（错题重做是 lessonId#retry，不算第二次完成）。
 *
 * occurredAt 用事件时间转 UTC ISO（带 Z）；eventId 用随机 UUID；contentVersion 用课程包的 semver 原文。
 */
class LearnEventReporter(
    private val index: LearnCourseIndex,
    private val queue: LearnEventQueue,
    private val owner: () -> String,
    private val clock: Clock = defaultStudyClock(),
    private val uploader: LearnEventUploader? = null,
    private val newEventId: () -> String = ::randomEventId,
    /**
     * 下课上传用的应用级作用域（壳传 AppGraph.appScope）。播放器走完最后一步的同一帧会离开组合、
     * 取消自己的协程；上传跟着播放器协程跑会被一起取消，队列要等回前台才发出去。null 时在当前协程上传（单测）。
     */
    private val uploadScope: CoroutineScope? = null,
) {
    private val lock = Mutex()

    /** 本次进程里已经发过 lesson_started 的课时，避免同一节课每个事件都重复开始。 */
    private val started = mutableSetOf<String>()
    private var startedOwner: String = owner()
    private var debouncedUploadJob: Job? = null

    /**
     * 处理一条引擎事件。返回 true 表示这条件结束了整课（已完成 lesson_completed 入队），
     * 调用方据此触发一次上传。
     */
    suspend fun record(event: LearningEvent): Boolean = lock.withLock {
        val target = PlayIds.parse(event.context.id) ?: return@withLock false
        if (!event.kind.mayReport()) return@withLock false

        // 整课 / 单环节播放：课时 id 在播放目标里；今日计划 / 题组练习：后端题的 knowledge 带课时 id
        // （LearnComponentAdapter 把 primaryPointId 设成 lessonId）。后者只报作答，不算开始 / 完成。
        val lessonPlay = target as? PlayIds.Target.Lesson
        val retry = event.context.source == SOURCE_RETRY
        val lessonId = when {
            lessonPlay != null ->
                if (retry) lessonPlay.lessonId.removeSuffix(RETRY_SUFFIX) else lessonPlay.lessonId
            else -> event.knowledge.firstOrNull { it.startsWith(BACKEND_LESSON_PREFIX) }
        } ?: return@withLock false
        val ref = try {
            index.lessonRef(lessonId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        } ?: return@withLock false
        if (!ref.courseId.startsWith(BACKEND_COURSE_PREFIX) || !index.isBackendCourse(ref.courseId)) {
            return@withLock false
        }
        if (ref.contentVersion.isBlank()) return@withLock false

        val currentOwner = owner()
        if (currentOwner == LocalOwner.GUEST) return@withLock false
        if (currentOwner != startedOwner) {
            started.clear()
            startedOwner = currentOwner
        }

        if (lessonPlay != null && lessonId !in started &&
            enqueue(currentOwner, startedEvent(ref, event.atMs))
        ) {
            started += lessonId
        }
        if (lessonPlay != null && event.kind == KIND_COMPLETE) {
            debouncedUploadJob?.cancel()
            debouncedUploadJob = null
            // PF-2 ⑦：这节课结束，释放「课中钉住的旧版本」；下一次进入按当时最新内容上报。
            index.lessonFinished(lessonId)
            if (!retry) {
                return@withLock enqueue(currentOwner, eventOf(ref, event.atMs, LearnEventType.LESSON_COMPLETED))
            }
        }
        if (event.kind == KIND_ANSWER) {
            answeredEvent(event, ref)?.let { enqueue(currentOwner, it) }
        }
        false
    }

    /** 下课 / 完成课之后调用：把队列尽快发出去。 */
    suspend fun uploadAfterLesson() {
        debouncedUploadJob?.cancel()
        debouncedUploadJob = null
        val uploader = uploader ?: return
        if (uploadScope == null) {
            uploader.upload()
            return
        }
        triggerBackgroundUpload(delayMs = 0L)
    }

    private fun triggerBackgroundUpload(delayMs: Long): Job? {
        val uploader = uploader ?: return null
        val scope = uploadScope ?: return null
        return scope.launch {
            try {
                if (delayMs > 0L) delay(delayMs)
                uploader.upload()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // 上传失败队列原样保留；下一次回前台 / 登录 / 下课再试。
            }
        }
    }

    private fun answeredEvent(event: LearningEvent, ref: LearnLessonRef): LearnEvent? {
        val itemId = event.itemId?.takeIf { it.startsWith(BACKEND_QUESTION_PREFIX) } ?: return null
        val graded = event.result as? ScoreResult.Graded ?: return null
        val points = reportablePoints(graded) ?: return null
        // ⑧：作答用时（毫秒），后端上限 24 小时；没有就不报。
        val durationMs = event.durationMs?.takeIf { it >= 0L }?.coerceAtMost(MAX_DURATION_MS)
        return eventOf(
            ref = ref,
            atMs = event.atMs,
            type = LearnEventType.ACTIVITY_ANSWERED,
            questionId = itemId,
            points = points,
            durationMs = durationMs,
        )
    }

    /** 从判分结果 detail.points 取逐计分点结果；空 / 超过 64 个 / 字段不合法时整条作答不上报。 */
    private fun reportablePoints(graded: ScoreResult.Graded): List<LearnScorePoint>? {
        val array = graded.detail?.get("points") as? JsonArray ?: return null
        if (array.isEmpty() || array.size > MAX_POINTS) return null
        val points = ArrayList<LearnScorePoint>(array.size)
        val seen = mutableSetOf<String>()
        for (element in array) {
            val point = runCatching {
                EJson.decodeFromJsonElement(LearnScorePoint.serializer(), element)
            }.getOrNull() ?: return null
            if (point.pointId.isBlank() || !seen.add(point.pointId)) return null
            if (point.outcome !in REPORTABLE_OUTCOMES) return null
            if (!point.score.isFinite() || !point.maxScore.isFinite()) return null
            if (point.score < 0.0 || point.maxScore < 0.0 || point.score > point.maxScore) return null
            points += point
        }
        return points
    }

    private fun startedEvent(ref: LearnLessonRef, atMs: Long): LearnEvent =
        eventOf(ref, atMs, LearnEventType.LESSON_STARTED)

    private fun eventOf(
        ref: LearnLessonRef,
        atMs: Long,
        type: String,
        questionId: String? = null,
        points: List<LearnScorePoint> = emptyList(),
        durationMs: Long? = null,
    ): LearnEvent = LearnEvent(
        eventId = newEventId(),
        courseId = ref.courseId,
        lessonId = ref.lessonId,
        contentVersion = ref.contentVersion,
        occurredAt = utcIso(atMs),
        type = type,
        questionId = questionId,
        points = points,
        durationMs = durationMs,
    )

    /** 入队失败不打断课堂学习；返回是否写入成功。 */
    private suspend fun enqueue(owner: String, event: LearnEvent): Boolean = try {
        queue.enqueue(owner, event)
        true
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        false
    }

    private fun utcIso(atMs: Long): String {
        val millis = atMs.takeIf { it > 0L } ?: clock.nowMs()
        return Instant.fromEpochMilliseconds(millis).toString()
    }

    private fun String.mayReport(): Boolean = this == KIND_ANSWER || this == KIND_VIEW || this == KIND_COMPLETE || this == KIND_SKIP

    private companion object {
        const val KIND_ANSWER = "answer"
        const val KIND_VIEW = "view"
        const val KIND_COMPLETE = "complete"
        const val KIND_SKIP = "skip"

        const val SOURCE_RETRY = "retry"
        const val RETRY_SUFFIX = "#retry"

        const val BACKEND_QUESTION_PREFIX = "q_"
        const val MAX_POINTS = 64
        const val MAX_DURATION_MS = 24L * 60 * 60 * 1000
        val REPORTABLE_OUTCOMES = setOf(
            LearnEventOutcome.CORRECT,
            LearnEventOutcome.INCORRECT,
            LearnEventOutcome.PARTIAL,
            LearnEventOutcome.PENDING,
        )
    }
}

/**
 * 随机 UUID（v4 形态，36 位）。commonMain 不能用 java.util.UUID，随机 128 位按位拼出标准格式。
 * 后端 eventId 只要求 8–64 位 [A-Za-z0-9._:-]，这个格式满足。
 */
internal fun randomEventId(): String {
    val bytes = ByteArray(16)
    Random.nextBytes(bytes)
    // version 4 + variant 10xx。
    bytes[6] = ((bytes[6].toInt() and 0x0f) or 0x40).toByte()
    bytes[8] = ((bytes[8].toInt() and 0x3f) or 0x80).toByte()
    val hex = "0123456789abcdef"
    val text = StringBuilder(36)
    for (index in bytes.indices) {
        if (index == 4 || index == 6 || index == 8 || index == 10) text.append('-')
        val value = bytes[index].toInt() and 0xff
        text.append(hex[value ushr 4]).append(hex[value and 0x0f])
    }
    return text.toString()
}
