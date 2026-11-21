package com.echinese.feature.learn.lesson

import com.echinese.core.data.api.LessonResumeStore
import com.echinese.core.data.api.Repositories
import com.echinese.core.model.content.Lesson
import com.echinese.engine.lesson.LessonResumeStats
import com.echinese.engine.lesson.LessonState
import kotlinx.coroutines.CancellationException
import com.echinese.engine.step.api.StepPhase
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

/**
 * 课时页宿主模型：把 [LessonFlow] 和仓库接起来，界面只读 [state]、只往上送事件。
 *
 * 首轮完成有错题时先停在过渡屏，什么都不写；整个流程（含错题重做）走完后才写一次 completeNode
 * （星级按首轮统计），再读连续天数和游客状态，最后让状态机进入完成页。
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
) {
    private val lessonId = lesson.id
    private val flow = LessonFlow(lesson, subtitle)
    val state: StateFlow<LessonFlowState> = flow.state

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
     * 播放器走完最后一步。首轮有错题时只进过渡屏；整个流程（含重做）结束后才写一次 completeNode。
     * 完成页的统计只取首轮 [result]，错题重做的结果不覆盖它。
     */
    suspend fun onFinished(result: LessonState) {
        val phase = flow.state.value.phase
        if (phase != LessonPhase.Playing && phase != LessonPhase.Retrying) return
        val first = phase == LessonPhase.Playing
        // 完成页的统计 = 断点统计 + 首轮统计；错题再练是新的子课，既不合并断点统计，也不覆盖首轮统计。
        val merged = if (first) resumeStats.merge(result) else result
        // 先同步推进状态机，再做 suspend 的清理与写进度：重复到达的完成回调会直接返回。
        val afterFinish = flow.onFinished(merged)
        if (first) clearResume()
        // 过渡屏（有错题）先不写进度；等重做走完再写。
        if (!afterFinish.awaitingCompletion) return
        // 整个流程结束：completeNode 只写一次，星级按首轮的统计算，重做不改变它。
        val firstPass = afterFinish.result ?: merged
        var saved = false
        try {
            repos.courses.completeNode(courseId, nodeId, firstPass.stars)
            saved = true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 写进度失败不阻塞完成页；恢复联网后以服务端状态为准
        }
        val streakDays = repos.learning.progress(courseId).value.streakDays
        val session = repos.account.session.value
        // completeNode 已经写入乐观进度，现在读课程树才能看到刚解锁的下一课；没写成功就不提供下一课，避免跳过本课。
        val target = if (saved) loadNextLesson() else null
        flow.onCompletionSaved(
            streakDays = streakDays,
            isGuest = session == null || session.guest,
            next = target,
        )
    }

    /** 下一课：课程树里当前节点之后第一个 Available 且带课时的节点；任何异常都按「没有下一课」处理。 */
    private suspend fun loadNextLesson(): NextLesson? {
        val tree = try {
            repos.courses.tree(courseId).first()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return null
        }
        return nextLessonAfter(tree, nodeId)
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
}
