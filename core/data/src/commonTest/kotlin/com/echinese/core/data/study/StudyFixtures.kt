package com.echinese.core.data.study

import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.Item
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.course.PaperGroup
import com.echinese.core.model.course.PaperPart
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.course.LessonSection
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.syllabus.SyllabusLevel
import com.echinese.core.model.syllabus.pointKindOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/*
 * V-04 单测的考纲 / 内容夹具：HSK 3、三个分项（听 42.86% / 读 42.86% / 写 14.29%），
 * 词 / 语法 / 字各三个级别各一条，题与分项卷都按题型挂好。
 */

internal const val TEST_COURSE_ID = "course-hsk3"
internal const val TEST_LEVEL = 3

internal fun qtype(
    id: String,
    part: String,
    weight: Double,
    level: Int = TEST_LEVEL,
): KnowledgePoint.QuestionType = KnowledgePoint.QuestionType(
    id = id,
    level = level,
    part = part,
    questionCount = 10,
    minutes = 10.0,
    examWeight = weight,
)

internal fun testExamStructure(level: Int = TEST_LEVEL): List<KnowledgePoint.QuestionType> = when (level) {
    1 -> listOf(qtype("Q-1-listening", "listening", 0.5, 1), qtype("Q-1-reading", "reading", 0.5, 1))
    2 -> listOf(
        qtype("Q-2-listening", "listening", 0.4167, 2),
        qtype("Q-2-reading", "reading", 0.4167, 2),
        qtype("Q-2-writing", "writing", 0.1667, 2),
    )
    else -> listOf(
        qtype("Q-3-listening", "listening", 0.4286),
        qtype("Q-3-reading", "reading", 0.4286),
        qtype("Q-3-writing", "writing", 0.1429),
    )
}

internal fun testLevel(
    level: Int = TEST_LEVEL,
    totalMax: Int = 300,
    passLine: Int? = null,
    examStructure: List<KnowledgePoint.QuestionType> = testExamStructure(level),
    wordCount: Int = 1000,
    charCount: Int = 655,
    grammarCount: Int = 210,
): SyllabusLevel = SyllabusLevel(
    level = level,
    wordCount = wordCount,
    charCount = charCount,
    grammarCount = grammarCount,
    examStructure = examStructure,
    passLine = passLine,
    totalMax = totalMax,
)

internal fun testPoints(): List<KnowledgePoint> = listOf(
    KnowledgePoint.Word(id = "W-1", level = 1, hanzi = "你好", pinyin = "nǐhǎo"),
    KnowledgePoint.Word(id = "W-2", level = 2, hanzi = "米饭", pinyin = "mǐfàn"),
    KnowledgePoint.Word(id = "W-3", level = 3, hanzi = "菜单", pinyin = "càidān"),
    KnowledgePoint.Grammar(id = "G-1", level = 1, pattern = "是……的"),
    KnowledgePoint.Grammar(id = "G-2", level = 2, pattern = "会 + 动词"),
    KnowledgePoint.Grammar(id = "G-3", level = 3, pattern = "一 + 量词"),
    KnowledgePoint.Char(id = "C-1", level = 1, char = "你"),
    KnowledgePoint.Char(id = "C-2", level = 2, char = "米"),
    KnowledgePoint.Char(id = "C-3", level = 3, char = "菜"),
)

internal fun testSyllabus(
    levels: List<SyllabusLevel> = listOf(testLevel()),
    points: List<KnowledgePoint> = testPoints(),
): SyllabusRepository = FakeSyllabus(levels, points)

private class FakeSyllabus(
    private val levels: List<SyllabusLevel>,
    private val points: List<KnowledgePoint>,
) : SyllabusRepository {

    override suspend fun levels(): List<SyllabusLevel> = levels

    override fun points(level: Int, kind: String?): Flow<List<KnowledgePoint>> = flowOf(
        points.filter { it.level == level && (kind == null || pointKindOf(it.id) == kind) },
    )

    override suspend fun point(pointId: String): KnowledgePoint? = points.firstOrNull { it.id == pointId }

    override suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint> {
        val byId = points.associateBy { it.id }
        return ids.mapNotNull { byId[it] }
    }

    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> =
        levels.firstOrNull { it.level == level }?.examStructure.orEmpty()
}

internal fun testItem(
    id: String,
    primaryPointId: String,
    qtypeId: String? = null,
    answerable: Boolean = true,
): Item = Item(
    id = id,
    type = "single_choice",
    scoring = if (answerable) ScoringSpec(rule = "exact") else null,
    primaryPointId = primaryPointId,
    qtypeId = qtypeId,
)

internal fun testLesson(lessonId: String, items: List<Item>): CourseLesson = CourseLesson(
    id = lessonId,
    sections = listOf(
        LessonSection(kind = SectionKind.DIALOGUE, items = items),
        LessonSection(kind = SectionKind.WORDS),
        LessonSection(kind = SectionKind.GRAMMAR),
        LessonSection(kind = SectionKind.PRACTICE),
        LessonSection(kind = SectionKind.QUIZ),
    ),
)

internal fun sectionPaper(
    part: String,
    qtypeId: String,
    itemCount: Int = 5,
): PaperContent = PaperContent(
    id = "section-$qtypeId",
    kind = "section",
    level = TEST_LEVEL,
    parts = listOf(
        PaperPart(
            id = "p-$part",
            part = part,
            groups = listOf(
                PaperGroup(
                    id = "g-$part",
                    items = (1..itemCount).map { index ->
                        testItem(
                            id = "$qtypeId-item-$index",
                            primaryPointId = "W-$index",
                            qtypeId = qtypeId,
                        )
                    },
                ),
            ),
        ),
    ),
)

internal fun quickPaper(): PaperContent = PaperContent(
    id = "quick-hsk3",
    kind = "quick",
    level = TEST_LEVEL,
    parts = listOf(
        PaperPart(id = "p-listening", part = "listening", groups = listOf(PaperGroup(id = "g1", items = listOf(testItem("q1", "W-1", "Q-3-listening"))))),
        PaperPart(id = "p-reading", part = "reading", groups = listOf(PaperGroup(id = "g2", items = listOf(testItem("q2", "W-2", "Q-3-reading"))))),
        PaperPart(id = "p-writing", part = "writing", groups = listOf(PaperGroup(id = "g3", items = listOf(testItem("q3", "W-3", "Q-3-writing"))))),
    ),
)

internal fun mockPaper(): PaperContent = PaperContent(
    id = "mock-hsk3-1",
    kind = "mock",
    level = TEST_LEVEL,
    parts = listOf(
        PaperPart(
            id = "p-listening",
            part = "listening",
            groups = listOf(
                PaperGroup(
                    id = "g-listening",
                    items = listOf(
                        testItem("m1", "W-1", "Q-3-listening"),
                        testItem("m2", "W-2", "Q-3-listening"),
                    ),
                ),
            ),
        ),
        PaperPart(
            id = "p-reading",
            part = "reading",
            groups = listOf(
                PaperGroup(
                    id = "g-reading",
                    items = listOf(
                        testItem("m3", "W-3", "Q-3-reading"),
                        testItem("m4", "G-1", "Q-3-reading"),
                    ),
                ),
            ),
        ),
        PaperPart(
            id = "p-writing",
            part = "writing",
            groups = listOf(
                PaperGroup(
                    id = "g-writing",
                    items = listOf(testItem("m5", "G-2", "Q-3-writing")),
                ),
            ),
        ),
    ),
)

/** 一套够用的 repos 内容：一门 HSK 3 课、6 课（2 个单元 × 3 课）、分项卷、快速测试与模考卷。 */
internal class StudyFixture(
    lessonIds: List<String> = listOf("L-3-01", "L-3-02", "L-3-03"),
    unitSize: Int = lessonIds.size.coerceAtLeast(1),
) {
    val outline: CourseOutline = testOutline(TEST_COURSE_ID, lessonIds, unitSize)
    val lessons: Map<String, CourseLesson> = lessonIds.first().let { first ->
        mapOf(
            first to testLesson(
                first,
                listOf(
                    testItem("it-w1", "W-1", "Q-3-reading"),
                    testItem("it-g1", "G-1", "Q-3-writing"),
                ),
            ),
        )
    }
    val items: List<Item> = lessons.values.flatMap { lesson -> lesson.sections.flatMap { it.items } }
    val sectionPapers: List<PaperContent> = listOf(
        sectionPaper("listening", "Q-3-listening"),
        sectionPaper("reading", "Q-3-reading"),
        sectionPaper("writing", "Q-3-writing"),
    )
    val papers: List<PaperContent> = sectionPapers + quickPaper() + mockPaper()
    val paperItems: List<Item> = papers.flatMap { paper ->
        paper.parts.flatMap { part -> part.groups.flatMap { it.items } }
    }

    val courses = FakeCourses(
        outlines = mapOf(TEST_COURSE_ID to outline),
        summaries = listOf(CourseSummary(id = TEST_COURSE_ID, level = TEST_LEVEL, unitCount = 2, lessonCount = lessonIds.size)),
        lessons = lessons,
        itemList = items + paperItems,
        paperList = papers,
    )
    val syllabus: SyllabusRepository = testSyllabus(
        levels = listOf(testLevel(1, totalMax = 200), testLevel(2, totalMax = 200), testLevel()),
        points = testPoints(),
    )
}
