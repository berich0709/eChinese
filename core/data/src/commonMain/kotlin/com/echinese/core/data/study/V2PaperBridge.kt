package com.echinese.core.data.study

import com.echinese.core.data.api.PaperRepository
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.MediaRef
import com.echinese.core.model.content.StemBlock
import com.echinese.core.model.content.Step
import com.echinese.core.model.exam.Group
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.exam.PaperScoring
import com.echinese.core.model.exam.PaperSummary
import com.echinese.core.model.exam.PlacementOutcome
import com.echinese.core.model.exam.Section
import com.echinese.core.model.v2.Material
import com.echinese.core.model.v2.MaterialLine
import com.echinese.core.model.v2.PaperPart
import com.echinese.core.model.v2.PaperV2
import com.echinese.core.model.v2.Skill
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/*
 * V-16：v2 试卷 → v1 Paper 的桥接（docs/sop/08-接口设计.md 第四节）。
 *
 * 考试引擎（engine:exam：计时、答题卡、判分、成绩）只认 v1 的 [Paper]；
 * v2 的 [PaperV2] 结构与 v1 相同、字段改名：
 *   parts → sections（part.part 是分部 listening / reading / writing，sections 的 id 沿用 part.id）
 *   groups → groups（材料 Material → 题干块，items: Item → Step，直接 [Item.toStep]）
 *   timing：paper_total / per_part / untimed → paper_total / per_section / untimed
 *   navigation：free / part_locked → free / section_locked
 *
 * 取卷时先按 id 问 v2 内容仓库：找到就转换，找不到（v1 卷、404、离线且无缓存）原样交给被包裹的 v1 仓库，
 * v1 的列表、成绩回写、预估分、定级都不受影响。分部标题按 [PaperPart.part] 用通用名称（Q-06 ⑥，
 * 三语与考纲的分部名称一致）；满分 / 及格线取考纲级别（官方未公布及格线时为 null，界面显示估算）。
 */

class V2PaperBridge(
    private val delegate: PaperRepository,
    private val v2: RepositoriesV2,
) : PaperRepository {

    /** 最近的取卷结果里哪些来自 v2（考试页据此决定交卷后写 v2 成绩，不用再问一次内容仓库）。 */
    private val served = MutableStateFlow<Set<String>>(emptySet())

    /** [paperId] 最近一次取卷是否由 v2 内容转换而来（v1 卷、取卷失败都是 false）。 */
    fun isV2Paper(paperId: String): Boolean = paperId in served.value

    override fun papers(subjectId: String, level: String?): Flow<List<PaperSummary>> =
        delegate.papers(subjectId, level)

    override suspend fun paper(paperId: String): Paper {
        // 不是 v2 卷（v1 内容 / 网络失败 / 内容缺失）时整条链路退回 v1，行为与之前一致。
        val paper = tryOrNull { v2.courses.paper(paperId) } ?: return delegate.paper(paperId)
        val levelInfo = tryOrNull { v2.syllabus.levels() }?.firstOrNull { it.level == paper.level }
        // 整卷时长在试卷列表（PaperSummary.durationSec）里；分部没写时长时用它计时。
        val summaryDuration = tryOrNull { v2.courses.papers(paper.level) }
            ?.firstOrNull { it.id == paperId }?.durationSec
        val converted = paper.toV1Paper(
            totalMax = levelInfo?.totalMax ?: 0,
            passLine = levelInfo?.passLine,
            totalDurationSec = summaryDuration,
        )
        served.update { it + paperId }
        return converted
    }

    override suspend fun recordResult(paperId: String, score: Int, passed: Boolean) =
        delegate.recordResult(paperId, score, passed)

    override fun predictedScore(level: String): Flow<Int?> = delegate.predictedScore(level)

    override suspend fun placementPaper(): Paper = delegate.placementPaper()

    override suspend fun placementOutcome(paperId: String, sectionScores: Map<String, Float>): PlacementOutcome =
        delegate.placementOutcome(paperId, sectionScores)
}

/** v2 试卷 → v1 试卷（纯函数，单测直接覆盖）。 */
internal fun PaperV2.toV1Paper(
    totalMax: Int,
    passLine: Int?,
    /** 试卷列表给的整卷时长；分部都没写时长时，paper_total 用它计时。 */
    totalDurationSec: Int? = null,
): Paper {
    val v1Timing = resolvedTiming(timing, parts, totalDurationSec)
    val v1Navigation = v1Navigation(navigation)
    // 官方满分未公布时按每部分 100 估算，避免出现「满分 0」的除零与空进度条。
    val max = if (totalMax > 0) totalMax else parts.size * DEFAULT_PART_MAX
    val partMax = if (parts.isEmpty()) 0 else max / parts.size
    return Paper(
        id = id,
        version = version,
        subjectId = SUBJECT_ID,
        level = "$LEVEL_PREFIX$level",
        kind = kind,
        title = title,
        timing = v1Timing,
        navigation = v1Navigation,
        durationSec = durationSec(v1Timing, totalDurationSec),
        sections = parts.map { part -> part.toV1Section(partMax) },
        scoring = PaperScoring(
            sectionMax = parts.associate { it.id to partMax },
            totalMax = max,
            passLine = passLine,
        ),
    )
}

private fun PaperPart.toV1Section(partMax: Int): Section =
    Section(
        id = id,
        // v2 的分部没有自己的标题：按分部类型用通用名称，不拿「第一个题型的名称」当代替。
        title = sectionTitle(part),
        durationSec = durationSec,
        groups = groups.map { group ->
            Group(
                id = group.id,
                material = group.material.toStemBlocks(),
                audioPlays = group.audioPlays,
                items = group.items.map { it.toStep() },
            )
        },
    )

/**
 * 题组材料 → 题干块：音频 / 图片各一块，台词（课文）转成 passage 块（逐字拼音，缺 chars 时按文本兜底）。
 * 不认识的材料类别不产生块（页面按无材料渲染），不抛异常。
 */
private fun Material?.toStemBlocks(): List<StemBlock> {
    val material = this ?: return emptyList()
    val blocks = mutableListOf<StemBlock>()
    material.audio?.let { audio ->
        blocks += StemBlock(
            type = AUDIO_BLOCK,
            data = buildJsonObject { put("audio", EJson.encodeToJsonElement(MediaRef.serializer(), audio)) },
        )
    }
    material.image?.let { image ->
        blocks += StemBlock(
            type = IMAGE_BLOCK,
            data = buildJsonObject { put("image", EJson.encodeToJsonElement(MediaRef.serializer(), image)) },
        )
    }
    if (material.lines.isNotEmpty()) {
        blocks += StemBlock(
            type = PASSAGE_BLOCK,
            data = buildJsonObject {
                put("sentences", buildJsonArray { material.lines.forEach { add(sentenceJson(it)) } })
            },
        )
    }
    return blocks
}

private fun sentenceJson(line: MaterialLine) = buildJsonObject {
    put("chars", charsJson(line))
    line.sentence.audio?.let { audio ->
        put("audio", EJson.encodeToJsonElement(MediaRef.serializer(), audio))
    }
}

/** 逐字数据：优先用契约里的 chars；只有文本时按字拆开（没有拼音也比丢整段好）。 */
private fun charsJson(line: MaterialLine): JsonArray {
    val chars = line.sentence.chars
    if (chars.isNotEmpty()) {
        return buildJsonArray {
            chars.forEach { char ->
                add(
                    buildJsonObject {
                        put("c", char.c)
                        if (char.pinyin.isNotBlank()) put("pinyin", char.pinyin)
                    },
                )
            }
        }
    }
    return buildJsonArray {
        line.sentence.text.forEach { char -> add(buildJsonObject { put("c", char.toString()) }) }
    }
}

/** v2 timing → v1 timing（引擎按 v1 的策略名注册）。 */
internal fun v1Timing(timing: String): String = when (timing) {
    TIMING_PER_PART -> TIMING_PER_SECTION
    else -> timing
}

/**
 * 计时要用的时长在 v2 侧可能缺失（PaperV2 只有分部时长，演示 JSON 连分部时长都没有）。
 * 计时策略遇到 0 秒会在第一次 tick 就判「时间到」并自动交卷，所以缺时长时降级为不限时：
 * 宁可少一个倒计时，也不能一进考场就被自动交卷。
 */
private fun resolvedTiming(timing: String, parts: List<PaperPart>, totalDurationSec: Int?): String {
    val mapped = v1Timing(timing)
    val durations = parts.map { it.durationSec ?: 0 }
    val hasTotal = (totalDurationSec ?: 0) > 0
    return when {
        mapped == TIMING_PAPER_TOTAL && durations.sum() <= 0 && !hasTotal -> TIMING_UNTIMED
        mapped == TIMING_PER_SECTION && durations.isEmpty() -> TIMING_UNTIMED
        else -> mapped
    }
}

/** v2 navigation → v1 navigation。 */
internal fun v1Navigation(navigation: String): String = when (navigation) {
    NAVIGATION_PART_LOCKED -> NAVIGATION_SECTION_LOCKED
    else -> navigation
}

/** 整卷时长只有 paper_total 用得上：各分部时长之和；分部没写时用试卷列表的整卷时长。 */
private fun PaperV2.durationSec(v1Timing: String, totalDurationSec: Int?): Int? {
    if (v1Timing != TIMING_PAPER_TOTAL) return null
    return parts.sumOf { it.durationSec ?: 0 }.takeIf { it > 0 } ?: totalDurationSec?.takeIf { it > 0 }
}

/** 分部通用标题（Q-06 ⑥）：按技能给名称，与该级考纲的分部名称一致；不认识的技能留空。 */
private fun sectionTitle(part: String): LocalizedText = when (part) {
    Skill.LISTENING -> TITLE_LISTENING
    Skill.READING -> TITLE_READING
    Skill.WRITING -> TITLE_WRITING
    Skill.SPEAKING -> TITLE_SPEAKING
    Skill.TRANSLATION -> TITLE_TRANSLATION
    else -> LocalizedText.Empty
}

private val TITLE_LISTENING = LocalizedText.of(Langs.ID to "Mendengar", Langs.EN to "Listening", Langs.ZH to "听力")
private val TITLE_READING = LocalizedText.of(Langs.ID to "Membaca", Langs.EN to "Reading", Langs.ZH to "阅读")
private val TITLE_WRITING = LocalizedText.of(Langs.ID to "Menulis", Langs.EN to "Writing", Langs.ZH to "书写")
private val TITLE_SPEAKING = LocalizedText.of(Langs.ID to "Berbicara", Langs.EN to "Speaking", Langs.ZH to "口语")
private val TITLE_TRANSLATION =
    LocalizedText.of(Langs.ID to "Menerjemahkan", Langs.EN to "Translation", Langs.ZH to "翻译")

private const val SUBJECT_ID = "hsk"
private const val LEVEL_PREFIX = "HSK "
private const val DEFAULT_PART_MAX = 100

private const val TIMING_PAPER_TOTAL = "paper_total"
private const val TIMING_PER_PART = "per_part"
private const val TIMING_PER_SECTION = "per_section"
private const val TIMING_UNTIMED = "untimed"
private const val NAVIGATION_PART_LOCKED = "part_locked"
private const val NAVIGATION_SECTION_LOCKED = "section_locked"

private const val AUDIO_BLOCK = "audio"
private const val IMAGE_BLOCK = "image"
private const val PASSAGE_BLOCK = "passage"
