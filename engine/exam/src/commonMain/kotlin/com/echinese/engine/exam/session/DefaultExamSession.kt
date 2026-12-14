package com.echinese.engine.exam.session

import com.echinese.core.data.api.LearningEvents
import com.echinese.core.model.Registry
import com.echinese.core.model.play.Step
import com.echinese.core.model.play.Group
import com.echinese.core.model.play.Paper
import com.echinese.core.model.play.Section
import com.echinese.core.model.ext.NavigationPolicy
import com.echinese.core.model.ext.Position
import com.echinese.core.model.ext.TimerOutcome
import com.echinese.core.model.ext.TimerState
import com.echinese.core.model.ext.TimingPolicy
import com.echinese.core.model.learning.EventContext
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.platform.api.Clock
import com.echinese.engine.exam.api.ExamResult
import com.echinese.engine.exam.api.ExamSession
import com.echinese.engine.exam.api.ExamState
import com.echinese.engine.exam.api.ItemMark
import com.echinese.engine.exam.api.SheetCell
import com.echinese.engine.exam.navigation.FreeNavigation
import com.echinese.engine.exam.timing.UntimedTiming
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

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
    private val learning: LearningEvents,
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

    private var startedAtMs: Long = clock.nowMs()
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

    /**
     * P1-15：当前计时器的墙钟截止时刻。剩余时间始终用 `deadline - clock.nowMs()` 现算，
     * 不依赖界面每秒传入的 elapsedSec；主线程卡顿或切后台后回来，计时也不会偏离真实时间。
     */
    private var deadlineAtMs: Long = startedAtMs + _state.value.timer.remaining.coerceAtLeast(0) * 1000L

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
        indexOfPosition[to] ?: return false
        if (to == _state.value.position) return true
        // 翻页前先把当前计时按墙钟结算，离开分部时那段时间才算在当前分部上（P1-15）。
        settleClock()
        val s = _state.value
        // 交卷后是回看（成绩报告解析），不受翻页策略限制
        if (!s.finished && !navigationPolicy.canGo(s.position, to, s.submittedSections)) return false
        val switchSection = !s.finished && to.section != s.position.section
        val timer = if (!switchSection) {
            s.timer
        } else {
            paper.sections.getOrNull(to.section)?.let { timingPolicy.onSectionEnter(s.timer, it) } ?: s.timer
        }
        _state.value = s.copy(position = to, timer = timer)
        if (switchSection) resetDeadline(timer)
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

    @Suppress("UNUSED_PARAMETER")
    override fun tick(elapsedSec: Int) {
        settleClock()
    }

    /**
     * RB-5（P0-4）草稿恢复：把原开考时刻、作答、位置和进度放回会话，并按 [timer] 的剩余秒数
     * 从当前时刻重新起算截止时刻。调用方负责把草稿里的计时器快照按墙钟差调整到恢复时刻；
     * 恢复后仍需调 [tick]，到点的试卷或分部会自动交。
     */
    fun restore(
        startedAtMs: Long,
        position: Position,
        responses: Map<String, Any>,
        flagged: Set<String> = emptySet(),
        submittedSections: Set<Int> = emptySet(),
        audioPlays: Map<String, Int> = emptyMap(),
        timer: TimerState = _state.value.timer,
    ) {
        val s = _state.value
        if (s.finished) return
        val validPosition = position.takeIf { it in indexOfPosition } ?: s.position
        _state.value = s.copy(
            position = validPosition,
            responses = responses.filterKeys { it in positionOfItem },
            flagged = flagged.filterTo(LinkedHashSet()) { it in positionOfItem },
            submittedSections = submittedSections.filterTo(LinkedHashSet()) { it in paper.sections.indices },
            audioPlays = audioPlays.filterKeys { it in groupById },
            timer = timer,
            startedAtMs = startedAtMs,
        )
        this.startedAtMs = startedAtMs
        deadlineAtMs = clock.nowMs() + timer.remaining.coerceAtLeast(0) * 1000L
    }

    /** 按墙钟把当前计时器结算到现在，超时则自动交分部 / 交卷。 */
    private fun settleClock() {
        when (val outcome = applyClock()) {
            is TimerOutcome.SectionExpired -> advanceSection()
            is TimerOutcome.PaperExpired -> submit()
            else -> Unit
        }
    }

    /**
     * 用截止时刻算出现在还剩几秒，把差值交给计时策略扣减并给出超时类型。
     * 暂停或已交卷时不动；不计时试卷的剩余时间始终为 0，不会超时。
     */
    private fun applyClock(): TimerOutcome? {
        val s = _state.value
        if (s.finished || s.timer.paused) return null
        val remaining = remainingSeconds(clock.nowMs())
        val elapsed = (s.timer.remaining - remaining).coerceAtLeast(0)
        return when (val outcome = timingPolicy.tick(s.timer, elapsed)) {
            is TimerOutcome.Running -> {
                _state.value = s.copy(timer = outcome.state)
                null
            }
            is TimerOutcome.SectionExpired -> {
                _state.value = s.copy(timer = outcome.state)
                outcome
            }
            is TimerOutcome.PaperExpired -> {
                _state.value = s.copy(timer = outcome.state)
                outcome
            }
        }
    }

    /** 现在离截止时刻还有多少秒；向上取整，避免最后一个整秒提前变成 0。 */
    private fun remainingSeconds(now: Long): Int {
        val left = deadlineAtMs - now
        return if (left <= 0L) 0 else ((left + 999L) / 1000L).toInt()
    }

    /** 换计时器（进入新分部 / 暂停后继续）时，从当前剩余秒数重新起算截止时刻。 */
    private fun resetDeadline(timer: TimerState) {
        deadlineAtMs = clock.nowMs() + timer.remaining.coerceAtLeast(0) * 1000L
    }

    override fun pause() {
        val s = _state.value
        if (!s.practice || s.finished || s.timer.paused || !timingPolicy.pausable(s.practice)) return
        when (val outcome = applyClock()) {
            is TimerOutcome.SectionExpired -> {
                advanceSection()
                return
            }
            is TimerOutcome.PaperExpired -> {
                submit()
                return
            }
            else -> Unit
        }
        val current = _state.value
        if (current.finished) return
        _state.value = current.copy(timer = current.timer.copy(paused = true))
    }

    override fun resume() {
        val s = _state.value
        if (s.finished || !s.timer.paused) return
        val timer = s.timer.copy(paused = false)
        _state.value = s.copy(timer = timer)
        resetDeadline(timer)
    }

    override fun submitSection() {
        if (_state.value.finished) return
        // 手动交分部前也按墙钟结算：这里到点的那部分时间属于当前分部，不能带到下一分部。
        val outcome = applyClock()
        if (outcome is TimerOutcome.PaperExpired) {
            submit()
            return
        }
        advanceSection()
    }

    /** 锁定当前分部并进入下一个分部；最后一个分部时交卷。不做计时结算。 */
    private fun advanceSection() {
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
        resetDeadline(timer)
    }

    override fun submit() {
        val s = _state.value
        if (s.finished) return
        val now = clock.nowMs()
        val examResult = examResult(
            paper = paper,
            positions = positions,
            responses = s.responses,
            resolve = ::resolve,
            scoring = scoring,
            nowMs = now,
            startedAtMs = s.startedAtMs,
        )
        _state.value = s.copy(finished = true, finishedAtMs = now)
        _result.value = examResult
        recordSubmit(now)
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
