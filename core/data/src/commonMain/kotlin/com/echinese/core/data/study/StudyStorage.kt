package com.echinese.core.data.study

import com.echinese.core.model.EJson
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.study.PlacementResult
import com.echinese.core.model.study.ScoreEstimate
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/*
 * 学习数据的小存储：kv 里的 JSON 与 key 约定（V-03 / V-04）。
 * StudyStore 只有 get / put，没有列 key 的能力，所以「每天快照」「环节完成记录」都用单 key 存 JSON。
 * 坏数据一律降级为空，不因为一条旧数据让整份学习记录读不出来。
 */

internal const val KEY_GOAL = "study.goal"
internal const val KEY_FAMILIAR = "study.familiar"
internal const val KEY_FAVORITES = "study.favorites"
internal const val KEY_SECTION_LOG = "study.section_log"
internal const val KEY_PLACEMENT = "study.placement"
internal const val SCORE_KEY_PREFIX = "score:"
internal const val LESSON_PROGRESS_PREFIX = "study.lesson_progress/"
internal const val PAPER_RESULT_PREFIX = "study.paper_result/"
internal const val PAPER_RESULT_PREV_PREFIX = "study.paper_result_prev/"
internal const val KEY_PAPER_DRAFTS = "study.paper_drafts"
internal const val KEY_PENDING_PAPER_RESULTS = "study.pending_paper_results"

/**
 * 视频续播位置（P1-13）：不属于学习键，写入不通知学习仓库；仍按 owner 隔离并随「清空学习记录」清理。
 */
const val VIDEO_POSITION_PREFIX = "video.position/"

internal fun lessonProgressKey(lessonId: String): String = LESSON_PROGRESS_PREFIX + lessonId

internal fun paperResultKey(paperId: String): String = PAPER_RESULT_PREFIX + paperId

/** 上一次交卷成绩的 key（报告页「和上次比」）。 */
internal fun paperResultPrevKey(paperId: String): String = PAPER_RESULT_PREV_PREFIX + paperId

internal fun scoreKey(date: String): String = SCORE_KEY_PREFIX + date

private val StringMapSerializer = MapSerializer(String.serializer(), String.serializer())

/** 一卷一份草稿（paperId → 草稿 JSON）；坏数据降级为空表。 */
internal fun loadStringMap(store: StudyStore, key: String): Map<String, String> {
    val raw = store.get(key) ?: return emptyMap()
    return runCatching { EJson.decodeFromString(StringMapSerializer, raw) }.getOrDefault(emptyMap())
}

internal fun saveStringMap(store: StudyStore, key: String, values: Map<String, String>) {
    store.put(key, EJson.encodeToString(StringMapSerializer, values))
}

/**
 * 是不是学习记录的 kv 键（`study.*` / `score:*`）。
 * 这里的 [key] 是调用方使用的逻辑键；落库时非游客的键会由 [ownerScopedKey] 加 `u/<owner>/` 前缀。
 */
internal fun isStudyKey(key: String): Boolean =
    key.startsWith("study.") || key.startsWith(SCORE_KEY_PREFIX)

/** 按 owner 隔离、随「清空学习记录」一起清理的键：学习数据 + 视频续播位置（设置 / 会话 / 断点不动）。 */
internal fun isOwnedKey(key: String): Boolean = isStudyKey(key) || key.startsWith(VIDEO_POSITION_PREFIX)

/**
 * 只有学习键（目标、收藏、练熟、环节、作答）变化才通知学习仓库（P1-13）。
 * 作答走 attempt 表，写入时直接通知；这里只管 kv 键。
 */
internal fun isLearningKey(key: String): Boolean =
    key == KEY_GOAL ||
        key == KEY_FAVORITES ||
        key == KEY_FAMILIAR ||
        key == KEY_SECTION_LOG ||
        key.startsWith(LESSON_PROGRESS_PREFIX)

internal fun loadGoal(store: StudyStore): Goal? =
    store.get(KEY_GOAL)?.let { raw ->
        runCatching { EJson.decodeFromString(Goal.serializer(), raw) }.getOrNull()
    }

internal fun loadLessonProgress(store: StudyStore, lessonId: String): LessonProgress? =
    store.get(lessonProgressKey(lessonId))?.let { raw ->
        runCatching { EJson.decodeFromString(LessonProgress.serializer(), raw) }.getOrNull()
    }

internal fun saveLessonProgress(store: StudyStore, progress: LessonProgress) {
    store.put(lessonProgressKey(progress.lessonId), EJson.encodeToString(LessonProgress.serializer(), progress))
}

internal fun loadStrings(store: StudyStore, key: String): Set<String> {
    val raw = store.get(key) ?: return emptySet()
    return runCatching {
        EJson.decodeFromString(ListSerializer(String.serializer()), raw).toSet()
    }.getOrDefault(emptySet())
}

internal fun encodeStrings(values: Collection<String>): String =
    EJson.encodeToString(ListSerializer(String.serializer()), values.sorted())

internal fun loadSectionLog(store: StudyStore): List<SectionCompletion> {
    val raw = store.get(KEY_SECTION_LOG) ?: return emptyList()
    return runCatching {
        EJson.decodeFromString(ListSerializer(SectionCompletion.serializer()), raw)
    }.getOrDefault(emptyList())
}

internal fun saveSectionLog(store: StudyStore, log: List<SectionCompletion>) {
    store.put(KEY_SECTION_LOG, EJson.encodeToString(ListSerializer(SectionCompletion.serializer()), log))
}

internal fun loadPlacement(store: StudyStore): PlacementResult? =
    store.get(KEY_PLACEMENT)?.let { raw ->
        runCatching { EJson.decodeFromString(PlacementResult.serializer(), raw) }.getOrNull()
    }

internal fun savePlacement(store: StudyStore, result: PlacementResult) {
    store.put(KEY_PLACEMENT, EJson.encodeToString(PlacementResult.serializer(), result))
}

internal fun loadPaperResult(store: StudyStore, paperId: String): PaperResult? =
    store.get(paperResultKey(paperId))?.let { raw ->
        runCatching { EJson.decodeFromString(PaperResult.serializer(), raw) }.getOrNull()
    }

/**
 * 交卷成绩：覆盖「最近一次」，并把上一次挪到 `study.paper_result_prev/`。
 * 报告页要「和上次比」，所以多留一条；再早的成绩不保留（契约里的历史只按日期存预计分数）。
 */
internal fun savePaperResult(store: StudyStore, paperId: String, result: PaperResult) {
    loadPaperResult(store, paperId)?.let { previous ->
        store.put(paperResultPrevKey(paperId), EJson.encodeToString(PaperResult.serializer(), previous))
    }
    store.put(paperResultKey(paperId), EJson.encodeToString(PaperResult.serializer(), result))
}

/** 该卷最近两次成绩，最新的在前；没交过卷时为空列表。 */
internal fun loadPaperResults(store: StudyStore, paperId: String): List<PaperResult> =
    listOfNotNull(loadPaperResult(store, paperId), loadPaperResultPrev(store, paperId))

private fun loadPaperResultPrev(store: StudyStore, paperId: String): PaperResult? =
    store.get(paperResultPrevKey(paperId))?.let { raw ->
        runCatching { EJson.decodeFromString(PaperResult.serializer(), raw) }.getOrNull()
    }

internal fun loadScoreSnapshot(store: StudyStore, date: String): ScoreEstimate? =
    store.get(scoreKey(date))?.let { raw ->
        runCatching { EJson.decodeFromString(ScoreEstimate.serializer(), raw) }.getOrNull()
    }

internal fun saveScoreSnapshot(store: StudyStore, estimate: ScoreEstimate) {
    store.put(scoreKey(estimate.at), EJson.encodeToString(ScoreEstimate.serializer(), estimate))
}
