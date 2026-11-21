package com.echinese.engine.lesson.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.DictionaryRepository
import com.echinese.core.data.mock.MockLearningRepository
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.Langs
import com.echinese.core.model.content.DictEntry
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.ScoringSpec
import com.echinese.core.model.content.Step
import com.echinese.core.model.content.StepPitfall
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeClock
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.lesson.LessonHost
import com.echinese.engine.lesson.LessonSession
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.builtInRules
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.kit.OptionCard
import com.echinese.engine.step.stem.TextOption
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test

/*
 * V-08 截图：课时页的环节标签行、「环节 k / n」、来源标签和答错反馈里的印尼学员常错。
 * 这些是引擎页的骨架，所以截图用假的展示 / 单选插件，只验证顶部与反馈条。
 */

private data class V08Payload(val options: List<JsonObject>)

/** 展示类步骤：课文、语法等不判分的步骤。 */
private object V08Display : StepPlugin<Unit, Unit> {
    override val type = "v08_display"
    override val answerable = false

    override fun decode(payload: JsonObject) = Unit
    override fun encodeResponse(response: Unit) = JsonObject(emptyMap())
    override fun decodeResponse(json: JsonObject) = Unit

    @Composable
    override fun Content(payload: Unit, state: StepUiState<Unit>, host: StepHost) = Unit
}

/** 生词环节第一步的示意卡（真实实现是 interactions:cards 的 word_card，本模块只测引擎骨架）。 */
private object V08WordCard : StepPlugin<Unit, Unit> {
    override val type = "v08_word_card"
    override val answerable = false

    override fun decode(payload: JsonObject) = Unit
    override fun encodeResponse(response: Unit) = JsonObject(emptyMap())
    override fun decodeResponse(json: JsonObject) = Unit

    @Composable
    override fun Content(payload: Unit, state: StepUiState<Unit>, host: StepHost) {
        val t = LocalTokens.current
        ECard(
            Modifier.fillMaxWidth(),
            radius = t.radii.card,
            padding = PaddingValues(t.spacing.xl),
        ) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                EText("菜单", style = TextStyles.HanziXL, color = t.colors.ink)
                EText("càidān", style = TextStyles.Pinyin, color = t.colors.brandInk)
                EText("menu", style = TextStyles.Title, color = t.colors.ink2)
                Spacer(Modifier.height(t.spacing.md))
                ECard(
                    Modifier.fillMaxWidth(),
                    radius = t.radii.lg,
                    background = t.colors.bg,
                    padding = PaddingValues(t.spacing.md),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                        EText("请给我们菜单。", style = TextStyles.Title, color = t.colors.ink)
                        EText("Tolong beri kami menu.", style = TextStyles.Small, color = t.colors.muted)
                    }
                }
            }
        }
    }
}

/** 作答类步骤：只画选项，判分与反馈由引擎负责。 */
private object V08Choice : StepPlugin<V08Payload, String> {
    override val type = "v08_choice"
    override val answerable = true

    override fun decode(payload: JsonObject): V08Payload {
        val options = (payload["options"] as? JsonArray)?.map { it.jsonObject }
            ?: throw PayloadException("missing options")
        return V08Payload(options)
    }

    override fun encodeResponse(response: String) = JsonObject(mapOf("answer" to JsonPrimitive(response)))
    override fun decodeResponse(json: JsonObject) = (json["answer"] as JsonPrimitive).content

    @Composable
    override fun Content(payload: V08Payload, state: StepUiState<String>, host: StepHost) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            payload.options.forEach { option ->
                OptionCard(visual = OptionVisual.Normal, modifier = Modifier.fillMaxWidth(), onClick = {}) {
                    Box(
                        Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        TextOption.Render(option, OptionVisual.Normal, host)
                    }
                }
            }
        }
    }
}

private object V08Dictionary : DictionaryRepository {
    override suspend fun lookup(char: String): DictEntry? = null
}

@OptIn(ExperimentalTestApi::class)
class LessonSectionsShotTest {
    private val catalog = StepCatalog(
        steps = listOf(V08Display, V08WordCard, V08Choice),
        stems = emptyList(),
        options = listOf(TextOption),
    )

    private val options = buildJsonObject {
        fun option(id: String, text: String, pinyin: String) = buildJsonObject {
            put("id", id)
            put("render", "text")
            put("text", text)
            put("pinyin", pinyin)
        }
        put(
            "options",
            JsonArray(
                listOf(
                    option("米饭", "米饭", "mǐfàn"),
                    option("菜单", "菜单", "càidān"),
                    option("服务员", "服务员", "fúwùyuán"),
                    option("茶", "茶", "chá"),
                ),
            ),
        )
    }

    private fun displayStep(id: String, section: String) =
        Step(id = id, type = V08Display.type, section = section)

    private fun wordStep(id: String, section: String) =
        Step(id = id, type = V08WordCard.type, kind = "word", section = section)

    private fun choiceStep(
        id: String,
        section: String,
        tag: String? = null,
        explanation: LocalizedText? = null,
        pitfalls: List<StepPitfall> = emptyList(),
    ) = Step(
        id = id,
        type = V08Choice.type,
        payload = options,
        scoring = ScoringSpec("exact", buildJsonObject { put("answer", "菜单") }),
        kind = "reading",
        instruction = LocalizedText.of("id" to "Pilih arti kata yang benar"),
        explanation = explanation,
        tag = tag,
        section = section,
        pitfalls = pitfalls,
    )

    private fun session(lesson: Lesson) = LessonSession(
        lesson = lesson,
        catalog = catalog,
        scoring = ScoringEngine(builtInRules()),
        learning = MockLearningRepository(),
        clock = FakeClock(),
        scope = CoroutineScope(Dispatchers.Unconfined),
    )

    private fun host(session: LessonSession) = LessonHost(
        session = session,
        catalog = catalog,
        dictionary = V08Dictionary,
        explainLang = Langs.ID,
        motion = MotionLevel.Off,
        audio = FakeAudioPlayer(),
        recorder = FakeRecorder(),
        pinyinDisplay = "all",
    )

    private fun capture(name: String, session: LessonSession, before: ComposeUiTest.() -> Unit = {}) {
        System.setProperty("skiko.data.path", "build/skiko")
        val host = host(session)
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        strings = Strings("id", listOf(LessonStrings, DesignStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        LessonScreen(session, catalog, host, onClose = {}, onFinished = {})
                    }
                }
            }
            before()
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun sectionChips() {
        val session = session(
            Lesson(
                id = "v2:lesson:L-3-04:all",
                steps = listOf(
                    displayStep("d1", "dialogue"),
                    wordStep("w1", "words"),
                    wordStep("w2", "words"),
                    displayStep("g1", "grammar"),
                    displayStep("p1", "practice"),
                    displayStep("q1", "quiz"),
                ),
            ),
        )
        // 生词环节第一步：显示「Bagian 2 / 5 · Kosakata」，课文打勾变淡，生词高亮。
        session.next()
        capture("lesson_section_chips", session) {
            onNodeWithText("Bagian 2 / 5 · Kosakata").assertExists()
            onNodeWithText("✓ Teks").assertExists()
            onNodeWithText("Kosakata").assertExists()
        }
    }

    @Test
    fun tagRetry() {
        val session = session(
            Lesson(
                id = "v2:lesson:L-3-04:all",
                steps = listOf(choiceStep("r1", "words", tag = "retry")),
            ),
        )
        capture("lesson_tag_retry", session) {
            onNodeWithText("Soal yang salah tadi").assertExists()
        }
    }

    @Test
    fun feedbackPitfall() {
        val session = session(
            Lesson(
                id = "v2:lesson:L-3-04:all",
                steps = listOf(
                    choiceStep(
                        id = "g1",
                        section = "grammar",
                        explanation = LocalizedText.of("id" to "数字后面要加量词：一杯茶。"),
                        pitfalls = listOf(
                            StepPitfall(
                                wrong = "我要一茶。",
                                right = "我要一杯茶。",
                                note = LocalizedText.of("id" to "Lupa kata penggolong"),
                            ),
                        ),
                    ),
                ),
            ),
        )
        capture("lesson_feedback_pitfall", session) {
            session.onResponse("米饭")
            session.check()
            onNodeWithText("Kesalahan umum pelajar Indonesia", substring = true).assertExists()
            onNodeWithText("✗ 我要一茶。").assertExists()
            onNodeWithText("✓ 我要一杯茶。").assertExists()
        }
    }
}
