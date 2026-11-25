package com.echinese.core.data.study

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.Example
import com.echinese.core.model.play.HanziChar
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.play.Step
import com.echinese.core.model.play.StepPitfall
import com.echinese.core.model.play.Word as PlayWord
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.Item
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.course.Material
import com.echinese.core.model.syllabus.Pitfall
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.course.LessonSection
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.syllabus.Sentence
import com.echinese.core.model.study.TodayKind
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/*
 * 内容模型 → 播放协议：把一门课 / 今日计划 / 一组题展开成课时页可播放的 [Lesson]。
 *
 * 规则（docs/sop/09-一课的详细设计.md）：
 * - 整课按 LessonSection 顺序；单环节只取该环节；
 * - dialogue 环节有 material 时先插展示步骤（type = dialogue，payload = Material JSON，
 *   knowledge = 课文里出现的 pointId）；
 * - grammar 环节有 grammarPointId 时先插 explain_card（块按 V-07 的格式由 GrammarPoint 生成）；
 * - 题目按 [Item.toStep] 转成步骤，section = 所属环节；
 * - word_card 的 payload 缺 word 时按 primaryPointId 的 WordPoint 填；
 * - 作答类题目的 pitfalls 取题目考点里的 GrammarPoint.pitfalls（audience 为空或 id）；
 * - items 目标里 review:due / review:wrong 的步骤带「复习」来源标签。
 *
 * 内容读取失败交给调用方（课时页显示加载失败），状态 / 事件由引擎处理。
 */

/** 环节展示步骤的 id 后缀；同一课里每种展示步骤只有一个。 */
private const val MATERIAL_STEP = "material"
private const val EXPLAIN_STEP = "explain"

private const val WORD_CARD = "word_card"
private const val TAG_REVIEW = "review"
private const val AUDIENCE_ID = "id"
private const val REVIEW_KEY_PREFIX = "review:"

/** 去重 pitfalls 用的分隔符（wrong / right 里不会出现 \u0000）。 */
private const val PITFALL_SEPARATOR = "\u0000"

private val TODAY_TITLE = LocalizedText.of(
    Langs.ID to "Belajar hari ini",
    Langs.EN to "Today's study",
    Langs.ZH to "今天的学习",
)

private val CONTRAST_TITLE = LocalizedText.of(
    Langs.ID to "Bandingkan dengan bahasa Indonesia",
    Langs.EN to "Compare with Indonesian",
    Langs.ZH to "对比印尼语",
)

/** 多语言文本是否有内容；全空视为缺失。 */
private val LocalizedText.hasText: Boolean
    get() = values.any { (_, text) -> text.isNotBlank() }

internal class LessonAssembler(
    private val courses: CourseRepository,
    private val syllabus: SyllabusRepository,
    private val study: StudyRepository,
) {

    /** 本课 / 今日计划内取过的考点（没取到也记 null，避免重复请求）。 */
    private val points = mutableMapOf<String, KnowledgePoint?>()

    /** 播放 id + 解析后的目标 → 课时。不认识的播放目标由调用方在解析阶段过滤。 */
    suspend fun assemble(playId: String, target: PlayIds.Target): Lesson = when (target) {
        is PlayIds.Target.Lesson -> lesson(playId, target)
        is PlayIds.Target.Today -> today(playId, target)
        is PlayIds.Target.Items -> items(playId, target)
    }

    // ── 播放目标 ──

    private suspend fun lesson(playId: String, target: PlayIds.Target.Lesson): Lesson {
        val source = courses.lesson(target.lessonId)
        val sections = if (target.section == null) {
            source.sections
        } else {
            source.sections.filter { it.kind == target.section }
        }
        ensurePoints(neededPointIds(sections))
        return Lesson(id = playId, title = source.title, steps = stepsOf(source, sections))
    }

    private suspend fun today(playId: String, target: PlayIds.Target.Today): Lesson {
        val plan = study.today(target.date)
        val steps = mutableListOf<Step>()
        for (part in plan.parts) {
            when (part.kind) {
                TodayKind.REVIEW -> steps += itemSteps(part.itemIds, tag = TAG_REVIEW, section = null)
                TodayKind.LESSON_SECTION -> {
                    val lessonId = part.lessonId
                    val sectionKind = part.sectionKind
                    if (lessonId != null && sectionKind != null) {
                        steps += sectionSteps(lessonId, sectionKind)
                    }
                }
                TodayKind.DRILL -> steps += itemSteps(part.itemIds, tag = null, section = null)
                else -> Unit
            }
        }
        return Lesson(id = playId, title = TODAY_TITLE, steps = steps)
    }

    private suspend fun items(playId: String, target: PlayIds.Target.Items): Lesson {
        // 复习来源的题目在播放器里显示「复习」标签（与今日计划的复习段一致）。
        val tag = if (target.key.startsWith(REVIEW_KEY_PREFIX)) TAG_REVIEW else null
        return Lesson(id = playId, title = TODAY_TITLE, steps = itemSteps(target.itemIds, tag = tag, section = null))
    }

    // ── 课 / 环节 → 步骤 ──

    /** 今日计划的环节段与整课 / 单环节用同一套规则：先展示步骤，再题。 */
    private suspend fun sectionSteps(lessonId: String, sectionKind: String): List<Step> {
        val source = courses.lesson(lessonId)
        val sections = source.sections.filter { it.kind == sectionKind }
        ensurePoints(neededPointIds(sections))
        return stepsOf(source, sections)
    }

    private fun stepsOf(source: CourseLesson, sections: List<LessonSection>): List<Step> = buildList {
        for (section in sections) {
            if (section.kind == SectionKind.DIALOGUE) {
                section.material?.let { add(dialogueStep(source.id, it)) }
            }
            if (section.kind == SectionKind.GRAMMAR) {
                val grammar = section.grammarPointId?.let { point(it) as? KnowledgePoint.Grammar }
                if (grammar != null) add(explainCardStep(source.id, grammar))
            }
            section.items.forEach { add(itemStep(it, tag = null, section = section.kind)) }
        }
    }

    /** 这一批步骤要用到的考点：语法讲解、题目的 pitfalls / word_card 填充。 */
    private fun neededPointIds(sections: List<LessonSection>): List<String> = buildList {
        for (section in sections) {
            section.grammarPointId?.let(::add)
            for (item in section.items) {
                addAll(item.allPointIds)
                if (item.type == WORD_CARD) add(item.primaryPointId)
            }
        }
    }

    // ── 展示步骤 ──

    private fun dialogueStep(lessonId: String, material: Material): Step = Step(
        id = "$lessonId:${SectionKind.DIALOGUE}:$MATERIAL_STEP",
        type = "dialogue",
        payload = EJson.encodeToJsonElement(Material.serializer(), material).jsonObject,
        knowledge = dialoguePointIds(material),
        section = SectionKind.DIALOGUE,
    )

    private fun dialoguePointIds(material: Material): List<String> {
        val ids = linkedSetOf<String>()
        for (line in material.lines) {
            for (char in line.sentence.chars) char.pointId?.takeIf { it.isNotBlank() }?.let(ids::add)
            for (id in line.sentence.highlight) id.takeIf { it.isNotBlank() }?.let(ids::add)
        }
        return ids.toList()
    }

    private fun explainCardStep(lessonId: String, grammar: KnowledgePoint.Grammar): Step = Step(
        id = "$lessonId:${SectionKind.GRAMMAR}:$EXPLAIN_STEP",
        type = "explain_card",
        payload = explainCardPayload(grammar),
        section = SectionKind.GRAMMAR,
    )

    /**
     * 按 V-07 的块格式由 GrammarPoint 生成讲解卡：
     * badge ← 等级、pattern ← pattern、p ← explain、contrast ← localContrast、
     * pitfall ← pitfalls（audience 为空或 id）、example ← examples。
     */
    private fun explainCardPayload(grammar: KnowledgePoint.Grammar): JsonObject = buildJsonObject {
        val title = grammar.title.takeIf { it.hasText } ?: LocalizedText.of(Langs.ZH to grammar.pattern)
        put("title", localized(title))
        put(
            "blocks",
            buildJsonArray {
                add(
                    buildJsonObject {
                        put("type", "badge")
                        put("text", localized(grammarBadge(grammar.level)))
                    },
                )
                if (grammar.pattern.isNotBlank()) {
                    add(
                        buildJsonObject {
                            put("type", "pattern")
                            put("text", grammar.pattern)
                        },
                    )
                }
                if (grammar.explain.hasText) {
                    add(
                        buildJsonObject {
                            put("type", "p")
                            put("text", localized(grammar.explain))
                        },
                    )
                }
                if (grammar.localContrast.hasText) {
                    add(
                        buildJsonObject {
                            put("type", "contrast")
                            put("title", localized(CONTRAST_TITLE))
                            put("text", localized(grammar.localContrast))
                        },
                    )
                }
                grammar.pitfalls.filter(::audienceMatches).forEach { pitfall ->
                    add(pitfallBlock(pitfall))
                }
                grammar.examples.forEach { example -> exampleBlock(example)?.let { add(it) } }
            },
        )
    }

    private fun pitfallBlock(pitfall: Pitfall): JsonObject = buildJsonObject {
        put("type", "pitfall")
        put("wrong", pitfall.wrong)
        put("right", pitfall.right)
        if (pitfall.note.hasText) put("note", localized(pitfall.note))
    }

    private fun exampleBlock(sentence: Sentence): JsonObject? {
        val chars = sentence.chars.filter { it.c.isNotBlank() }
        if (chars.isEmpty()) return null
        return buildJsonObject {
            put("type", "example")
            put(
                "chars",
                buildJsonArray {
                    chars.forEach { char ->
                        add(
                            buildJsonObject {
                                put("c", char.c)
                                if (char.pinyin.isNotBlank()) put("pinyin", char.pinyin)
                            },
                        )
                    }
                },
            )
            if (sentence.translation.hasText) put("translation", localized(sentence.translation))
            sentence.audio?.let { audio -> put("audio", EJson.encodeToJsonElement(MediaRef.serializer(), audio)) }
        }
    }

    /** 等级标签（原型 #repos-L01-S10 的 badge）：HSK 3 · 语法。 */
    private fun grammarBadge(level: Int): LocalizedText = LocalizedText.of(
        Langs.ID to "HSK $level · Tata bahasa",
        Langs.EN to "HSK $level · Grammar",
        Langs.ZH to "HSK $level · 语法",
    )

    // ── 题 → 步骤 ──

    private suspend fun itemSteps(itemIds: List<String>, tag: String?, section: String?): List<Step> {
        val ids = itemIds.distinct()
        if (ids.isEmpty()) return emptyList()
        val byId = courses.items(ids).associateBy { it.id }
        // 内容里找不到的题跳过（可能是旧计划 / 已下架内容），不让整节课失败。
        val items = ids.mapNotNull { byId[it] }
        ensurePoints(items.flatMap { item -> item.allPointIds + if (item.type == WORD_CARD) listOf(item.primaryPointId) else emptyList() })
        return items.map { itemStep(it, tag, section) }
    }

    private fun itemStep(item: Item, tag: String?, section: String?): Step {
        val step = item.toStep(tag = tag, section = section)
        val word = if (item.type == WORD_CARD && item.payload["word"] !is JsonObject) {
            point(item.primaryPointId) as? KnowledgePoint.Word
        } else {
            null
        }
        val filled = if (word == null) step else step.copy(payload = wordPayload(word))
        val pitfalls = itemPitfalls(item)
        return if (pitfalls.isEmpty()) filled else withPitfalls(filled, pitfalls)
    }

    /** word_card 的 payload.word：由知识点里的 Word 生成 v1 词卡数据（与示例 JSON 同结构）。 */
    private fun wordPayload(point: KnowledgePoint.Word): JsonObject = buildJsonObject {
        put("word", EJson.encodeToJsonElement(PlayWord.serializer(), point.toPlayWord()))
    }

    private fun KnowledgePoint.Word.toPlayWord(): PlayWord = PlayWord(
        id = id,
        hanzi = hanzi,
        pinyin = pinyin,
        meaning = meaning,
        // repos 的词性只有中文名（如「名词」），v1 卡片按讲解语言取；缺翻译时回退到已有语言。
        partOfSpeech = pos.firstOrNull { it.pos.isNotBlank() }?.pos?.let { LocalizedText.of(Langs.ZH to it) },
        hskLevel = "HSK $level",
        audio = audio,
        examples = examples.mapNotNull { it.toPlayExample() },
        knowledge = listOf(id),
    )

    private fun Sentence.toPlayExample(): Example? {
        val chars = chars.mapNotNull { char ->
            char.c.takeIf { it.isNotBlank() }?.let {
                HanziChar(c = it, pinyin = char.pinyin.takeIf(String::isNotBlank))
            }
        }
        if (chars.isEmpty()) return null
        return Example(chars = chars, translation = translation.takeIf { it.hasText }, audio = audio)
    }

    /** 作答类步骤的常错：题目考点里的 GrammarPoint，audience 为空或 id 的。 */
    private fun itemPitfalls(item: Item): List<StepPitfall> {
        if (item.scoring == null) return emptyList()
        val seen = linkedSetOf<String>()
        val result = mutableListOf<StepPitfall>()
        for (pointId in item.allPointIds) {
            val grammar = point(pointId) as? KnowledgePoint.Grammar ?: continue
            for (pitfall in grammar.pitfalls) {
                if (!audienceMatches(pitfall)) continue
                if (!seen.add(pitfall.wrong + PITFALL_SEPARATOR + pitfall.right)) continue
                result += StepPitfall(wrong = pitfall.wrong, right = pitfall.right, note = pitfall.note)
            }
        }
        return result
    }

    private fun withPitfalls(step: Step, pitfalls: List<StepPitfall>): Step =
        step.copy(pitfalls = pitfalls, fallback = step.fallback.map { withPitfalls(it, pitfalls) })

    private fun audienceMatches(pitfall: Pitfall): Boolean =
        pitfall.audience.isNullOrBlank() || pitfall.audience == AUDIENCE_ID

    // ── 考点 ──

    /** 批量取考点并记入本课缓存；接口失败时降级为「没取到」（不阻塞课时）。 */
    private suspend fun ensurePoints(ids: Collection<String>) {
        val missing = ids.filter { it.isNotBlank() && it !in points }.distinct()
        if (missing.isEmpty()) return
        val found = tryOrNull { syllabus.pointsByIds(missing) }.orEmpty().associateBy { it.id }
        missing.forEach { points[it] = found[it] }
    }

    private fun point(pointId: String): KnowledgePoint? = points[pointId]

    private fun localized(text: LocalizedText) = EJson.encodeToJsonElement(LocalizedText.serializer(), text)
}
