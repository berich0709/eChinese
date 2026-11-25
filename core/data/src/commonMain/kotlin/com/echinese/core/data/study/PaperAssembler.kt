package com.echinese.core.data.study

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.play.StemBlock
import com.echinese.core.model.play.Group
import com.echinese.core.model.play.Paper
import com.echinese.core.model.play.PaperScoring
import com.echinese.core.model.play.Section
import com.echinese.core.model.course.Material
import com.echinese.core.model.course.MaterialLine
import com.echinese.core.model.course.PaperPart
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.syllabus.Skill
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/*
 * 内容模型的试卷 → 播放协议（考试）试卷。
 *
 * 考试引擎（engine:exam：计时、答题卡、判分、成绩）只认播放协议的 [Paper]；
 * 内容模型的 [PaperContent] 结构与它相同、字段改名：
 *   parts → sections（part.part 是分部 listening / reading / writing，sections 的 id 沿用 part.id）
 *   groups → groups（材料 Material → 题干块，items: Item → Step，直接 [Item.toStep]）
 *   timing：paper_total / per_part / untimed → paper_total / per_section / untimed
 *   navigation：free / part_locked → free / section_locked
 *
 * 满分 / 及格线取考纲级别（官方未公布及格线时为 null，界面显示估算）；分部标题按 [PaperPart.part]
 * 用通用名称（Q-06 ⑥，三语与考纲的分部名称一致）。
 */

internal class PaperAssembler(
    private val courses: CourseRepository,
    private val syllabus: SyllabusRepository,
) {
    /** 内容里能找到该卷时转成播放协议；找不到（404、离线且无缓存）返回 null，由宿主显示错误态。 */
    suspend fun paper(paperId: String): Paper? {
        val paper = tryOrNull { courses.paper(paperId) } ?: return null
        val levelInfo = tryOrNull { syllabus.levels() }?.firstOrNull { it.level == paper.level }
        // 整卷时长在试卷列表（PaperSummary.durationSec）里；分部没写时长时用它计时。
        val summaryDuration = tryOrNull { courses.papers(paper.level) }
            ?.firstOrNull { it.id == paperId }?.durationSec
        return paper.toPaper(
            totalMax = levelInfo?.totalMax ?: 0,
            passLine = levelInfo?.passLine,
            totalDurationSec = summaryDuration,
        )
    }
}

/** 内容试卷 → 播放协议试卷（纯函数，单测直接覆盖）。 */
internal fun PaperContent.toPaper(
    totalMax: Int,
    passLine: Int?,
    /** 试卷列表给的整卷时长；分部都没写时长时，paper_total 用它计时。 */
    totalDurationSec: Int? = null,
): Paper {
    val playTiming = resolvedTiming(timing, parts, totalDurationSec)
    val playNavigation = playNavigation(navigation)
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
        timing = playTiming,
        navigation = playNavigation,
        durationSec = durationSec(playTiming, totalDurationSec),
        sections = parts.map { part -> part.toPlaySection(partMax) },
        scoring = PaperScoring(
            sectionMax = parts.associate { it.id to partMax },
            totalMax = max,
            passLine = passLine,
        ),
    )
}

private fun PaperPart.toPlaySection(partMax: Int): Section =
    Section(
        id = id,
        // 内容模型的分部没有自己的标题：按分部类型用通用名称，不拿「第一个题型的名称」当代替。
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

/** 内容模型的 timing → 播放协议 timing（引擎按播放协议的策略名注册）。 */
internal fun playTiming(timing: String): String = when (timing) {
    TIMING_PER_PART -> TIMING_PER_SECTION
    else -> timing
}

/**
 * 计时要用的时长在内容侧可能缺失（PaperContent 只有分部时长，演示 JSON 连分部时长都没有）。
 * 计时策略遇到 0 秒会在第一次 tick 就判「时间到」并自动交卷，所以缺时长时降级为不限时：
 * 宁可少一个倒计时，也不能一进考场就被自动交卷。
 */
private fun resolvedTiming(timing: String, parts: List<PaperPart>, totalDurationSec: Int?): String {
    val mapped = playTiming(timing)
    val durations = parts.map { it.durationSec ?: 0 }
    val hasTotal = (totalDurationSec ?: 0) > 0
    return when {
        mapped == TIMING_PAPER_TOTAL && durations.sum() <= 0 && !hasTotal -> TIMING_UNTIMED
        mapped == TIMING_PER_SECTION && durations.isEmpty() -> TIMING_UNTIMED
        else -> mapped
    }
}

/** 内容模型的 navigation → 播放协议 navigation。 */
internal fun playNavigation(navigation: String): String = when (navigation) {
    NAVIGATION_PART_LOCKED -> NAVIGATION_SECTION_LOCKED
    else -> navigation
}

/** 整卷时长只有 paper_total 用得上：各分部时长之和；分部没写时用试卷列表的整卷时长。 */
private fun PaperContent.durationSec(playTiming: String, totalDurationSec: Int?): Int? {
    if (playTiming != TIMING_PAPER_TOTAL) return null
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
