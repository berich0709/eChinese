package com.echinese.feature.exam.run

import com.echinese.core.data.api.Repositories
import com.echinese.core.model.EJson
import com.echinese.core.model.ext.Position
import com.echinese.core.model.ext.TimerState
import com.echinese.core.model.play.Paper
import com.echinese.core.model.play.Step
import com.echinese.engine.exam.api.ExamSession
import com.echinese.engine.exam.api.ExamState
import com.echinese.engine.exam.session.DefaultExamSession
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepResolver
import com.echinese.engine.step.api.encodeResponse as encodePluginResponse
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/*
 * RB-5（P0-4）考试草稿：作答、当前位置、开考时刻（墙钟）按试卷存本机。
 *
 * - 作答在存之前用插件转成 JSON（与交卷上报同一份结构），恢复时用插件的 decodeResponse 还原；
 * - 剩余时间按开考时刻现算：paper_total 用「时限 −（现在 − 开考时刻）」，
 *   分部计时按保存时刻的计时器快照扣掉离线时间；
 * - 练习模式不写草稿，交卷后由结果流程删除。
 */

private const val PAPER_TOTAL_TIMING = "paper_total"
private const val PAPER_TOTAL_KEY = "paper"

/** 草稿里的当前位置（[Position] 不是可序列化模型，这里存一份只用于草稿）。 */
internal data class DraftPosition(val section: Int = 0, val group: Int = 0, val item: Int = 0) {
    fun toPosition(): Position = Position(section, group, item)
}

/** 草稿里的计时器快照；恢复时按墙钟差扣掉离线时间。 */
internal data class DraftTimer(
    val remainingSec: Map<String, Int> = emptyMap(),
    val activeKey: String = PAPER_TOTAL_KEY,
)

/** 一份试卷的考试草稿。 */
internal data class PaperDraft(
    val version: Int = DRAFT_VERSION,
    val responses: Map<String, JsonObject> = emptyMap(),
    val position: DraftPosition = DraftPosition(),
    val startedAtMs: Long,
    val savedAtMs: Long,
    val timer: DraftTimer? = null,
    val flagged: Set<String> = emptySet(),
    val submittedSections: Set<Int> = emptySet(),
    val audioPlays: Map<String, Int> = emptyMap(),
)

internal const val DRAFT_VERSION = 1

/** 把会话的当前状态（作答 / 位置 / 开考时刻 / 计时）编码成 JSON；交卷后不再保存。 */
internal fun encodePaperDraft(
    paper: Paper,
    state: ExamState,
    catalog: StepCatalog,
    nowMs: Long,
): String? {
    if (state.finished) return null
    val steps = paper.stepsById()
    val responses = buildMap {
        for ((itemId, response) in state.responses) {
            val step = steps[itemId] ?: continue
            val playable = StepResolver.resolve(step, catalog, StepMode.Exam) as? Resolution.Playable ?: continue
            val json = runCatching { encodePluginResponse(playable.plugin, response) }.getOrNull() ?: continue
            put(itemId, json)
        }
    }
    return runCatching {
        buildJsonObject {
            put("version", DRAFT_VERSION)
            put("responses", JsonObject(responses))
            put(
                "position",
                buildJsonObject {
                    put("section", state.position.section)
                    put("group", state.position.group)
                    put("item", state.position.item)
                },
            )
            put("startedAtMs", state.startedAtMs)
            put("savedAtMs", nowMs)
            put(
                "timer",
                buildJsonObject {
                    put(
                        "remainingSec",
                        buildJsonObject {
                            state.timer.remainingSec.forEach { (key, value) -> put(key, value) }
                        },
                    )
                    put("activeKey", state.timer.activeKey)
                },
            )
            put("flagged", JsonArray(state.flagged.map { JsonPrimitive(it) }))
            put("submittedSections", JsonArray(state.submittedSections.map { JsonPrimitive(it) }))
            put(
                "audioPlays",
                buildJsonObject {
                    state.audioPlays.forEach { (key, value) -> put(key, value) }
                },
            )
        }.toString()
    }.getOrNull()
}

/** 读草稿；空串或坏 JSON 一律当成没有草稿，不让旧数据挡住开考。 */
internal fun decodePaperDraft(json: String?): PaperDraft? {
    if (json.isNullOrBlank()) return null
    val obj = runCatching { EJson.parseToJsonElement(json) as? JsonObject }.getOrNull() ?: return null
    val startedAtMs = (obj["startedAtMs"] as? JsonPrimitive)?.longOrNull ?: return null
    val savedAtMs = (obj["savedAtMs"] as? JsonPrimitive)?.longOrNull ?: startedAtMs
    val responses = (obj["responses"] as? JsonObject)?.entries.orEmpty().mapNotNull { (key, value) ->
        (value as? JsonObject)?.let { key to it }
    }.toMap()
    val position = (obj["position"] as? JsonObject)?.let { pos ->
        DraftPosition(
            section = (pos["section"] as? JsonPrimitive)?.intOrNull ?: 0,
            group = (pos["group"] as? JsonPrimitive)?.intOrNull ?: 0,
            item = (pos["item"] as? JsonPrimitive)?.intOrNull ?: 0,
        )
    } ?: DraftPosition()
    val timer = (obj["timer"] as? JsonObject)?.let { t ->
        val remaining = (t["remainingSec"] as? JsonObject)?.entries.orEmpty().mapNotNull { (key, value) ->
            ((value as? JsonPrimitive)?.intOrNull)?.let { key to it }
        }.toMap()
        DraftTimer(
            remainingSec = remaining,
            activeKey = (t["activeKey"] as? JsonPrimitive)?.contentOrNull ?: PAPER_TOTAL_KEY,
        )
    }
    val flagged = (obj["flagged"] as? JsonArray).orEmpty()
        .mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        .toSet()
    val submittedSections = (obj["submittedSections"] as? JsonArray).orEmpty()
        .mapNotNull { (it as? JsonPrimitive)?.intOrNull }
        .toSet()
    val audioPlays = (obj["audioPlays"] as? JsonObject)?.entries.orEmpty().mapNotNull { (key, value) ->
        ((value as? JsonPrimitive)?.intOrNull)?.let { key to it }
    }.toMap()
    return PaperDraft(
        responses = responses,
        position = position,
        startedAtMs = startedAtMs,
        savedAtMs = savedAtMs,
        timer = timer,
        flagged = flagged,
        submittedSections = submittedSections,
        audioPlays = audioPlays,
    )
}

/** 读本机草稿；读失败（没有草稿 / 存储异常）都当成重新开考。 */
internal suspend fun loadPaperDraft(repos: Repositories, paperId: String): String? = try {
    repos.study.paperDraft(paperId)
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

/** 把草稿恢复进刚打开的会话（含原始开考时刻与剩余时间）。 */
internal fun restorePaperSession(
    session: ExamSession,
    paper: Paper,
    draft: PaperDraft,
    catalog: StepCatalog,
    nowMs: Long,
) {
    val engine = session as? DefaultExamSession ?: return
    val steps = paper.stepsById()
    val responses = buildMap {
        for ((itemId, json) in draft.responses) {
            val step = steps[itemId] ?: continue
            val playable = StepResolver.resolve(step, catalog, StepMode.Exam) as? Resolution.Playable ?: continue
            val decoded = decodePluginResponse(playable.plugin, json) ?: continue
            put(itemId, decoded)
        }
    }
    engine.restore(
        startedAtMs = draft.startedAtMs,
        position = draft.position.toPosition(),
        responses = responses,
        flagged = draft.flagged,
        submittedSections = draft.submittedSections,
        audioPlays = draft.audioPlays,
        timer = restoredTimer(paper, draft, nowMs) ?: engine.state.value.timer,
    )
}

/**
 * 恢复时刻的计时器。paper_total 严格按「时限 −（现在 − 开考时刻）」现算；
 * 分部计时用保存时刻的快照扣掉离线时长，避免把前面分部用掉的时间重复扣到当前分部。
 */
internal fun restoredTimer(paper: Paper, draft: PaperDraft, nowMs: Long): TimerState? {
    val elapsedFromStart = elapsedSeconds(draft.startedAtMs, nowMs)
    if (paper.timing == PAPER_TOTAL_TIMING) {
        val active = draft.timer?.activeKey ?: PAPER_TOTAL_KEY
        val limit = (paper.durationSec ?: 0).toLong()
        val remaining = (limit - elapsedFromStart).coerceAtLeast(0)
        return TimerState(remainingSec = mapOf(active to remaining.toInt()), activeKey = active)
    }
    val saved = draft.timer
    if (saved != null) {
        val elapsedSinceSave = elapsedSeconds(draft.savedAtMs, nowMs)
        val left = ((saved.remainingSec[saved.activeKey] ?: 0).toLong() - elapsedSinceSave).coerceAtLeast(0)
        return TimerState(
            remainingSec = saved.remainingSec + (saved.activeKey to left.toInt()),
            activeKey = saved.activeKey,
        )
    }
    // 兼容没有计时器快照的旧草稿：按当前分部时限从开考时刻算。
    val section = paper.sections.getOrNull(draft.position.section) ?: return null
    val limit = (section.durationSec ?: return null).toLong()
    val remaining = paper.sections.associate { it.id to (it.durationSec ?: 0) }.toMutableMap()
    remaining[section.id] = (limit - elapsedFromStart).coerceAtLeast(0).toInt()
    return TimerState(remainingSec = remaining, activeKey = section.id)
}

/** 写草稿；写失败不打断考试（界面还有内存里的作答，下一次变化会再试）。 */
internal suspend fun savePaperDraft(
    repos: Repositories,
    paper: Paper,
    state: ExamState,
    catalog: StepCatalog,
    nowMs: Long,
) {
    if (state.finished) return
    val json = encodePaperDraft(paper, state, catalog, nowMs) ?: return
    try {
        repos.study.putPaperDraft(paper.id, json)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // 草稿是尽力而为的保险；写不进本机不能挡住作答与交卷。
    }
}

private fun Paper.stepsById(): Map<String, Step> = sections
    .flatMap { section -> section.groups }
    .flatMap { group -> group.items }
    .associateBy { it.id }

@Suppress("UNCHECKED_CAST")
private fun decodePluginResponse(plugin: StepPlugin<*, *>, json: JsonObject): Any? =
    runCatching { (plugin as StepPlugin<Any, Any>).decodeResponse(json) }.getOrNull()

private fun elapsedSeconds(fromMs: Long, nowMs: Long): Long =
    ((nowMs - fromMs).coerceAtLeast(0) / 1000L)
