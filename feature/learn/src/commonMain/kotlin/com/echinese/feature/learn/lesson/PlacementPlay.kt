package com.echinese.feature.learn.lesson

import com.echinese.core.data.api.Repositories
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.Step
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.AttemptContext
import com.echinese.core.model.study.AttemptSource
import com.echinese.core.model.study.PlacementResult
import com.echinese.core.model.course.PlayIds
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepResolver
import kotlinx.coroutines.CancellationException

/*
 * V-18：快速测试（placement）题组在课时页里的收尾。
 *
 * 快速测试复用课时播放器：GoalPlanEntry 打开 LessonRoute(courseId, PlayIds.NODE,
 * PlayIds.items("placement:<paperId>", 全部题 id))；AttemptRecorder 已经把作答按 source = placement
 * 写进 repos 作答表。走完最后一题后课时页不显示完成页，而是调用 StudyRepository.submitPlacement
 * 拿到预计分数 / 起点课 / 本周计划，再进 P04 结果页。
 *
 * 课时引擎只在结束时给出汇总状态（答对 / 答错 / 跳过的类别），不暴露逐题作答，
 * 因此这里按首轮统计把「本次作答」还原成 Attempt：参与作答的题各一条，答错题 correct = false。
 * id 由播放 id + 步骤 id 组成，同一次播放重复提交按 id 幂等（submitPlacement 写入时也只占一条）。
 */

/** 快速测试播放 id 的来源前缀（与 AttemptRecorder 的约定一致）。 */
private const val PLACEMENT_KEY_PREFIX = "placement:"

/** 一次快速测试播放：[playId] 是课时页的播放 id（作答 id 用它保证幂等），[paperId] 是定级卷 id。 */
internal data class PlacementPlay(val playId: String, val paperId: String)

/** 当前播放是不是快速测试题组；不是时返回 null（普通课时 / 今日计划 / 练习不受影响）。 */
internal fun placementPlayOf(playId: String): PlacementPlay? {
    val target = PlayIds.parse(playId) as? PlayIds.Target.Items ?: return null
    if (!target.key.startsWith(PLACEMENT_KEY_PREFIX)) return null
    val paperId = target.key.removePrefix(PLACEMENT_KEY_PREFIX)
    return if (paperId.isBlank()) null else PlacementPlay(playId = playId, paperId = paperId)
}

/**
 * 本次快速测试的作答（见文件头说明）。可判分且没被「现在不方便听 / 说」跳过的题各一条；
 * 展示类、不支持的题、跳过的类别不计入（与课时页的小测正确率口径一致）。
 *
 * pointIds 留空：掌握度由 AttemptRecorder 在作答当时写入的真实作答决定，这里只用于
 * submitPlacement 统计正确率与保存定级结果，不重复计入掌握度。
 */
internal fun placementAttempts(
    play: PlacementPlay,
    result: LessonState,
    lesson: Lesson,
    catalog: StepCatalog?,
): List<Attempt> {
    val atMs = result.finishedAtMs.takeIf { it > 0L } ?: result.startedAtMs
    // REQ-014：定级点「还不认识」的题不进 wrongStepIds（避免进课末重做），但在定级交卷里记答错。
    val wrong = result.wrongStepIds.toSet() + result.unknownStepIds.toSet()
    val skipped = result.skippedCategories
    return lesson.steps.mapNotNull { step ->
        if (!answeredInFirstPass(step, skipped, catalog)) return@mapNotNull null
        Attempt(
            id = attemptId(play, step),
            atMs = atMs,
            itemId = step.itemId ?: step.id,
            itemVersion = step.itemVersion ?: step.version,
            pointIds = emptyList(),
            correct = step.id !in wrong,
            durationMs = 0,
            context = AttemptContext(source = AttemptSource.PLACEMENT, id = play.paperId),
        )
    }
}

/** 交卷：调用 StudyRepository.submitPlacement；失败返回 null（调用方仍然进结果页，页面显示空状态）。 */
internal suspend fun submitPlacementPlay(
    repos: Repositories?,
    play: PlacementPlay,
    result: LessonState,
    lesson: Lesson,
    catalog: StepCatalog?,
): PlacementResult? {
    val repo = repos ?: return null
    val attempts = placementAttempts(play, result, lesson, catalog)
    return try {
        repo.study.submitPlacement(play.paperId, attempts)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

/** 参与首轮作答的题：可判分、插件支持作答、没有被跳过；没有步骤目录时按「有判分规则」判断。 */
private fun answeredInFirstPass(step: Step, skipped: Set<String>, catalog: StepCatalog?): Boolean {
    if (step.skippable?.let { it in skipped } == true) return false
    if (catalog == null) return step.scoring != null
    val resolution = StepResolver.resolve(step, catalog, StepMode.Learn)
    return (resolution as? Resolution.Playable)?.plugin?.answerable == true
}

/** 同一次播放里唯一：播放 id + 步骤 id（服务端按 id 幂等去重）。 */
private fun attemptId(play: PlacementPlay, step: Step): String = "${play.playId}:${step.id}"
