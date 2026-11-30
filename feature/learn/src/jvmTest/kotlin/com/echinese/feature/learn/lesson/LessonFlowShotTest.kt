package com.echinese.feature.learn.lesson

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.mock.MockResumeStore
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.Langs
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.play.Step
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.course.PlayIds
import com.echinese.core.platform.fake.FakeClock
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.engine.lesson.LessonRuntime
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.lesson.ui.done.LessonDoneStrings
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.builtInRules
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.fallback.FallbackStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test

/**
 * L-06 截图：lesson_flow_done —— 用真实的 LessonEntry + LessonFlow 走完只有一步的课，
 * 等完成页数据取好后再截完成页。步骤用一个测试内假插件，避免依赖 interactions 模块。
 */
@OptIn(ExperimentalTestApi::class)
class LessonFlowShotTest {
    private object FakeChoice : StepPlugin<String, String> {
        override val type = "shot_choice"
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
    fun lessonFlowDone() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val clock = FakeClock()
            val platform = fakePlatform().copy(clock = clock)
            val lessonId = "ls-flow-shot"
            val playId = PlayIds.lesson(lessonId)
            val lesson = Lesson(
                id = playId,
                steps = listOf(
                    Step(
                        id = "shot-step",
                        type = FakeChoice.type,
                        payload = buildJsonObject { put("answer", "ok") },
                        scoring = ScoringSpec("exact", buildJsonObject { put("answer", "ok") }),
                    ),
                ),
            )
            val study = FakeLessonStudy(
                progress = listOf(lessonProgressDone(lessonId)),
                summaries = DailySummaries(streakDays = 12),
            )
            val repos = lessonRepositories(lesson, lessonOutline(lessonId = lessonId), study)
            val strings = Strings(Langs.ID, listOf(LessonStrings, LessonDoneStrings, DesignStrings, FallbackStrings))
            val runtime = LessonRuntime(
                catalog = StepCatalog(listOf(FakeChoice), emptyList(), emptyList()),
                scoring = ScoringEngine(builtInRules()),
                events = repos.events,
                lookup = repos.lookup,
                settings = repos.settings,
                platform = platform,
                pending = null,
            )
            setContent {
                PhoneFrame {
                    ETheme(
                        strings = strings,
                        motion = MotionLevel.Off,
                    ) {
                        LessonEntry(repos, runtime, MockResumeStore(), clock).Content(
                            route = Route.LessonRoute(courseId = "hsk2", nodeId = PlayIds.NODE, lessonId = playId),
                            nav = SilentNavigator(),
                        )
                    }
                }
            }
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("OK").fetchSemanticsNodes().isNotEmpty() }
            onAllNodesWithText("OK")[0].performClick()
            waitForIdle()
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("PERIKSA").fetchSemanticsNodes().isNotEmpty() }
            onAllNodesWithText("PERIKSA")[0].performClick()
            waitForIdle()
            clock.now += 252_000
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("LANJUT").fetchSemanticsNodes().isNotEmpty() }
            onAllNodesWithText("LANJUT")[0].performClick()
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText(strings["lesson.done.today_here"].uppercase()).fetchSemanticsNodes().isNotEmpty()
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/lesson_flow_done.png")
        }
    }
}
