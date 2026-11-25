package com.echinese.feature.learn.lesson

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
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
import kotlinx.coroutines.awaitCancellation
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
 * M-24 截图：lesson_completing_last_question —— completeNode 一直不返回时，完成写入期间仍显示最后一题
 * （而不是整屏背景色）。用真实的 LessonEntry + LessonFlow 走完只有一步的课。
 */
@OptIn(ExperimentalTestApi::class)
class LessonCompletingShotTest {
    /** 课时与课程树固定，completeNode 永远挂起，用来停在 Completing 阶段截图。 */
    private class NeverCompletingCourses(
        private val base: CourseRepository,
        private val lesson: Lesson,
        private val tree: NodeTree,
    ) : CourseRepository by base {
        override suspend fun lesson(lessonId: String): Lesson = lesson
        override fun tree(courseId: String): Flow<NodeTree> = MutableStateFlow(tree)
        override suspend fun completeNode(courseId: String, nodeId: String, stars: Int) {
            awaitCancellation()
        }
    }

    private object CompletingChoice : StepPlugin<String, String> {
        override val type = "completing_choice"
        override val answerable = true

        override fun decode(payload: JsonObject): String = payload["answer"]?.jsonPrimitive?.contentOrNull ?: "ok"

        override fun encodeResponse(response: String): JsonObject = buildJsonObject { put("answer", response) }

        override fun decodeResponse(json: JsonObject): String = json["answer"]?.jsonPrimitive?.contentOrNull ?: "ok"

        @Composable
        override fun Content(payload: String, state: StepUiState<String>, host: StepHost) {
            PrimaryButton("OK", onClick = { host.onResponse(payload) })
        }
    }

    private class SilentNavigator : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    @Test
    fun completingStillShowsLastQuestion() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val platform = fakePlatform()
            val base = mockRepositories(platform.clock)
            val unit = Node(
                id = "completing-unit",
                type = "group",
                order = 1,
                title = LocalizedText.of(Langs.ID to "Di restoran", Langs.EN to "At the restaurant"),
            )
            val node = Node(
                id = "completing-node",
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
            val lesson = Lesson(
                id = "ls-completing-shot",
                steps = listOf(
                    Step(
                        id = "completing-step",
                        type = CompletingChoice.type,
                        payload = buildJsonObject { put("answer", "ok") },
                        scoring = ScoringSpec("exact", buildJsonObject { put("answer", "ok") }),
                    ),
                ),
            )
            val repos = base.copy(courses = NeverCompletingCourses(base.courses, lesson, tree))
            val runtime = LessonRuntime(
                catalog = StepCatalog(listOf(CompletingChoice), emptyList(), emptyList()),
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
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("OK").fetchSemanticsNodes().isNotEmpty() }
            onAllNodesWithText("OK")[0].performClick()
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("PERIKSA").fetchSemanticsNodes().isNotEmpty() }
            onAllNodesWithText("PERIKSA")[0].performClick()
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("LANJUT").fetchSemanticsNodes().isNotEmpty() }
            onAllNodesWithText("LANJUT")[0].performClick()
            waitForIdle()
            // completeNode 永远不返回：页面应停在最后一题的快照上，题面的「OK」仍在。
            assertTrue(onAllNodesWithText("OK").fetchSemanticsNodes().isNotEmpty())
            onRoot().captureRoboImage("build/outputs/roborazzi/lesson_completing_last_question.png")
        }
    }
}
