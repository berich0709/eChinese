package com.echinese.engine.exam.api

import com.echinese.core.model.content.Step
import com.echinese.core.model.exam.Group
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.exam.Section
import com.echinese.core.model.ext.Position
import com.echinese.core.model.ext.TimerState
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.step.api.Resolution
import kotlinx.coroutines.flow.StateFlow

/*
 * 考试引擎契约（只读）。模考、分部练、定级测试、班级统一考试都用它播放一张 [Paper]。
 * 和课时播放器的区别：可以前后翻题、有计时、有答题卡、考试模式作答中不显示对错、交卷后统一判分。
 * 计时和翻页规则不写死，由 TimingPolicy / NavigationPolicy（core:model ext）按 paper.timing / paper.navigation 选择。
 */

/** 考试作答状态（不可变）。题目用 itemId（Step.id）标识，在整张试卷内唯一。 */
data class ExamState(
    val paperId: String,
    /** true：练习模式（可暂停、交卷前可以看对错由界面决定）；false：考试模式。 */
    val practice: Boolean,
    val position: Position,
    /** itemId → 插件给出的原始作答（回到这题时原样交回插件渲染）；没作答的题不在表里。 */
    val responses: Map<String, Any> = emptyMap(),
    /** 用户标记「待检查」的题。 */
    val flagged: Set<String> = emptySet(),
    /** 已交卷（锁定）的分部下标；只有 NavigationPolicy.sectionSubmit 为 true 时才会按分部交。 */
    val submittedSections: Set<Int> = emptySet(),
    val timer: TimerState,
    /** groupId → 材料音频已播放次数（配合 NavigationPolicy.audioPlays 限制）。 */
    val audioPlays: Map<String, Int> = emptyMap(),
    val finished: Boolean = false,
    val startedAtMs: Long = 0,
    val finishedAtMs: Long = 0,
)

/** 一道题在答题卡上的状态。 */
enum class ItemMark { Unanswered, Answered, Flagged }

/** 答题卡的一格。[number] 是整卷题号（从 1 开始）。 */
data class SheetCell(val itemId: String, val number: Int, val position: Position, val mark: ItemMark)

/** 分部成绩。[score] 已按 PaperScoring.sectionMax 换算；没有配置满分时等于答对题数。 */
data class SectionResult(val sectionId: String, val score: Int, val max: Int, val correct: Int, val count: Int)

/**
 * 交卷结果。
 * - 分部得分 = round(本分部各题 Graded.score 之和 / 各题 Graded.max 之和 × 分部满分)，未作答按 0 分计入分母；
 * - [total] = 各分部得分之和；[passed] 在 PaperScoring.passLine 为空时为 null；
 * - 待出分的题（写作、口语）不计入分部得分，列在 [pendingItemIds]，回填后由成绩回写（K-08）更新。
 */
data class ExamResult(
    val paperId: String,
    val total: Int,
    val totalMax: Int,
    val passed: Boolean?,
    val sections: List<SectionResult>,
    /** itemId → 逐题判分结果（成绩报告、解析用）。 */
    val items: Map<String, ScoreResult>,
    val pendingItemIds: List<String>,
    val durationSec: Int,
)

/**
 * 考试会话。界面（K-04）只读 [state] / [result] 并调用这些方法，不自己算计时、翻页和分数。
 * 实现不认识任何具体题型：通过 StepResolver 找插件、ScoringEngine 判分。
 */
interface ExamSession {
    val paper: Paper
    val state: StateFlow<ExamState>
    /** 交卷后才有值。 */
    val result: StateFlow<ExamResult?>
    /** 是否按分部交卷（来自翻页策略）：true 时答题卡底部是「交本部分」，false 时是「交卷」。 */
    val sectionSubmit: Boolean

    fun section(index: Int): Section
    fun group(position: Position): Group
    fun item(position: Position): Step
    /** 当前题的插件解析结果（考试模式解析，不支持的题型给出 Unsupported，界面显示降级卡片）。 */
    fun resolve(position: Position): Resolution

    /** 整卷题号顺序的答题卡。 */
    fun sheet(): List<SheetCell>

    /** 插件作答变化；null 表示清空本题作答。已交卷的分部忽略。 */
    fun onResponse(itemId: String, response: Any?)
    fun toggleFlag(itemId: String)

    /** 跳到某题；翻页策略不允许时返回 false 且不移动。 */
    fun go(to: Position): Boolean
    /** 下一题 / 上一题（跨题组、跨分部），到头或策略不允许时返回 false。 */
    fun next(): Boolean
    fun prev(): Boolean

    /** 材料音频还能不能播放；播放开始时调 [onAudioPlayed] 记一次。 */
    fun canPlayAudio(groupId: String): Boolean
    fun onAudioPlayed(groupId: String)

    /** 每秒调用一次（由界面的计时循环驱动，时间来自注入的 Clock）；时间到时自动交分部或交卷。 */
    fun tick(elapsedSec: Int = 1)
    /** 只有练习模式且计时策略允许时生效。 */
    fun pause()
    fun resume()

    /** 交当前分部（sectionSubmit 策略），并进入下一分部；最后一个分部等同 [submit]。 */
    fun submitSection()
    /** 交卷：逐题判分 → 生成 [result] → 记学习事件。重复调用无效。 */
    fun submit()
}
