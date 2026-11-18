package com.echinese.engine.exam.session

import com.echinese.core.data.api.LearningRepository
import com.echinese.core.model.Registry
import com.echinese.core.model.content.ScoringSpec
import com.echinese.core.model.content.Step
import com.echinese.core.model.exam.Group
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.exam.Section
import com.echinese.core.model.ext.NavigationPolicy
import com.echinese.core.model.ext.Position
import com.echinese.core.model.ext.TimerOutcome
import com.echinese.core.model.ext.TimerState
import com.echinese.core.model.ext.TimingPolicy
import com.echinese.core.model.learning.EventContext
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.api.Clock
import com.echinese.engine.exam.api.ExamResult
import com.echinese.engine.exam.api.ExamSession
import com.echinese.engine.exam.api.ExamState
import com.echinese.engine.exam.api.ItemMark
import com.echinese.engine.exam.api.SectionResult
import com.echinese.engine.exam.api.SheetCell
import com.echinese.engine.exam.navigation.FreeNavigation
import com.echinese.engine.exam.timing.UntimedTiming
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepResolver
import com.echinese.engine.step.api.encodeResponse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.roundToInt

/**
 * 考试会话的默认实现：按 [Paper] 的分部 → 题组 → 题目顺序播放。
 * 计时和翻页规则都从注册表按 `paper.timing` / `paper.navigation` 选择；
 * 未注册时分别降级为 [UntimedTiming] / [FreeNavigation]。
 * 同一个实现同时支持练习模式和考试模式，差别只在 [ExamState.practice] 与暂停。
 */
class DefaultExamSession(
    override val paper: Paper,
    private val practice: Boolean,
    private val catalog: StepCatalog,
    private val scoring: ScoringEngine,
    timing: Registry<TimingPolicy>,
    navigation: Registry<NavigationPolicy>,
    private val learning: LearningRepository,
    private val clock: Clock,
    private val scope: CoroutineScope,
) : ExamSession {
    private val timingPolicy: TimingPolicy = timing[paper.timing] ?: timing[UntimedTiming.type] ?: UntimedTiming
    private val navigationPolicy: NavigationPolicy = navigation[paper.navigation] ?: navigation[FreeNavigation.type] ?: FreeNavigation
    override val sectionSubmit: Boolean get() = navigationPolicy.sectionSubmit

    /** 整卷顺序的有效题目位置；空题组不占位置。 */
    private val positions: List<Position> = buildList {
        paper.sections.forEachIndexed { sectionIndex, section ->
            section.groups.forEachIndexed { groupIndex, group ->
                group.items.forEachIndexed { itemIndex, _ ->
                    add(Position(sectionIndex, groupIndex, itemIndex))
                }
            }
        }
    }
    private val indexOfPosition: Map<Position, Int> = positions.withIndex().associate { it.value to it.index }
    private val firstPositionBySection: Map<Int, Position> =
        positions.groupBy { it.section }.mapValues { it.value.first() }
    private val positionOfItem: Map<String, Position> = buildMap {
        positions.forEach { position ->
            val itemId = item(position).id
            if (!containsKey(itemId)) put(itemId, position)
        }
    }
    private val groupById: Map<String, Group> = buildMap {
        paper.sections.forEach { section ->
            section.groups.forEach { group ->
                if (!containsKey(group.id)) put(group.id, group)
            }
        }
    }

    private val startedAtMs: Long = clock.nowMs()
    private val _state = MutableStateFlow(
        ExamState(
            paperId = paper.id,
            practice = practice,
            position = positions.firstOrNull() ?: Position(0, 0, 0),
            timer = initialTimer(),
            startedAtMs = startedAtMs,
        ),
    )
    override val state: StateFlow<ExamState> = _state

    private val _result = MutableStateFlow<ExamResult?>(null)
    override val result: StateFlow<ExamResult?> = _result

    private fun initialTimer(): TimerState {
        val base = timingPolicy.initial(paper)
        val firstSection = positions.firstOrNull()?.section ?: 0
        return paper.sections.getOrNull(firstSection)?.let { timingPolicy.onSectionEnter(base, it) } ?: base
    }

    override fun section(index: Int): Section = paper.sections[index]

    override fun group(position: Position): Group = paper.sections[position.section].groups[position.group]

    override fun item(position: Position): Step = group(position).items[position.item]

    override fun resolve(position: Position): Resolution =
        StepResolver.resolve(item(position), catalog, StepMode.Exam)

    override fun sheet(): List<SheetCell> = positions.mapIndexed { index, position ->
        val itemId = item(position).id
        val mark = when {
            itemId in _state.value.flagged -> ItemMark.Flagged
            itemId in _state.value.responses -> ItemMark.Answered
            else -> ItemMark.Unanswered
        }
        SheetCell(itemId = itemId, number = index + 1, position = position, mark = mark)
    }

    override fun onResponse(itemId: String, response: Any?) {
        val s = _state.value
        val position = positionOfItem[itemId] ?: return
        if (s.finished || position.section in s.submittedSections) return
        val responses = if (response == null) s.responses - itemId else s.responses + (itemId to response)
        _state.value = s.copy(responses = responses)
    }

    override fun toggleFlag(itemId: String) {
        val s = _state.value
        if (s.finished || itemId !in positionOfItem) return
        val flagged = if (itemId in s.flagged) s.flagged - itemId else s.flagged + itemId
        _state.value = s.copy(flagged = flagged)
    }

    override fun go(to: Position): Boolean {
        val s = _state.value
        indexOfPosition[to] ?: return false
        if (to == s.position) return true
        // 交卷后是回看（成绩报告解析），不受翻页策略限制
        if (!s.finished && !navigationPolicy.canGo(s.position, to, s.submittedSections)) return false
        val timer = if (s.finished || to.section == s.position.section) {
            s.timer
        } else {
            paper.sections.getOrNull(to.section)?.let { timingPolicy.onSectionEnter(s.timer, it) } ?: s.timer
        }
        _state.value = s.copy(position = to, timer = timer)
        return true
    }

    override fun next(): Boolean = move(1)

    override fun prev(): Boolean = move(-1)

    private fun move(delta: Int): Boolean {
        val index = indexOfPosition[_state.value.position] ?: return false
        val target = positions.getOrNull(index + delta) ?: return false
        return go(target)
    }

    override fun canPlayAudio(groupId: String): Boolean {
        val group = groupById[groupId] ?: return false
        if (_state.value.finished) return false
        val limit = navigationPolicy.audioPlays(group) ?: return true
        return (_state.value.audioPlays[groupId] ?: 0) < limit
    }

    override fun onAudioPlayed(groupId: String) {
        val s = _state.value
        if (!canPlayAudio(groupId)) return
        _state.value = s.copy(audioPlays = s.audioPlays + (groupId to ((s.audioPlays[groupId] ?: 0) + 1)))
    }

    override fun tick(elapsedSec: Int) {
        val s = _state.value
        if (s.finished || s.timer.paused) return
        when (val outcome = timingPolicy.tick(s.timer, elapsedSec.coerceAtLeast(0))) {
            is TimerOutcome.Running -> _state.value = s.copy(timer = outcome.state)
            is TimerOutcome.SectionExpired -> {
                _state.value = s.copy(timer = outcome.state)
                submitSection()
            }
            is TimerOutcome.PaperExpired -> {
                _state.value = s.copy(timer = outcome.state)
                submit()
            }
        }
    }

    override fun pause() {
        val s = _state.value
        if (!s.practice || s.finished || s.timer.paused || !timingPolicy.pausable(s.practice)) return
        _state.value = s.copy(timer = s.timer.copy(paused = true))
    }

    override fun resume() {
        val s = _state.value
        if (s.finished || !s.timer.paused) return
        _state.value = s.copy(timer = s.timer.copy(paused = false))
    }

    override fun submitSection() {
        val s = _state.value
        if (s.finished) return
        val current = s.position.section
        if (paper.sections.getOrNull(current) == null) {
            submit()
            return
        }
        val submitted = if (navigationPolicy.sectionSubmit) s.submittedSections + current else s.submittedSections
        val next = (current + 1 until paper.sections.size).firstOrNull { it in firstPositionBySection }
        if (next == null) {
            _state.value = s.copy(submittedSections = submitted)
            submit()
            return
        }
        val timer = timingPolicy.onSectionEnter(s.timer, paper.sections[next])
        _state.value = s.copy(
            position = firstPositionBySection.getValue(next),
            submittedSections = submitted,
            timer = timer,
        )
    }

    override fun submit() {
        val s = _state.value
        if (s.finished) return
        val now = clock.nowMs()
        val scored = positions.map { position ->
            val step = item(position)
            ScoredItem(position, step, scoreItem(position, step, s.responses[step.id]))
        }
        val sectionResults = paper.sections.mapIndexed { index, section ->
            sectionResult(section, scored.filter { it.position.section == index })
        }
        val total = sectionResults.sumOf { it.score }
        val passLine = paper.scoring.passLine
        val examResult = ExamResult(
            paperId = paper.id,
            total = total,
            totalMax = paper.scoring.totalMax,
            passed = passLine?.let { total >= it },
            sections = sectionResults,
            items = scored.associate { it.step.id to it.result },
            pendingItemIds = scored.filter { it.result is ScoreResult.Pending }.map { it.step.id },
            durationSec = ((now - s.startedAtMs).coerceAtLeast(0) / 1000L).toInt(),
        )
        _state.value = s.copy(finished = true, finishedAtMs = now)
        _result.value = examResult
        recordSubmit(now)
    }

    private fun scoreItem(position: Position, step: Step, response: Any?): ScoreResult {
        if (response == null) {
            val scoring = step.scoring ?: return ScoreResult.Ungraded
            return ScoreResult.Graded(score = 0.0, max = unansweredMax(scoring))
        }
        val playable = resolve(position) as? Resolution.Playable ?: return ScoreResult.Ungraded
        return scoring.score(playable.step.scoring, encodeResponse(playable.plugin, response))
    }

    /**
     * 未作答题的满分，必须和该题判分规则一致，否则分部得分率的分母会被低估：
     * 规则参数里有 max 用 max；填空 / 多空题（per_blank）按空数（answers 的长度）；其余按 1。
     */
    private fun unansweredMax(scoring: ScoringSpec): Double {
        val explicit = (scoring.spec["max"] as? JsonPrimitive)?.content?.toDoubleOrNull()
        if (explicit != null && explicit > 0.0) return explicit
        if (scoring.rule == PER_BLANK_RULE) {
            val blanks = (scoring.spec["answers"] as? JsonArray)?.size ?: 0
            if (blanks > 0) return blanks.toDouble()
        }
        return DEFAULT_ITEM_MAX
    }

    private fun sectionResult(section: Section, items: List<ScoredItem>): SectionResult {
        val graded = items.mapNotNull { it.result as? ScoreResult.Graded }
        val correct = graded.count { it.correct }
        val configuredMax = paper.scoring.sectionMax[section.id]
        val score = if (configuredMax == null) {
            correct
        } else {
            val maxSum = graded.sumOf { it.max }
            if (maxSum <= 0.0) 0 else (graded.sumOf { it.score } / maxSum * configuredMax).roundToInt()
        }
        return SectionResult(
            sectionId = section.id,
            score = score,
            max = configuredMax ?: items.size,
            correct = correct,
            count = items.size,
        )
    }

    private fun recordSubmit(now: Long) {
        val event = LearningEvent(
            id = "${paper.id}:exam_submit:$now",
            atMs = now,
            kind = "exam_submit",
            context = EventContext("exam", paper.id),
            durationMs = now - startedAtMs,
        )
        scope.launch { learning.record(event) }
    }
}

/** 判分中间结果：原始位置 + 原步骤 + 逐题判分。 */
private data class ScoredItem(val position: Position, val step: Step, val result: ScoreResult)

/** 填空 / 多空题的判分规则名；只有它的 answers 表示「每个空的可接受答案」。 */
private const val PER_BLANK_RULE = "per_blank"

/** 规则没有提供满分的题目按一题一分计。 */
private const val DEFAULT_ITEM_MAX = 1.0
