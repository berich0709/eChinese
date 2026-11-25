package com.echinese.feature.learn.lesson

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.mock.MockResumeStore
import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.content.NodeTree
import com.echinese.core.model.content.ScoringSpec
import com.echinese.core.model.content.Step
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.FakeClock
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.engine.lesson.LessonRuntime
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.builtInRules
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.fallback.FallbackStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Z-05 截图：lesson_retry —— 整课 5 个环节，首轮在生词 / 练习 / 小测各错一题后进入错题重做。
 *
 * 用真实的 LessonEntry + LessonFlow 走首轮，验证宿主接线：
 * - 进度条分母 = 首轮 5 步 + 重做 3 步（会话 progressBefore = 整课步数）；
 * - 重做不计连对：截图上没有连对标签；继续答对 3 道重做题（正常会话到 3 连对）仍不出现「N BERUNTUN」；
 * - 环节标签行沿用整课的 5 个环节（重做课时只有 3 步，其中只有生词 / 练习 / 小测三个环节）。
 * 步骤用测试内的假插件，避免依赖 interactions 模块；界面文案用印尼语（正式语言）。
 */
@OptIn(ExperimentalTestApi::class)
class LessonRetryProgressShotTest {
    private class ShotCourseRepository(
        private val base: CourseRepository,
        private val lesson: Lesson,
        private val tree: NodeTree,
    ) : CourseRepository by base {
        override suspend fun lesson(lessonId: String): Lesson = lesson
        override fun tree(courseId: String): Flow<NodeTree> = MutableStateFlow(tree)
    }

    /** 展示类步骤：课文、语法等不判分的步骤。 */
    private object ShotDisplay : StepPlugin<Unit, Unit> {
        override val type = "retry_progress_display"
        override val answerable = false

        override fun decode(payload: JsonObject) = Unit
        override fun encodeResponse(response: Unit) = JsonObject(emptyMap())
        override fun decodeResponse(json: JsonObject) = Unit

        @Composable
        override fun Content(payload: Unit, state: StepUiState<Unit>, host: StepHost) = Unit
    }

    /** 作答插件：两个按钮分别提交错答 / 对答，模拟点选即交之外还需要「检查」的题。 */
    private object ShotChoice : StepPlugin<String, String> {
        override val type = "retry_progress_choice"
        override val answerable = true

        override fun decode(payload: JsonObject): String = payload["answer"]?.jsonPrimitive?.contentOrNull ?: "ok"

        override fun encodeResponse(response: String): JsonObject = buildJsonObject { put("answer", response) }

        override fun decodeResponse(json: JsonObject): String = json["answer"]?.jsonPrimitive?.contentOrNull ?: "ok"

        @Composable
        override fun Content(payload: String, state: StepUiState<String>, host: StepHost) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PrimaryButton("SALAH", onClick = { host.onResponse("salah") })
                PrimaryButton("BENAR", onClick = { host.onResponse(payload) })
            }
        }
    }

    private class SilentNavigator : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    private fun ComposeUiTest.awaitText(text: String, substring: Boolean = false) {
        waitUntil(timeoutMillis = 5_000) {
            onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun ComposeUiTest.click(text: String) {
        awaitText(text)
        onAllNodesWithText(text)[0].performClick()
    }

    /** 答错一题：选「SALAH」→「PERIKSA」→「MENGERTI」。 */
    private fun ComposeUiTest.answerWrong() {
        click("SALAH")
        click("PERIKSA")
        click("MENGERTI")
    }

    /** 答对一题（停在已检查状态）：选「BENAR」→「PERIKSA」。 */
    private fun ComposeUiTest.answerCorrect() {
        click("BENAR")
        click("PERIKSA")
    }

    private fun choiceStep(id: String, section: String) = Step(
        id = id,
        type = ShotChoice.type,
        payload = buildJsonObject { put("answer", "ok") },
        scoring = ScoringSpec("exact", buildJsonObject { put("answer", "ok") }),
        section = section,
    )

    private fun displayStep(id: String, section: String) =
        Step(id = id, type = ShotDisplay.type, section = section)

    @Test
    fun lessonRetry() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val clock = FakeClock()
            val platform = fakePlatform().copy(clock = clock)
            val base = mockRepositories(platform.clock)
            val unit = Node(
                id = "retry-progress-unit",
                type = "group",
                order = 1,
                title = LocalizedText.of(Langs.ID to "Di restoran", Langs.EN to "At the restaurant"),
            )
            val node = Node(
                id = "retry-progress-node",
                type = "lesson",
                parentId = unit.id,
                order = 0,
                title = LocalizedText.of(Langs.ID to "Memesan", Langs.EN to "Ordering"),
            )
            val tree = NodeTree(
                courseId = "hsk2",
                nodes = listOf(unit, node),
                states = mapOf(node.id to NodeState.Available),
            )
            // 首轮 5 步覆盖 5 个环节；生词 / 练习 / 小测各错一题 → 重做 3 步。
            val lesson = Lesson(
                id = "ls-retry-progress-shot",
                steps = listOf(
                    displayStep("d1", "dialogue"),
                    choiceStep("w1", "words"),
                    displayStep("g1", "grammar"),
                    choiceStep("p1", "practice"),
                    choiceStep("q1", "quiz"),
                ),
            )
            val repos = base.copy(courses = ShotCourseRepository(base.courses, lesson, tree))
            val runtime = LessonRuntime(
                catalog = StepCatalog(listOf(ShotDisplay, ShotChoice), emptyList(), emptyList()),
                scoring = ScoringEngine(builtInRules()),
                events = repos.learning,
                lookup = repos.dictionary,
                settings = repos.settings,
                platform = platform,
                pending = null,
            )
            setContent {
                PhoneFrame {
                    ETheme(
                        strings = Strings(Langs.ID, listOf(LessonStrings, DesignStrings, FallbackStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        LessonEntry(repos, runtime, MockResumeStore()).Content(
                            route = Route.LessonRoute(courseId = "hsk2", nodeId = node.id, lessonId = lesson.id),
                            nav = SilentNavigator(),
                        )
                    }
                }
            }

            // 首轮：课文（展示）→ 生词答错 → 语法（展示）→ 练习答错 → 小测答错。
            click("LANJUT")
            answerWrong()
            click("LANJUT")
            answerWrong()
            answerWrong()

            // 课末过渡屏 → 进入错题重做。
            awaitText("Kerjakan sekali lagi", substring = true)
            click("LANJUT")
            awaitText("Soal yang salah tadi")

            // 标签行仍是整课的 5 个环节：课文已过打勾，当前生词高亮，语法 / 练习 / 小测在未到。
            awaitText("✓ Teks")
            awaitText("Kosakata")
            awaitText("Tata bahasa")
            awaitText("Latihan")
            awaitText("Kuis")
            // 重做不计连对：连对 0，顶部没有「N BERUNTUN」标签。
            assertTrue(
                onAllNodesWithText("BERUNTUN", substring = true).fetchSemanticsNodes().isEmpty(),
                "错题重做不应显示连对标签",
            )

            onRoot().captureRoboImage("build/outputs/roborazzi/lesson_retry.png")

            // 再答对 3 道重做题：正常会话此时已有 3 连对，重做仍不能出现连对标签。
            repeat(2) {
                answerCorrect()
                click("LANJUT")
            }
            answerCorrect()
            awaitText("LANJUT")
            assertTrue(
                onAllNodesWithText("BERUNTUN", substring = true).fetchSemanticsNodes().isEmpty(),
                "重做答对 3 题后仍不应显示连对标签",
            )
        }
    }
}
