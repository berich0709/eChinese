package com.echinese.core.data.study

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.mock.v2.MockSpeechRepository
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.Course
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.MediaRef
import com.echinese.core.model.content.NodeTree
import com.echinese.core.model.content.ScoringSpec
import com.echinese.core.model.v2.CourseLesson
import com.echinese.core.model.v2.Item
import com.echinese.core.model.v2.KnowledgePoint
import com.echinese.core.model.v2.Material
import com.echinese.core.model.v2.MaterialLine
import com.echinese.core.model.v2.Pitfall
import com.echinese.core.model.v2.PosLevel
import com.echinese.core.model.v2.Section
import com.echinese.core.model.v2.SectionKind
import com.echinese.core.model.v2.Sentence
import com.echinese.core.model.v2.SentenceChar
import com.echinese.core.model.v2.TodayKind
import com.echinese.core.model.v2.TodayPartV2
import com.echinese.core.model.v2.TodayPlanV2
import com.echinese.core.model.v2.TodayReason
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.JsonObject

/*
 * V-05 单测夹具：一门 HSK 3 的完整课（课文 / 生词 / 语法 / 练习 / 小测）、考点（词 + 语法）、
 * 今日计划用到的题组，以及假的 v1 课程仓库。只用内存数据，不联网。
 */

internal const val PLAY_DATE = "2026-11-21"

internal val dialogueMaterial = Material(
    kind = "dialogue",
    lines = listOf(
        MaterialLine(
            speaker = LocalizedText.of(Langs.ID to "Pelayan", Langs.ZH to "服务员"),
            sentence = Sentence(
                text = "请给我菜单。",
                chars = listOf(
                    SentenceChar("请", "qǐng", "W-1"),
                    SentenceChar("给", "gěi"),
                    SentenceChar("我", "wǒ"),
                    SentenceChar("菜", "cài"),
                    SentenceChar("单", "dān"),
                    SentenceChar("。"),
                ),
                translation = LocalizedText.of(
                    Langs.ID to "Tolong beri saya menu.",
                    Langs.ZH to "请给我菜单。",
                ),
                audio = MediaRef("tts:请给我菜单。"),
            ),
        ),
    ),
)

internal val menuWord = KnowledgePoint.Word(
    id = "W-1",
    level = 2,
    hanzi = "菜单",
    pinyin = "càidān",
    meaning = LocalizedText.of(Langs.ID to "menu", Langs.EN to "menu", Langs.ZH to "菜单"),
    pos = listOf(PosLevel("名词", 2)),
    audio = MediaRef("tts:菜单"),
    examples = listOf(
        Sentence(
            text = "菜单在这儿。",
            chars = listOf(SentenceChar("菜", "cài"), SentenceChar("单", "dān"), SentenceChar("。")),
            translation = LocalizedText.of(Langs.ID to "Menunya di sini."),
            audio = MediaRef("tts:菜单在这儿。"),
        ),
    ),
)

internal val riceWord = KnowledgePoint.Word(id = "W-2", level = 1, hanzi = "米饭", pinyin = "mǐfàn")

internal val teaWord = KnowledgePoint.Word(id = "W-3", level = 1, hanzi = "茶", pinyin = "chá")

internal val measureGrammar = KnowledgePoint.Grammar(
    id = "G-1",
    level = 3,
    title = LocalizedText.of(Langs.ID to "Kata penggolong", Langs.EN to "Measure words", Langs.ZH to "量词"),
    pattern = "数词 + 量词 + 名词",
    explain = LocalizedText.of(Langs.ID to "Angka harus diikuti kata penggolong.", Langs.ZH to "数词后要加量词。"),
    localContrast = LocalizedText.of(Langs.ID to "Bahasa Indonesia memakai se- + wadah.", Langs.ZH to "印尼语用 se- + 容器。"),
    pitfalls = listOf(
        Pitfall("我要一茶。", "我要一杯茶。", LocalizedText.of(Langs.ZH to "漏了量词"), audience = "id"),
        Pitfall("我要杯一茶。", "我要一杯茶。", LocalizedText.of(Langs.ZH to "量词位置"), audience = null),
        Pitfall("I want one tea.", "我要一杯茶。", LocalizedText.of(Langs.EN to "English only"), audience = "en"),
    ),
    examples = listOf(
        Sentence(
            text = "一杯茶",
            chars = listOf(SentenceChar("一", "yì"), SentenceChar("杯", "bēi"), SentenceChar("茶", "chá")),
            translation = LocalizedText.of(Langs.ID to "segelas teh"),
            audio = MediaRef("tts:一杯茶"),
        ),
    ),
)

internal val possessiveGrammar = KnowledgePoint.Grammar(
    id = "G-2",
    level = 1,
    title = LocalizedText.of(Langs.ZH to "的"),
    pattern = "名词 + 的 + 名词",
    explain = LocalizedText.of(Langs.ZH to "表示所属。"),
    pitfalls = listOf(Pitfall("我书", "我的书", LocalizedText.of(Langs.ZH to "漏了「的」"))),
)

internal val playPoints: List<KnowledgePoint> = listOf(
    menuWord,
    riceWord,
    teaWord,
    measureGrammar,
    possessiveGrammar,
)

internal fun answerItem(
    id: String,
    type: String = "single_choice",
    pointId: String,
    extraPoints: List<String> = emptyList(),
    payload: JsonObject = JsonObject(emptyMap()),
): Item = Item(
    id = id,
    type = type,
    primaryPointId = pointId,
    pointIds = extraPoints,
    payload = payload,
    scoring = ScoringSpec(rule = "exact"),
)

internal fun wordCardItem(id: String, pointId: String, payload: JsonObject = JsonObject(emptyMap())): Item =
    Item(id = id, type = "word_card", primaryPointId = pointId, payload = payload)

/** 完整一课：课文（Material + 1 题）、生词（词卡 + 1 题）、语法（讲解 + 1 题）、练习、小测。 */
internal fun playLesson(wordPayload: JsonObject = JsonObject(emptyMap())): CourseLesson = CourseLesson(
    id = "L-3-04",
    version = 2,
    title = LocalizedText.of(Langs.ID to "Di restoran", Langs.EN to "At the restaurant", Langs.ZH to "在饭馆"),
    sections = listOf(
        Section(
            kind = SectionKind.DIALOGUE,
            material = dialogueMaterial,
            items = listOf(answerItem("it-3-04-01", "true_false", "T-3-饮食")),
        ),
        Section(
            kind = SectionKind.WORDS,
            items = listOf(
                wordCardItem("it-3-04-02", "W-1", wordPayload),
                answerItem("it-3-04-03", pointId = "W-2"),
            ),
        ),
        Section(
            kind = SectionKind.GRAMMAR,
            grammarPointId = "G-1",
            items = listOf(answerItem("it-3-04-04", "fill_blank", "G-1")),
        ),
        Section(
            kind = SectionKind.PRACTICE,
            items = listOf(answerItem("it-3-04-05", "multi_choice", "W-1", extraPoints = listOf("G-2"))),
        ),
        Section(
            kind = SectionKind.QUIZ,
            items = listOf(answerItem("it-3-04-06", pointId = "W-3")),
        ),
    ),
)

internal val reviewItemIds = listOf("it-review-1", "it-review-2")
internal val drillItemIds = listOf("it-drill-1")

private fun reviewItems(): List<Item> = reviewItemIds.map { answerItem(it, pointId = "W-2") }

private fun drillItems(): List<Item> = listOf(answerItem(drillItemIds.single(), pointId = "W-3"))

internal fun playCourses(
    lesson: CourseLesson = playLesson(),
    outlines: Map<String, com.echinese.core.model.v2.CourseOutline> = emptyMap(),
    summaries: List<com.echinese.core.model.v2.CourseSummary> = emptyList(),
    papers: List<com.echinese.core.model.v2.PaperV2> = emptyList(),
): FakeCourses = FakeCourses(
    outlines = outlines,
    summaries = summaries,
    lessons = mapOf(lesson.id to lesson),
    itemList = lesson.sections.flatMap { it.items } + reviewItems() + drillItems(),
    paperList = papers,
)

internal fun threePartPlan(lessonId: String = "L-3-04"): TodayPlanV2 = TodayPlanV2(
    date = PLAY_DATE,
    minutes = 20,
    parts = listOf(
        TodayPartV2(
            kind = TodayKind.REVIEW,
            itemIds = reviewItemIds,
            reason = TodayReason.DUE,
        ),
        TodayPartV2(
            kind = TodayKind.LESSON_SECTION,
            lessonId = lessonId,
            sectionKind = SectionKind.GRAMMAR,
            reason = TodayReason.NEXT_LESSON,
        ),
        TodayPartV2(
            kind = TodayKind.DRILL,
            itemIds = drillItemIds,
            reason = TodayReason.WEAK_QTYPE,
        ),
    ),
)

internal fun playRepositories(
    plan: TodayPlanV2 = TodayPlanV2(date = PLAY_DATE, minutes = 0),
    lesson: CourseLesson = playLesson(),
): RepositoriesV2 = RepositoriesV2(
    syllabus = testSyllabus(points = playPoints),
    courses = playCourses(lesson),
    study = todayStudy(plan),
    speech = MockSpeechRepository(),
)

/** 只替换 today 的 StudyRepository；其余方法交给一个空数据的本机仓库。 */
internal fun todayStudy(plan: TodayPlanV2): StudyRepository =
    object : StudyRepository by LocalStudyRepository(
        MemoryStudyStore(),
        FakeCourses(),
        testSyllabus(),
        FakeClock(),
        TimeZone.UTC,
    ) {
        override suspend fun today(date: String): TodayPlanV2 = plan
    }

/** 记录调用的 v1 课程仓库：v2 播放 id 不应该走到这里。 */
internal class RecordingCourses(val v1Lesson: Lesson = Lesson(id = "v1-lesson")) : CourseRepository {

    var requestedLessonId: String? = null
        private set

    var completedNode: Triple<String, String, Int>? = null
        private set

    override fun courses(subjectId: String): Flow<List<Course>> = flowOf(emptyList())

    override fun tree(courseId: String): Flow<NodeTree> = flowOf(NodeTree(courseId = courseId))

    override suspend fun lesson(lessonId: String): Lesson {
        requestedLessonId = lessonId
        return v1Lesson
    }

    override suspend fun completeNode(courseId: String, nodeId: String, stars: Int) {
        completedNode = Triple(courseId, nodeId, stars)
    }
}

