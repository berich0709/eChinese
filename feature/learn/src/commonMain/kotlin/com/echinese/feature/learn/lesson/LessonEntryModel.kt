package com.echinese.feature.learn.lesson

import com.echinese.core.data.api.LessonResumeStore
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.model.content.Lesson
import com.echinese.engine.lesson.LessonResumeStats
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepPhase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow

/**
 * 课时页宿主模型：把 [LessonFlow] 和仓库接起来，界面只读 [state]、只往上送事件。
 *
 * 首轮最后一题完成时就写一次 completeNode（星级按首轮），v2 的环节完成由作答桥接在 complete 事件里写；
 * 有错题时先停在过渡屏，错题重做只是补练，不改变已完成状态与完成页统计。
 * 整个流程（含重做）走完后才进完成页，完成页数据（首轮统计、预计分数、学会的考点、下一课）在首轮结束时取好。
 */
class LessonEntryModel(
    private val repos: Repositories,
    private val courseId: String,
    private val nodeId: String,
    lesson: Lesson,
    subtitle: String? = null,
    /** 课时断点；复习 / 错题再练的宿主不传，因此不会保存断点。 */
    private val resume: LessonResumeStore? = null,
    /** 本次播放从原课时的第几步开始（没续播为 0）。 */
    private val resumeFrom: Int = 0,
    /** 断点里已经答过的统计，完成页要加回去。 */
    private val resumeStats: LessonResumeStats = LessonResumeStats.Empty,
    /** 契约 v2 仓库；v1 课时为 null，完成页的预计分数 / 学会的考点 / 大纲下一课都不显示。 */
    private val v2: RepositoriesV2? = null,
    /** 步骤目录：用于算小测首轮正确率；为 null 时不给「再练一遍本课」建议。 */
    private val catalog: StepCatalog? = null,
    /** 完整课时；续播时 [lesson] 只有剩余步骤，小测正确率要看完整课时。 */
    private val fullLesson: Lesson = lesson,
    /** 本课开始前的预计分数（v2）；完成后再取一次用于「a → b +n」。 */
    private val scoreFrom: Int? = null,
) {
    private val lessonId = lesson.id
    private val flow = LessonFlow(lesson, subtitle)
    val state: StateFlow<LessonFlowState> = flow.state
    private val completionLoader = LessonCompletionLoader(
        v1 = repos,
        v2 = v2,
        courseId = courseId,
        nodeId = nodeId,
        playId = lessonId,
        fullLesson = fullLesson,
        catalog = catalog,
        scoreFrom = scoreFrom,
    )
    /** 首轮结束时取好的完成页数据；重做结束后直接复用它。 */
    private var completion: SavedCompletion? = null

    /**
     * 保存并退出：记下当前步骤与累计统计，下次从这一步继续。
     * 只在正常播放（Playing）时保存；完成、复习、错题再练都不写断点。
     */
    suspend fun saveResume(result: LessonState) {
        val store = resume ?: return
        if (result.finished || flow.state.value.phase != LessonPhase.Playing) return
        // 已经检查过的这一题已计入统计：断点记下一题，避免下次重做时重复计分
        val done = if (result.phase == StepPhase.Checked) 1 else 0
        val stepIndex = resumeFrom + result.index + done
        try {
            store.save(lessonId, stepIndex, resumeStats.plus(result).toJson())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 断点写失败不阻塞退出；下次进入按从头开始处理
        }
    }

    /**
     * 播放器走完最后一步。首轮结束时立即写完成进度（B-4）；首轮有错题时只进过渡屏，
     * 重做完成后再进完成页。完成页的统计与数据只取首轮的 [result]，错题重做的结果不覆盖它。
     */
    suspend fun onFinished(result: LessonState) {
        val phase = flow.state.value.phase
        if (phase != LessonPhase.Playing && phase != LessonPhase.Retrying) return
        val first = phase == LessonPhase.Playing
        // 完成页的统计 = 断点统计 + 首轮统计；错题再练是新的子课，既不合并断点统计，也不覆盖首轮统计。
        val merged = if (first) resumeStats.merge(result) else result
        // 先同步推进状态机，再做 suspend 的清理与写进度：重复到达的完成回调会直接返回。
        val afterFinish = flow.onFinished(merged)
        // B-4：首轮最后一题完成就记本课完成（completeNode；v2 环节完成由 AttemptBridge 在 complete 事件里写），
        // 在过渡屏或重做中退出也不会丢完成状态。
        if (first) completion = saveCompletion(afterFinish.result ?: merged)
        // 过渡屏（有错题）先不显示完成页；等重做走完，用首轮保存的数据进完成页。
        if (!afterFinish.awaitingCompletion) return
        val saved = completion ?: saveCompletion(afterFinish.result ?: merged)
        flow.onCompletionSaved(
            streakDays = saved.streakDays,
            isGuest = saved.isGuest,
            next = saved.data.next,
            nextCourseLesson = saved.data.nextCourseLesson,
            scoreFrom = saved.data.scoreFrom,
            scoreTo = saved.data.scoreTo,
            learnedPoints = saved.data.learnedPoints,
            quizRate = saved.data.quizRate,
        )
    }

    /** 写一次完成进度（星级取首轮），并取完成页数据；写进度失败不阻塞完成页。 */
    private suspend fun saveCompletion(firstPass: LessonState): SavedCompletion {
        var completed = false
        try {
            repos.courses.completeNode(courseId, nodeId, firstPass.stars)
            completed = true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 写进度失败不阻塞完成页；恢复联网后以服务端状态为准
        }
        // 完成已写入（或写入失败）：先清断点，再做可能等待 v2 环节落库的完成页数据读取。
        clearResume()
        val streakDays = repos.learning.progress(courseId).value.streakDays
        val session = repos.account.session.value
        val data = completionLoader.load(firstPass, completed)
        return SavedCompletion(data, streakDays, session == null || session.guest)
    }

    private suspend fun clearResume() {
        try {
            resume?.clear(lessonId)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 清断点失败不影响完成页；下次 load 到无效下标时会忽略
        }
    }

    /** 过渡屏「继续」：进入错题再练。没有错题时状态机保持不动。 */
    fun onStartRetry() {
        flow.startRetry()
    }

    private data class SavedCompletion(
        val data: LessonCompletionData,
        val streakDays: Int,
        val isGuest: Boolean,
    )
}
