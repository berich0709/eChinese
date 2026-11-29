package com.echinese.feature.exam.prep

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.data.study.PaperHistory
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.Item
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.course.PaperGroup
import com.echinese.core.model.course.PaperPart
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.syllabus.Skill
import com.echinese.core.model.syllabus.SyllabusLevel
import androidx.compose.runtime.Composable
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/*
 * V-16 测试数据：P23 报告与 repos 试卷桥接用。
 *
 * 报告贴近原型 P23：总分 138 / 300（估算）、听 49 / 读 60 / 写 29、上次 121（+17）、
 * 三个薄弱考点（量词、多少、听力题型）对应卷内 5 道题。
 * 备考 / 预计分数用到的假仓库复用 [fullPrepRepositories]（V-15），这里只补考纲与试卷。
 */

/** 报告里的三个薄弱考点（语法两点、题型一点），按失分从多到少。 */
internal val prepWeakPointIds: List<String> = listOf("G-3-量词-01", "G-3-多少-01", "Q-3-listening")

/** 上面三个考点的内容（名称跟随界面语言，来自数据）。 */
internal val prepPoints: List<KnowledgePoint> = listOf(
    KnowledgePoint.Grammar(
        id = "G-3-量词-01",
        level = 3,
        title = testTitle("量词", "Measure words", "Kata bantu bilangan"),
        pattern = "数词 + 量词 + 名词",
    ),
    KnowledgePoint.Grammar(
        id = "G-3-多少-01",
        level = 3,
        title = testTitle("多少 / 几", "多少 / 几", "多少 / 几"),
        pattern = "多少 + 名词？ / 几 + 量词 + 名词？",
    ),
    KnowledgePoint.QuestionType(
        id = "Q-3-listening",
        level = 3,
        part = Skill.LISTENING,
        name = testTitle("听力", "Listening", "Mendengar"),
        questionCount = 30,
        examWeight = 0.4286,
    ),
)

private fun item(id: String, pointId: String, qtypeId: String? = null): Item = Item(
    id = id,
    type = "single_choice",
    primaryPointId = pointId,
    pointIds = emptyList(),
    qtypeId = qtypeId,
)

/** 报告对应的模考卷：三个部分，题挂着上门的薄弱考点。 */
internal val prepPaper: PaperContent = PaperContent(
    id = "mock-hsk3-1",
    kind = PAPER_KIND_MOCK,
    level = 3,
    title = testTitle("模考 1", "Mock test 1", "Simulasi 1"),
    timing = "paper_total",
    parts = listOf(
        PaperPart(
            id = "p-listening",
            part = Skill.LISTENING,
            groups = listOf(
                PaperGroup(
                    id = "g-listening-1",
                    items = listOf(
                        item("it-mock-01", "Q-3-listening", "Q-3-listening"),
                        item("it-mock-02", "W-一共", "Q-3-listening"),
                        item("it-mock-03", "G-3-多少-01", "Q-3-listening"),
                    ),
                ),
            ),
        ),
        PaperPart(
            id = "p-reading",
            part = Skill.READING,
            groups = listOf(
                PaperGroup(
                    id = "g-reading-1",
                    items = listOf(
                        item("it-mock-04", "G-3-量词-01", "Q-3-reading"),
                        item("it-mock-05", "W-茶", "Q-3-reading"),
                    ),
                ),
            ),
        ),
        PaperPart(
            id = "p-writing",
            part = Skill.WRITING,
            groups = listOf(PaperGroup(id = "g-writing-1", items = listOf(item("it-mock-06", "W-钱", "Q-3-writing")))),
        ),
    ),
)

/** 本次成绩：138 / 300，分项 49 / 60 / 29，薄弱考点是上面三个。 */
internal val prepCurrentResult: PaperResult = PaperResult(
    paperId = prepPaper.id,
    total = 138.0,
    totalMax = 300.0,
    parts = mapOf(Skill.LISTENING to 49.0, Skill.READING to 60.0, Skill.WRITING to 29.0),
    atMs = MOCK_AT_MS,
    isEstimate = true,
    weakPointIds = prepWeakPointIds,
)

/** 上次成绩：121 分（早一周），和现在比 +17。 */
internal val prepPreviousResult: PaperResult = prepCurrentResult.copy(
    total = 121.0,
    parts = mapOf(Skill.LISTENING to 42.0, Skill.READING to 55.0, Skill.WRITING to 24.0),
    atMs = MOCK_AT_MS - A_WEEK_MS,
    weakPointIds = emptyList(),
)

/** 固定的成绩历史：只有这张卷有记录，最新的在前。 */
internal class FakePaperHistory(private val results: List<PaperResult>) : PaperHistory {
    override suspend fun results(paperId: String, limit: Int): List<PaperResult> =
        results.filter { it.paperId == paperId }.take(limit.coerceAtLeast(0))
}

/** 三个部分各一个题型：分项卷转换成 v1 试卷时，分部标题取它的名称。 */
internal val prepQuestionTypes: List<KnowledgePoint.QuestionType> = listOf(
    KnowledgePoint.QuestionType(
        id = "Q-3-listening",
        level = 3,
        part = Skill.LISTENING,
        name = testTitle("听力", "Listening", "Mendengar"),
        questionCount = 30,
        examWeight = 0.4286,
    ),
    KnowledgePoint.QuestionType(
        id = "Q-3-reading",
        level = 3,
        part = Skill.READING,
        name = testTitle("阅读", "Reading", "Membaca"),
        questionCount = 30,
        examWeight = 0.4286,
    ),
    KnowledgePoint.QuestionType(
        id = "Q-3-writing",
        level = 3,
        part = Skill.WRITING,
        name = testTitle("书写", "Writing", "Menulis"),
        questionCount = 10,
        examWeight = 0.1429,
    ),
)

/** 只认识报告这几个考点的考纲仓库。 */
internal class PrepSyllabus(
    private val points: List<KnowledgePoint> = prepPoints,
    private val questionTypes: List<KnowledgePoint.QuestionType> = prepQuestionTypes,
) : SyllabusRepository {
    override suspend fun levels(): List<SyllabusLevel> =
        listOf(SyllabusLevel(level = 3, wordCount = 1000, grammarCount = 210, totalMax = 300))

    override fun points(level: Int, kind: String?): Flow<List<KnowledgePoint>> = flowOf(points)

    override suspend fun point(pointId: String): KnowledgePoint? = points.firstOrNull { it.id == pointId }

    override suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint> =
        ids.mapNotNull { id -> points.firstOrNull { it.id == id } }

    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> = questionTypes
}

/** 只认识一张 repos 卷的课程仓库；不认识的 id 抛异常（与「v1 卷取不到 repos 内容」一致）。 */
internal class PrepCourses(
    private val paper: PaperContent? = prepPaper,
    private val course: CourseSummary? = testCourse,
) : CourseRepository {
    override suspend fun courses(): List<CourseSummary> = listOfNotNull(course)

    override suspend fun courseForLevel(level: Int, purpose: String): CourseSummary? = course?.takeIf { it.level == level }

    override suspend fun outline(courseId: String): CourseOutline = CourseOutline(id = courseId, level = 3)

    override suspend fun lesson(lessonId: String): CourseLesson = CourseLesson(id = lessonId)

    override suspend fun items(ids: List<String>): List<Item> = ids.mapNotNull { id -> itemOf(id) }

    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = emptyList()

    override suspend fun paper(paperId: String): PaperContent =
        paper?.takeIf { it.id == paperId } ?: error("no v2 paper: $paperId")

    private fun itemOf(id: String): Item? = paper?.parts
        ?.flatMap { it.groups }
        ?.flatMap { it.items }
        ?.firstOrNull { it.id == id }
}

/** 报告页的仓库：考纲只有三个考点、课程只有一张卷，其余（目标 / 预计分数 / 历史）复用 V-15 的假仓库。 */
internal fun prepReportRepositories(
    paper: PaperContent? = prepPaper,
    points: List<KnowledgePoint> = prepPoints,
): Repositories {
    val base = fullPrepRepositories()
    return Repositories(
        syllabus = PrepSyllabus(points),
        courses = PrepCourses(paper),
        study = base.study,
        speech = base.speech,
    )
}

internal fun prepReportState(
    current: PaperResult? = prepCurrentResult,
    previous: PaperResult? = prepPreviousResult,
    paper: PaperContent? = prepPaper,
): PaperReportUiState = paperReportState(
    paperId = prepPaper.id,
    paper = paper,
    current = current,
    previous = previous,
    points = prepPoints,
    courseId = testCourse.id,
    weakItems = weakItemIds(paper, current?.weakPointIds.orEmpty(), 10),
)

private const val A_WEEK_MS = 7L * 24L * 60L * 60L * 1000L

/**
 * 只用来验证「作答 → repos Attempt」编码的最小题型插件（真实插件在 interactions 模块）。
 * encodeResponse 把字符串作答包成 {"choice": "..."}，与单选的判分输入同构。
 */
internal object FakeChoicePlugin : StepPlugin<Unit, String> {
    override val type = "single_choice"
    override val answerable = true

    override fun decode(payload: JsonObject) = Unit

    override fun encodeResponse(response: String): JsonObject = buildJsonObject { put("choice", response) }

    override fun decodeResponse(json: JsonObject): String = ""

    @Composable
    override fun Content(payload: Unit, state: StepUiState<String>, host: StepHost) = Unit
}
