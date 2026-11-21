package com.echinese.engine.lesson

import com.echinese.core.data.api.LearningRepository
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.Step
import com.echinese.core.model.learning.EventContext
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.api.Clock
import com.echinese.engine.scoring.api.PendingScoreService
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepResolver
import com.echinese.engine.step.api.encodeResponse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** 课时播放器的界面状态（不可变，单向数据流）。 */
data class LessonState(
    val lessonId: String,
    val index: Int,
    val total: Int,
    val resolution: Resolution,
    val response: Any? = null,
    val phase: StepPhase = StepPhase.Answering,
    val result: ScoreResult? = null,
    /** 连续答对次数（≥3 时显示 KOMBO）。 */
    val combo: Int = 0,
    val xp: Int = 0,
    /** 最近一次检查获得的 XP（反馈浮层显示 +N；复习模式、答错、待出分为 0）。 */
    val xpGain: Int = 0,
    val answered: Int = 0,
    val correct: Int = 0,
    val wrongStepIds: List<String> = emptyList(),
    val skippedCategories: Set<String> = emptySet(),
    val finished: Boolean = false,
    val startedAtMs: Long = 0,
    val finishedAtMs: Long = 0,
) {
    val step: Step get() = (resolution as? Resolution.Playable)?.step ?: (resolution as Resolution.Unsupported).step
    val progress: Float get() = if (total == 0) 1f else (index + if (phase == StepPhase.Answering) 0 else 1).toFloat() / total
    /** 作答类步骤要先有答案才能检查；展示类和不支持的步骤直接继续。 */
    val answerable: Boolean get() = (resolution as? Resolution.Playable)?.plugin?.answerable == true
    val canCheck: Boolean get() = answerable && phase == StepPhase.Answering && response != null
    val accuracy: Float get() = if (answered == 0) 1f else correct.toFloat() / answered
    /** 星级：正确率 ≥90% 三星、≥70% 两星，其余一星（规则以后由后台配置）。 */
    val stars: Int get() = when { accuracy >= 0.9f -> 3; accuracy >= 0.7f -> 2; else -> 1 }
}

/**
 * 课时播放器（学习、复习、班级作业共用）。不认识任何具体题型：
 * 通过 [StepResolver] 找插件、[ScoringEngine] 判分、[LearningRepository] 记事件。
 */
class LessonSession(
    private val lesson: Lesson,
    private val catalog: StepCatalog,
    private val scoring: ScoringEngine,
    private val learning: LearningRepository,
    private val clock: Clock,
    private val scope: CoroutineScope,
    val mode: StepMode = StepMode.Learn,
    private val context: EventContext = EventContext("lesson", lesson.id),
    /** 每答对一题的 XP（规则以后由后台配置）。 */
    private val xpPerCorrect: Int = 10,
    /** 待出分服务（跟读、写作）；为 null 时待出分的题保持「AI 评分中」。 */
    private val pending: PendingScoreService? = null,
) {
    private val steps = lesson.steps
    private val _state = MutableStateFlow(stateAt(0, LessonState(lesson.id, 0, steps.size, resolve(0), startedAtMs = clock.nowMs())))
    val state: StateFlow<LessonState> = _state
    private var stepStartedMs = clock.nowMs()

    init {
        // 待出分的题出分后：如果还停在这一题，就把结果换成分数（反馈浮层随之更新）
        if (pending != null) scope.launch {
            pending.updates.collect { update ->
                val s = _state.value
                val current = s.result as? ScoreResult.Pending
                if (current?.ticket == update.ticket) _state.value = s.copy(result = update.result)
            }
        }
    }

    private fun resolve(i: Int): Resolution = StepResolver.resolve(steps[i], catalog, mode)

    private fun stateAt(i: Int, base: LessonState) =
        base.copy(index = i, resolution = resolve(i), response = null, phase = StepPhase.Answering, result = null)

    fun onResponse(response: Any?) {
        val s = _state.value
        if (s.phase == StepPhase.Answering) _state.value = s.copy(response = response)
    }

    /** 检查：判分 → 记事件 → 更新连对与 XP。没有答案时忽略。 */
    fun check() {
        val s = _state.value
        val playable = s.resolution as? Resolution.Playable ?: return
        val response = s.response ?: return
        if (!s.canCheck) return
        val json = encodeResponse(playable.plugin, response)
        val result = scoring.score(playable.step.scoring, json)
        val graded = result as? ScoreResult.Graded
        val ok = graded?.correct == true
        val gain = if (ok && mode == StepMode.Learn) xpPerCorrect else 0
        _state.value = s.copy(
            phase = StepPhase.Checked,
            result = result,
            answered = s.answered + if (graded != null) 1 else 0,
            correct = s.correct + if (ok) 1 else 0,
            combo = if (graded == null) s.combo else if (ok) s.combo + 1 else 0,
            xp = s.xp + gain,
            xpGain = gain,
            wrongStepIds = if (graded != null && !ok) s.wrongStepIds + playable.step.id else s.wrongStepIds,
        )
        record("answer", playable.step, json, result)
        if (result is ScoreResult.Pending) pending?.submit(result, playable.step.scoring?.spec ?: kotlinx.serialization.json.JsonObject(emptyMap()), json)
    }

    /** 继续：进入下一个没被跳过的步骤；没有了就结束。 */
    fun next() {
        val s = _state.value
        if (s.answerable && s.phase == StepPhase.Answering) return
        if (!s.answerable) record("view", s.step, null, null)
        advance(s)
    }

    /** 「现在不方便听 / 说」：本课剩下的同类题都跳过，不计分不算错。 */
    fun skipCategory(category: String) {
        val s = _state.value.copy(skippedCategories = _state.value.skippedCategories + category)
        record("skip", s.step, null, null, mapOf("category" to category))
        advance(s)
    }

    private fun advance(s: LessonState) {
        var i = s.index + 1
        while (i < steps.size && steps[i].skippable != null && steps[i].skippable in s.skippedCategories) i++
        stepStartedMs = clock.nowMs()
        _state.value = if (i >= steps.size) {
            s.copy(finished = true, phase = StepPhase.Checked, finishedAtMs = clock.nowMs()).also {
                record("complete", s.step, null, null, mapOf("stars" to it.stars.toString(), "xp" to it.xp.toString()))
            }
        } else {
            stateAt(i, s)
        }
    }

    /** 错题再练：用本课答错的步骤组成一节新课。 */
    fun retryLesson(): Lesson = lesson.copy(id = lesson.id + "#retry", steps = steps.filter { it.id in _state.value.wrongStepIds })

    private fun record(kind: String, step: Step, response: kotlinx.serialization.json.JsonObject?, result: ScoreResult?, extra: Map<String, String> = emptyMap()) {
        if (mode == StepMode.Preview) return
        val now = clock.nowMs()
        // 契约 v2：环节与题目来源随事件带上，作答桥接据此写 Attempt.context.sectionKind / tag。
        val extra = extra + listOfNotNull(step.section?.let { "section" to it }, step.tag?.let { "tag" to it })
        val event = LearningEvent(
            id = "${lesson.id}:${step.id}:$kind:$now",
            atMs = now,
            kind = kind,
            context = context,
            itemId = step.itemId ?: step.id,
            itemVersion = step.itemVersion,
            stepType = step.type,
            response = response,
            result = result,
            durationMs = now - stepStartedMs,
            knowledge = step.knowledge,
            extra = if (extra.isEmpty()) null else kotlinx.serialization.json.JsonObject(extra.mapValues { kotlinx.serialization.json.JsonPrimitive(it.value) }),
        )
        scope.launch { learning.record(event) }
    }
}
