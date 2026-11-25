package com.echinese.shell

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.api.PaperRepository
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.exam.Group
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.exam.PaperSummary
import com.echinese.core.model.exam.PlacementOutcome
import com.echinese.core.model.exam.Section
import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.feature.exam.quick.QuickCheckEntry
import com.echinese.shell.nav.NavState
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * O-01：快速测试交卷后的结果页「开始学习」直接打开起点课时，而不是只回到学习路径。
 *
 * 用一张只有一道单选题的临时卷把考试流程缩短；题目内容和定级结果都由测试提供，
 * 不联网、不依赖随机抽题。
 */
@OptIn(ExperimentalTestApi::class)
class QuickCheckResultTest {
    @Test
    fun 结果页开始学习直接进入起点课时() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = AppGraph(fakePlatform())
        val step = runBlocking { graph.repos.courses.lesson("ls-u3l3") }
            .steps.first { it.id == "st-choice-1" }
        val paper = Paper(
            id = "pp-quick-test",
            subjectId = "hsk",
            level = "HSK 2",
            kind = "placement",
            title = LocalizedText.of("id" to "Tes cepat", "en" to "Quick check", "zh" to "快速测试"),
            timing = "untimed",
            navigation = "free",
            sections = listOf(
                Section(
                    id = "reading",
                    title = LocalizedText.of("id" to "Membaca", "en" to "Reading", "zh" to "阅读"),
                    groups = listOf(Group(id = "g1", items = listOf(step))),
                ),
            ),
        )
        val outcome = PlacementOutcome(level = "HSK 2", courseId = "hsk2", unitNo = 3, startNodeId = "u3l3")
        val repos = graph.repos.copy(papers = SinglePaperRepository(paper, outcome))
        val nav = NavState()

        setContent {
            PhoneFrame {
                ETheme(strings = Strings("id", Plugins.strings), motion = MotionLevel.Off) {
                    QuickCheckEntry(
                        papers = repos.papers,
                        courses = repos.courses,
                        settings = repos.settings,
                        exams = graph.exams,
                        localProgress = graph.localProgress,
                    )
                        .Content(Route.QuickCheckRoute(count = 1), nav)
                }
            }
        }
        waitForIdle()
        onAllNodesWithText("MULAI TES")[0].performClick()
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithText("菜单").fetchSemanticsNodes().isNotEmpty() }
        onAllNodesWithText("菜单")[0].performClick()
        waitForIdle()

        onAllNodesWithText("Kirim ujian")[0].performClick()
        waitUntil(timeoutMillis = 3_000) {
            onAllNodesWithText("Kirim ujian").fetchSemanticsNodes().size >= 2
        }
        val confirm = onAllNodesWithText("Kirim ujian")
        confirm[confirm.fetchSemanticsNodes().size - 1].performClick()
        waitUntil(timeoutMillis = 3_000) {
            onAllNodesWithText("MULAI BELAJAR").fetchSemanticsNodes().isNotEmpty()
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/quick_check_result.png")

        onAllNodesWithText("MULAI BELAJAR")[0].performClick()
        waitUntil(timeoutMillis = 3_000) { nav.snapshot.top is Route.LessonRoute }
        val lesson = assertNotNull(nav.snapshot.top as? Route.LessonRoute, "结果页应直接打开课时")
        assertEquals("hsk2", lesson.courseId)
        assertEquals("u3l3", lesson.nodeId)
        assertEquals("ls-u3l3", lesson.lessonId)
    }
}

/** 只服务这一条测试的 PaperRepository：定级卷固定一道题，定级结果固定从 u3l3 开始。 */
private class SinglePaperRepository(
    private val paper: Paper,
    private val outcome: PlacementOutcome,
) : PaperRepository {
    override fun papers(subjectId: String, level: String?): Flow<List<PaperSummary>> = flowOf(emptyList())

    override suspend fun paper(paperId: String): Paper = paper

    override suspend fun recordResult(paperId: String, score: Int, passed: Boolean) = Unit

    override fun predictedScore(level: String): Flow<Int?> = flowOf(null)

    override suspend fun placementPaper(): Paper = paper

    override suspend fun placementOutcome(paperId: String, sectionScores: Map<String, Float>): PlacementOutcome = outcome
}
