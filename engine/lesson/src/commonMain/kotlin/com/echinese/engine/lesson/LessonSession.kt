package com.echinese.engine.lesson

import com.echinese.core.data.api.LearningEvents
import com.echinese.core.data.api.SpeechRepository
import com.echinese.core.model.ParseIssues
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.Step
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.course.SectionKind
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
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepResolver
import com.echinese.engine.step.api.encodeResponse
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject

/** 课时播放器的界面状态（不可变，单向数据流）。 */
data class LessonState(
    val lessonId: String,
    val index: Int,
    val total: Int,
    /** 当前步骤的解析结果；空步骤（P1-16）时为 null，会话处于「本课暂无可学内容」态。 */
    val resolution: Resolution?,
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
    /** 本次作答的逐题记录（答题纸用）；跳过的题 skipped = true。 */
    val answers: List<LessonAnswer> = emptyList(),
    val skippedCategories: Set<String> = emptySet(),
    val finished: Boolean = false,
    val startedAtMs: Long = 0,
    val finishedAtMs: Long = 0,
    /** 本会话之前已完成的步数：续播 = 断点前的步数，错题重做 = 首轮整课的步数（进度条总数 + N）。 */
    val progressBefore: Int = 0,
    /** 错题重做：不计连对（XP 由 mode = Review 关掉）。 */
    val retry: Boolean = false,
    /** 是否为定级测试会话（REQ-014）：显示「还不认识」防瞎蒙按钮。 */
    val isPlacement: Boolean = false,
    /** 定级测点击「还不认识」的步骤 id：定级交卷计为答错，但不进 wrongStepIds（不进课末错题重做）。 */
    val unknownStepIds: List<String> = emptyList(),
) {
    /** 空步骤保护（P1-16）：没有可学内容时界面显示空态，不读取 [step]。 */
    val empty: Boolean get() = resolution == null
    val step: Step? get() = when (val r = resolution) {
        is Resolution.Playable -> r.step
        is Resolution.Unsupported -> r.step
        null -> null
    }
    /** 进度：含 [progressBefore] 的整课位置，分母 = progressBefore + total。 */
    val progress: Float get() {
        val all = progressBefore + total
        return if (all == 0) 1f else (progressBefore + index + if (phase == StepPhase.Answering) 0 else 1).toFloat() / all
    }
    /** 作答类步骤要先有答案才能检查；展示类和不支持的步骤直接继续。 */
    val answerable: Boolean get() = (resolution as? Resolution.Playable)?.plugin?.answerable == true
    /** 检查前还差的作答项数（插件自己的规则，例如多选还差几项）；null / 0 表示可以检查。 */
    val pendingCheckCount: Int?
        get() = (resolution as? Resolution.Playable)?.let { playable ->
            pendingCheckCountOf(playable.plugin, playable.payload, response)
        }
    val canCheck: Boolean
        get() = answerable && phase == StepPhase.Answering && response != null &&
            pendingCheckCount.let { it == null || it <= 0 }
    val accuracy: Float get() = if (answered == 0) 1f else correct.toFloat() / answered
    /** 星级：正确率 ≥90% 三星、≥70% 两星，其余一星（规则以后由后台配置）。 */
    val stars: Int get() = when { accuracy >= 0.9f -> 3; accuracy >= 0.7f -> 2; else -> 1 }
}

/**
 * 一道题的作答记录（完成页答题纸用）：[response] 是插件编码后的作答，[result] 是判分结果；
 * 跳过同类题时 [skipped] 为 true，且没有 [response] / [result]。
 */
data class LessonAnswer(
    val stepId: String,
    val response: JsonObject?,
    val result: ScoreResult?,
    val skipped: Boolean = false,
)

/**
 * 课时播放器（学习、复习、班级作业共用）。不认识任何具体题型：
 * 通过 [StepResolver] 找插件、[ScoringEngine] 判分、[LearningEvents] 记事件。
 */
class LessonSession(
    private val lesson: Lesson,
    private val catalog: StepCatalog,
    private val scoring: ScoringEngine,
    private val learning: LearningEvents,
    private val clock: Clock,
    private val scope: CoroutineScope,
    val mode: StepMode = StepMode.Learn,
    private val context: EventContext = EventContext("lesson", lesson.id),
    /** 每答对一题的 XP（规则以后由后台配置）。 */
    private val xpPerCorrect: Int = 10,
    /** 待出分服务（跟读、写作）；为 null 时待出分的题保持「AI 评分中」。 */
    private val pending: PendingScoreService? = null,
    /**
     * 本课的环节（按 SectionKind 顺序、只含出现过的）。续播 / 错题重做的课只含剩余 / 错题步骤，
     * 宿主要传整课的环节，标签行才完整（B-2）。
     */
    val sections: List<String> = lessonSections(lesson.steps),
    /** 见 [LessonState.progressBefore]。 */
    private val progressBefore: Int = 0,
    /** 见 [LessonState.retry]。 */
    val retry: Boolean = false,
    /** 跟读评测仓库：「我读对了」申诉（[event] 的 appeal）落库；为 null 时只记学习事件（B-5）。 */
    private val speech: SpeechRepository? = null,
    /** 定级测试标记（REQ-014）；为 true 或 lesson.id 带 placement: 前缀时启用「还不认识」按钮。 */
    val isPlacement: Boolean = false,
) {
    private val placementSession: Boolean = isPlacement || isPlacementLessonId(lesson.id)
    private val steps = lesson.steps
    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<LessonState> = _state
    private var stepStartedMs = clock.nowMs()
    /** 会话内事件递增序号（REQ-015）：避免同毫秒连续事件 id 碰撞。 */
    private var eventSeq: Long = 0L
    /** 当前题提交后拿到的待出分票据（跟读评测 id），申诉时用；换题清空。 */
    private var pendingTicket: String? = null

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

    /**
     * P1-16：空步骤列表不能 resolve(0)（会 IndexOutOfBounds）。会话直接进入空态，
     * 并把这次内容解析问题上报一次，宿主据此显示「本课暂无可学内容」。
     */
    private fun initialState(): LessonState {
        val startedAtMs = clock.nowMs()
        if (steps.isEmpty()) {
            reportEmptyLesson(lesson.id)
            return LessonState(
                lessonId = lesson.id,
                index = 0,
                total = 0,
                resolution = null,
                startedAtMs = startedAtMs,
                progressBefore = progressBefore,
                retry = retry,
                isPlacement = placementSession,
            )
        }
        return stateAt(
            0,
            LessonState(
                lessonId = lesson.id,
                index = 0,
                total = steps.size,
                resolution = resolve(0),
                startedAtMs = startedAtMs,
                progressBefore = progressBefore,
                retry = retry,
                isPlacement = placementSession,
            ),
        )
    }

    private fun stateAt(i: Int, base: LessonState) =
        base.copy(index = i, resolution = resolve(i), response = null, phase = StepPhase.Answering, result = null)

    fun onResponse(response: Any?) {
        val s = _state.value
        if (s.empty) return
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
            // 错题重做不计连对（09 第四节）
            combo = if (retry || graded == null) s.combo else if (ok) s.combo + 1 else 0,
            xp = s.xp + gain,
            xpGain = gain,
            wrongStepIds = if (graded != null && !ok) s.wrongStepIds + playable.step.id else s.wrongStepIds,
            answers = s.answers + LessonAnswer(playable.step.id, json, result),
        )
        record("answer", playable.step, json, result)
        if (result is ScoreResult.Pending) {
            pendingTicket = result.ticket
            pending?.submit(result, playable.step.scoring?.spec ?: kotlinx.serialization.json.JsonObject(emptyMap()), json)
        }
    }

    /**
     * 插件 / 宿主上报的学习事件（lookup、add_word、ask_ai、appeal……）：记一条事件（Preview 模式忽略）。
     * [EVENT_APPEAL]（跟读「我读对了」）另外调用 [speech] 的申诉：评测 id 取 extra 的 [EXTRA_ASSESSMENT_ID]，
     * 没有就用本题提交时的待出分票据；字序号取 extra 的 [EXTRA_INDEX]。两者缺一就只记事件。
     */
    fun event(kind: String, extra: Map<String, String> = emptyMap()) {
        if (mode == StepMode.Preview) return
        val s = _state.value
        val step = s.step ?: return
        record(kind, step, null, s.result, extra)
        if (kind != EVENT_APPEAL) return
        val assessmentId = extra[EXTRA_ASSESSMENT_ID] ?: pendingTicket ?: return
        val index = extra[EXTRA_INDEX]?.toIntOrNull() ?: return
        val repo = speech ?: return
        scope.launch { repo.appeal(assessmentId, listOf(index)) }
    }

    /** 展开第 [index] 条提示（0 起）：记一条 hint_used 学习事件（Preview 模式忽略）。 */
    fun hintUsed(index: Int) = event(EVENT_HINT_USED, mapOf(EXTRA_INDEX to index.toString()))

    /** 继续：进入下一个没被跳过的步骤；没有了就结束。 */
    fun next() {
        val s = _state.value
        val step = s.step ?: return
        if (s.answerable && s.phase == StepPhase.Answering) return
        if (!s.answerable) record("view", step, null, null)
        advance(s)
    }

    /** 「现在不方便听 / 说」：本课剩下的同类题都跳过，不计分不算错。 */
    fun skipCategory(category: String) {
        val current = _state.value
        val step = current.step ?: return
        val s = current.copy(
            skippedCategories = current.skippedCategories + category,
            answers = current.answers + LessonAnswer(step.id, null, null, skipped = true),
        )
        record("skip", step, null, null, mapOf("category" to category))
        advance(s)
    }

    /**
     * 定级测试「还不认识」（REQ-014）：直接记该题答错并推进下一题，不弹连对动画、
     * 不进 wrongStepIds（不进课末错题重做）、发 dont_know 事件（不进错题本）。
     */
    fun dontKnow() {
        val current = _state.value
        if (!placementSession || !current.answerable || current.phase != StepPhase.Answering) return
        val playable = current.resolution as? Resolution.Playable ?: return
        val wrong = ScoreResult.Graded(score = 0.0, max = 1.0)
        val next = current.copy(
            answered = current.answered + 1,
            combo = 0,
            xpGain = 0,
            unknownStepIds = current.unknownStepIds + playable.step.id,
            answers = current.answers + LessonAnswer(playable.step.id, null, wrong),
        )
        record(EVENT_DONT_KNOW, playable.step, null, wrong)
        advance(next)
    }

    private fun advance(s: LessonState) {
        val step = s.step ?: return
        var i = s.index + 1
        while (i < steps.size && steps[i].skippable != null && steps[i].skippable in s.skippedCategories) i++
        stepStartedMs = clock.nowMs()
        pendingTicket = null
        _state.value = if (i >= steps.size) {
            s.copy(finished = true, phase = StepPhase.Checked, finishedAtMs = clock.nowMs()).also {
                recordComplete(step, mapOf("stars" to it.stars.toString(), "xp" to it.xp.toString()))
            }
        } else {
            stateAt(i, s)
        }
    }

    /** 错题再练：用本课答错的步骤组成一节新课。 */
    fun retryLesson(): Lesson = lesson.copy(id = lesson.id + "#retry", steps = steps.filter { it.id in _state.value.wrongStepIds })

    private fun record(kind: String, step: Step, response: JsonObject?, result: ScoreResult?, extra: Map<String, String> = emptyMap()) {
        if (mode == StepMode.Preview) return
        scope.launch { learning.record(eventFor(kind, step, response, result, extra)) }
    }

    /**
     * P2 ④：完成写入用 ATOMIC 启动并切到 NonCancellable：播放器 Composable 离开组合时
     * rememberCoroutineScope 会被取消，但已经启动 / 排队的 complete 事件仍要写完。
     * 作用域归属不变（仍用会话传入的 [scope]）。
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun recordComplete(step: Step, extra: Map<String, String>) {
        if (mode == StepMode.Preview) return
        val event = eventFor("complete", step, null, null, extra)
        scope.launch(start = CoroutineStart.ATOMIC) {
            withContext(NonCancellable) { learning.record(event) }
        }
    }

    private fun eventFor(
        kind: String,
        step: Step,
        response: JsonObject?,
        result: ScoreResult?,
        extra: Map<String, String>,
    ): LearningEvent {
        val now = clock.nowMs()
        val seq = ++eventSeq
        // 契约 repos：环节与题目来源随事件带上，作答桥接据此写 Attempt.context.sectionKind / tag。
        val allExtra = extra + listOfNotNull(step.section?.let { "section" to it }, step.tag?.let { "tag" to it })
        return LearningEvent(
            id = "${lesson.id}:${step.id}:$kind:$now:$seq",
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
            extra = if (allExtra.isEmpty()) null else JsonObject(allExtra.mapValues { kotlinx.serialization.json.JsonPrimitive(it.value) }),
        )
    }

    companion object {
        /** 跟读「我读对了」申诉事件（插件通过 StepHost.event 上报）。 */
        const val EVENT_APPEAL = "appeal"
        /** 展开提示事件（课时页面点「提示」时上报，序号见 [EXTRA_INDEX]）。 */
        const val EVENT_HINT_USED = "hint_used"
        /** 定级测「还不认识」事件（不进错题本，REQ-014）。 */
        const val EVENT_DONT_KNOW = "dont_know"
        /** appeal 事件 extra：评测 id（判分结果 detail 里带的 assessmentId；缺失时用待出分票据）。 */
        const val EXTRA_ASSESSMENT_ID = "assessmentId"
        /** appeal / hint_used 事件 extra：序号（0 起：申诉的字序号 / 展开的提示序号）。 */
        const val EXTRA_INDEX = "index"
    }
}

/**
 * P1-16：空步骤课时的解析问题。空会话上报一次；宿主在创建播放器前就识别出空课时时
 * 也调用这里上报一次，避免内容问题因为提前拦截而丢失。
 */
fun reportEmptyLesson(lessonId: String) {
    ParseIssues.report("Lesson[$lessonId].steps: empty")
}

/** 以类型擦除的方式询问插件的待完成项数（引擎持有 StepPlugin<*, *>）。 */
@Suppress("UNCHECKED_CAST")
private fun pendingCheckCountOf(plugin: StepPlugin<*, *>, payload: Any, response: Any?): Int? =
    (plugin as StepPlugin<Any, Any>).pendingCheckCount(payload, response)

/**
 * 只保留步骤里出现过的环节：按 [SectionKind.ALL] 排序、去重，不认识的环节按出现顺序排在最后。
 * 课时页的环节标签行、「环节 k / n」都按这个列表算；续播 / 重做时宿主用整课的步骤算好传给 [LessonSession.sections]。
 */
fun lessonSections(steps: List<Step>): List<String> = orderSections(steps.mapNotNull { it.section })

fun orderSections(kinds: List<String>): List<String> {
    val present = kinds.filter { it.isNotBlank() }.distinct()
    return SectionKind.ALL.filter { it in present } + present.filter { it !in SectionKind.ALL }
}

private const val PLACEMENT_PREFIX = "placement:"

/** 识别定级测试播放 id（支持 placement:... 与 PlayIds.items("placement:...", ...)）。 */
internal fun isPlacementLessonId(lessonId: String): Boolean =
    lessonId.startsWith(PLACEMENT_PREFIX) ||
        (PlayIds.parse(lessonId) as? PlayIds.Target.Items)?.key?.startsWith(PLACEMENT_PREFIX) == true
