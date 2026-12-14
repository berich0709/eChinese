package com.echinese.core.data.study

import com.echinese.core.data.api.LearningEvents
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.learn.LearnEventReporter
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.AttemptContext
import com.echinese.core.model.study.AttemptSource
import com.echinese.core.model.account.LocalOwner
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.study.TodayKind
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/*
 * 学习事件 → 学习记录（重构 W-05：直接实现 [LearningEvents]，不再经过旧学习仓库）。
 *
 * 课时播放器（engine:lesson）只认 [LearningEvents]；本类把事件写成 [Attempt] 交给 [StudyRepository.record]，
 * 掌握度、预计分数、今日计划都从考点维度的作答算出来。
 *
 * 转换规则（docs/sop/09 一课的详细设计.md「每一步产生的数据」）：
 * - answer：correct = Graded.score ≥ max；Pending / Ungraded 为 null（待出分，不能算错）；
 * - skip：correct = null，response = {"skipped": 类别}，不计入正确率；
 * - view：展示类步骤看完，correct = null、response = null；
 * - complete：不是作答，只用来结算环节进度（见 [completeSections]），不写 Attempt；
 * - add_word：加入生词本 → 收藏被查字的考点（事件 extra 的 pointId；旧事件回退到 [LearningEvent.knowledge] 第一个），不写作答；
 * - 其余 kind（lookup、appeal、exam_submit…）只丢弃，后端联调时再定上报。
 *
 * 只有 context.id 能按 [PlayIds] 解析出播放目标时才转换；旧课时 / 考试等不受影响。
 * sectionKind / tag 取事件 extra（由 Item.toStep(section = …) 带上）。
 */

class AttemptRecorder(
    private val study: StudyRepository,
    private val clock: Clock = defaultStudyClock(),
    /** 本机学习数据归属；换账号 / 退出后，上一个 owner 的播放统计不能再算到新 owner 头上。 */
    private val owner: () -> String = { LocalOwner.GUEST },
    /** 后端课程学习记录上报（CT-3）；为 null / 本地课 / 游客时不产生上报事件。 */
    private val learnReporter: LearnEventReporter? = null,
) : LearningEvents {

    /** 串行化播放内的环节统计与作答写入；播放器可能从多个协程 record。 */
    private val lock = Mutex()

    /** 本次播放（context.id = PlayIds）里各环节的首轮正确率统计。complete 后清掉。 */
    private val plays = mutableMapOf<String, PlayTally>()

    /** [plays] 属于哪个 owner；owner 变了先清空。 */
    private var playsOwner: String = owner()

    override suspend fun record(event: LearningEvent) {
        // 查词 / 加入生词本等非作答事件：目前只有「加入生词本」有本地落点（收藏考点），其余丢弃。
        if (event.kind == KIND_ADD_WORD) {
            // 查词面板把被查字的考纲考点放在 extra.pointId；旧事件没有时退回步骤的第一个考点。
            val pointId = extra(event, KEY_POINT_ID)?.takeIf { it.isNotBlank() }
                ?: event.knowledge.firstOrNull()?.takeIf { it.isNotBlank() }
            if (pointId != null) study.setFavorite(pointId, true)
            return
        }

        lock.withLock {
            discardingStalePlays()
            // 先记后端上报事件：engine:lesson 没有单独的「开始课」事件，第一条事件就是开始。
            val completed = learnReporter?.record(event) == true
            // 整课完成时立刻触发上传：播放器走完最后一步的同一帧会离开组合、取消自己的协程，
            // 本地落库若先被取消就再也走不到上传；上传在应用级作用域里跑，不跟随这次取消。
            if (completed) learnReporter?.uploadAfterLesson()
            handlePlaybackEvent(event)
        }
    }

    /** 作答 / 跳题 / 展示 / 完成 → 本机学习记录（与上报无关的原有逻辑）。 */
    private suspend fun handlePlaybackEvent(event: LearningEvent) {
        val target = PlayIds.parse(event.context.id) ?: return
        if (event.kind == KIND_COMPLETE) {
            when (target) {
                is PlayIds.Target.Lesson -> completeSections(event, target)
                is PlayIds.Target.Today -> completeTodaySections(event, target)
                is PlayIds.Target.Items -> plays.remove(event.context.id)
            }
            return
        }
        val attempt = toAttempt(event, target) ?: return
        // 今天的播放里只有「新内容」段的步骤带环节（复习 / 提分练习不带），同样要统计并记环节完成。
        if (target !is PlayIds.Target.Items) trackSection(event, attempt)
        study.record(listOf(attempt))
    }

    // ── 事件 → 作答 ──

    private fun toAttempt(event: LearningEvent, target: PlayIds.Target): Attempt? {
        if (event.kind != KIND_ANSWER && event.kind != KIND_SKIP && event.kind != KIND_VIEW) return null
        val graded = event.result as? ScoreResult.Graded
        val response: JsonObject? = when (event.kind) {
            KIND_ANSWER -> event.response
            KIND_SKIP -> buildJsonObject { put(KEY_SKIPPED, extra(event, KEY_CATEGORY).orEmpty()) }
            else -> null
        }
        return Attempt(
            id = event.id,
            // 事件时间就是作答时间；没有时间戳的旧事件用注入时钟兜底。
            atMs = event.atMs.takeIf { it > 0L } ?: clock.nowMs(),
            itemId = event.itemId ?: event.context.id,
            itemVersion = event.itemVersion ?: 1,
            pointIds = event.knowledge,
            response = response,
            // answer 的判分结果：Graded 才有对错；Pending 等返回 null，由引擎显示「评分中」。
            correct = if (event.kind == KIND_ANSWER) graded?.correct else null,
            score = graded?.score,
            durationMs = event.durationMs ?: 0,
            context = attemptContext(event, target),
        )
    }

    private fun attemptContext(event: LearningEvent, target: PlayIds.Target): AttemptContext {
        val sectionKind = extra(event, KEY_SECTION)
        val tag = extra(event, KEY_TAG)
        val courseId = event.context.courseId
        return when (target) {
            is PlayIds.Target.Lesson -> AttemptContext(
                source = AttemptSource.LESSON,
                id = target.lessonId,
                courseId = courseId,
                sectionKind = sectionKind,
                tag = tag,
            )
            is PlayIds.Target.Today -> AttemptContext(
                source = AttemptSource.TODAY,
                id = target.date,
                courseId = courseId,
                sectionKind = sectionKind,
                tag = tag,
            )
            is PlayIds.Target.Items -> AttemptContext(
                source = sourceOf(target.key),
                id = target.key,
                courseId = courseId,
                sectionKind = sectionKind,
                tag = tag,
            )
        }
    }

    /** 题组来源：[key] 以 placement: 开头是快速测试，其余（weak / due / drill:<qtypeId> …）是练习。 */
    private fun sourceOf(key: String): String =
        if (key.startsWith(PLACEMENT_PREFIX)) {
            AttemptSource.PLACEMENT
        } else {
            AttemptSource.DRILL
        }

    // ── 环节进度 ──

    private fun trackSection(event: LearningEvent, attempt: Attempt) {
        val section = attempt.context.sectionKind ?: return
        // 按整个播放目标（整课 / 单环节）分组，同一个 lesson 的两次不同播放互不污染。
        val tally = plays.getOrPut(event.context.id) { PlayTally() }
            .sections.getOrPut(section) { SectionTally() }
        // 首轮 = tag 不是 retry 且已判分的作答；跳过、待出分、展示类不进分母。
        val firstRound = event.kind == KIND_ANSWER &&
            attempt.correct != null &&
            attempt.context.tag != TAG_RETRY
        if (firstRound) {
            tally.answered++
            if (attempt.correct == true) tally.correct++
        }
    }

    /**
     * complete 事件：对本次播放涉及的每个环节调用 [StudyRepository.completeSection]，
     * correctRate 用该环节首轮正确率（没有首轮作答时为 null，星级保持 0）。
     */
    private suspend fun completeSections(event: LearningEvent, target: PlayIds.Target.Lesson) {
        val tally = plays.remove(event.context.id)
        // 环节按首次出现的顺序结算（插入顺序），quiz 通常最后，星级在完成那一刻写定。
        val sections = LinkedHashMap<String, Double?>()
        tally?.sections?.forEach { (section, stat) ->
            sections[section] = if (stat.answered > 0) stat.correct.toDouble() / stat.answered else null
        }
        // 单环节播放时，就算中途被杀掉（内存里没统计）也要把播放的那个环节记上。
        target.section?.let { if (it !in sections) sections[it] = null }
        // 整课播放时，完成事件至少带着最后一个环节；缺统计时补一条。
        extra(event, KEY_SECTION)?.let { if (it !in sections) sections[it] = null }

        for ((section, rate) in sections) {
            study.completeSection(target.lessonId, section, rate)
        }
    }

    /**
     * 今天的播放结束：今日计划里的「新内容」段（lesson_section）就是刚播完的那个环节——计划按「第一个没完成的环节」
     * 生成，环节还没记完成前重新取到的仍是同一段。按该环节首轮正确率记完成，第二天计划才会往后排。
     */
    private suspend fun completeTodaySections(event: LearningEvent, target: PlayIds.Target.Today) {
        val tally = plays.remove(event.context.id) ?: return
        val plan = runCatching { study.today(target.date) }.getOrNull() ?: return
        plan.parts.filter { it.kind == TodayKind.LESSON_SECTION }.forEach { part ->
            val lessonId = part.lessonId ?: return@forEach
            val section = part.sectionKind ?: return@forEach
            val stat = tally.sections[section] ?: return@forEach
            val rate = if (stat.answered > 0) stat.correct.toDouble() / stat.answered else null
            study.completeSection(lessonId, section, rate)
        }
    }

    /** 换账号 / 退出后清掉上一个 owner 的环节统计（只在 record 的锁内调用）。 */
    private fun discardingStalePlays() {
        val current = owner()
        if (current == playsOwner) return
        plays.clear()
        playsOwner = current
    }

    private fun extra(event: LearningEvent, key: String): String? =
        (event.extra?.get(key) as? JsonPrimitive)?.contentOrNull

    private class PlayTally {
        val sections = LinkedHashMap<String, SectionTally>()
    }

    private class SectionTally {
        var answered = 0
        var correct = 0
    }

    private companion object {
        const val KIND_ANSWER = "answer"
        const val KIND_SKIP = "skip"
        const val KIND_VIEW = "view"
        const val KIND_COMPLETE = "complete"
        const val KIND_ADD_WORD = "add_word"

        const val TAG_RETRY = "retry"

        const val KEY_SECTION = "section"
        const val KEY_TAG = "tag"
        const val KEY_CATEGORY = "category"
        const val KEY_SKIPPED = "skipped"
        const val KEY_POINT_ID = "pointId"

        const val PLACEMENT_PREFIX = "placement:"
    }
}
