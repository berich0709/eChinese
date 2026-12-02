package com.echinese.feature.learn.lesson

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ComposeUiTest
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
import kotlin.test.assertTrue

/**
 * LP-02 截图：用真实的 LessonEntry + LessonFlow 走一节课，第一步故意答错，然后停在
 * - `lesson_retry_intro`：课末过渡屏（「订正（把刚才做错的再做一遍）」+ 本课错题数）；
 * - `lesson_retry_tag`：过渡屏继续后的错题小课，题目上方有「之前的错题」标签（Step.tag = retry）。
 *
 * 步骤用测试内的假插件，避免依赖 interactions 模块；界面文案用印尼语（正式语言）。
 */
@OptIn(ExperimentalTestApi::class)
class LessonRetryShotTest {
    private val strings = Strings(Langs.ID, listOf(LessonStrings, LessonDoneStrings, DesignStrings, FallbackStrings))

    /** 只有一个「选一个」按钮的作答插件：点按钮提交 [WrongChoice] 的固定错答。 */
    private object WrongChoice : StepPlugin<String, String> {
        override val type = "retry_shot_choice"
        override val answerable = true

        override fun decode(payload: JsonObject): String = payload["answer"]?.jsonPrimitive?.contentOrNull ?: "ok"

        override fun encodeResponse(response: String): JsonObject = buildJsonObject { put("answer", response) }

        override fun decodeResponse(json: JsonObject): String = json["answer"]?.jsonPrimitive?.contentOrNull ?: "ok"

        @Composable
        override fun Content(payload: String, state: StepUiState<String>, host: StepHost) {
            PrimaryButton("SALAH", onClick = { host.onResponse("salah") })
        }
    }

    private class SilentNavigator : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    /**
     * 进入只有一步的课时并故意答错，走完第一遍后调用 [test]（此时停在课末过渡屏）。
     * 等待用文本轮询，避免依赖帧数；每个等待都设置 5 秒上限。
     */
    private fun launch(test: ComposeUiTest.() -> Unit) {
        // Skiko 的缓存放到模块 build/ 下，避免依赖用户目录（沙箱里不可写）。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val clock = FakeClock()
            val platform = fakePlatform().copy(clock = clock)
            val lessonId = "ls-retry-shot"
            val playId = PlayIds.lesson(lessonId)
            val lesson = Lesson(
                id = playId,
                steps = listOf(
                    Step(
                        id = "retry-shot-step",
                        type = WrongChoice.type,
                        payload = buildJsonObject { put("answer", "ok") },
                        scoring = ScoringSpec("exact", buildJsonObject { put("answer", "ok") }),
                    ),
                ),
            )
            val repos = lessonRepositories(lesson, lessonOutline(lessonId = lessonId))
            val runtime = LessonRuntime(
                catalog = StepCatalog(listOf(WrongChoice), emptyList(), emptyList()),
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
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("SALAH").fetchSemanticsNodes().isNotEmpty() }
            onAllNodesWithText("SALAH")[0].performClick()
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("PERIKSA").fetchSemanticsNodes().isNotEmpty() }
            onAllNodesWithText("PERIKSA")[0].performClick()
            // 答错后主按钮是「MENGERTI」（ds.got_it），点它走完第一遍。
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("MENGERTI").fetchSemanticsNodes().isNotEmpty() }
            onAllNodesWithText("MENGERTI")[0].performClick()
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Kerjakan lagi soal", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            test()
            waitForIdle()
        }
    }

    @Test
    fun lessonRetryIntro() = launch {
        onRoot().captureRoboImage("build/outputs/roborazzi/lesson_retry_intro.png")
    }

    @Test
    fun lessonRetryTag() = launch {
        // 过渡屏的「继续」：进入错题小课。
        onAllNodesWithText("LANJUT")[0].performClick()
        waitUntil(timeoutMillis = 5_000) {
            onAllNodesWithText("Soal yang salah tadi").fetchSemanticsNodes().isNotEmpty()
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/lesson_retry_tag.png")
    }

    /** 重做（这次仍然答错）走完进入完成页：完成页没有「重做 N 道错题」卡。 */
    @Test
    fun lessonRetryDoneHasNoRetryCard() = launch {
        onAllNodesWithText("LANJUT")[0].performClick()
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("SALAH").fetchSemanticsNodes().isNotEmpty() }
        onAllNodesWithText("SALAH")[0].performClick()
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("PERIKSA").fetchSemanticsNodes().isNotEmpty() }
        onAllNodesWithText("PERIKSA")[0].performClick()
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("MENGERTI").fetchSemanticsNodes().isNotEmpty() }
        onAllNodesWithText("MENGERTI")[0].performClick()
        waitUntil(timeoutMillis = 5_000) {
            onAllNodesWithText(strings["lesson.done.today_here"].uppercase()).fetchSemanticsNodes().isNotEmpty()
        }

        assertTrue(
            onAllNodesWithText("Ulangi 1 soal yang salah").fetchSemanticsNodes().isEmpty(),
            "完成页不应再显示「重做 N 道错题」卡",
        )
    }
}
