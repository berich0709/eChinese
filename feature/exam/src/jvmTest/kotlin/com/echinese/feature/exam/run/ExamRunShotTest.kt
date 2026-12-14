package com.echinese.feature.exam.run

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.data.mock.SAMPLE_PAPER_ID
import com.echinese.core.data.mock.samplePaper as protocolSamplePaper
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
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.Paper
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.Recorder
import com.echinese.core.platform.fake.FakeClock
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.engine.exam.api.ExamSession
import com.echinese.engine.exam.runtime.ExamRuntime
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.builtInRules
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.kit.LocalOptionStyle
import com.echinese.engine.step.kit.OptionCard
import com.echinese.engine.step.kit.OptionStyle
import com.echinese.engine.step.stem.TextOption
import com.echinese.feature.exam.ExamStrings
import com.echinese.feature.exam.RecordingEvents
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/** 截图用的单选插件：外观与 interactions:objective 的 SingleChoice 一致，避免测试依赖其他模块。 */
private data class ShotChoicePayload(val options: List<JsonObject>)

private class ShotChoice : StepPlugin<ShotChoicePayload, String> {
    /** 最近一次渲染时宿主给的讲解语言：验证考试页把 LocalExplainLang 传给插件。 */
    var lastExplainLang: LangCode? = null

    override val type = "single_choice"
    override val answerable = true

    override fun decode(payload: JsonObject): ShotChoicePayload {
        val options = (payload["options"] as? JsonArray)?.map { it.jsonObject }
            ?: throw PayloadException("missing options")
        return ShotChoicePayload(options)
    }

    override fun encodeResponse(response: String) =
        JsonObject(mapOf("answer" to JsonPrimitive(response)))

    override fun decodeResponse(json: JsonObject): String =
        json["answer"]?.jsonPrimitive?.content.orEmpty()

    @Composable
    override fun Content(payload: ShotChoicePayload, state: StepUiState<String>, host: StepHost) {
        lastExplainLang = host.explainLang
        fun visualOf(id: String): OptionVisual =
            if (id == state.response) OptionVisual.Selected else OptionVisual.Normal
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            payload.options.forEachIndexed { index, option ->
                val id = option["id"]?.jsonPrimitive?.content.orEmpty()
                val visual = visualOf(id)
                OptionCard(visual = visual, onClick = { host.onResponse(id) }) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OptionLetter(index, selected = visual == OptionVisual.Selected)
                        Spacer(Modifier.width(14.dp))
                        TextOption.Render(option, visual, host)
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionLetter(index: Int, selected: Boolean) {
    val c = LocalTokens.current.colors
    val exam = LocalOptionStyle.current == OptionStyle.Exam
    val background = when {
        exam && selected -> c.exam
        exam -> c.card
        else -> c.bg
    }
    val ring = if (exam && !selected) Modifier.border(1.5.dp, c.line, CircleShape) else Modifier
    Box(
        Modifier.size(30.dp).background(background, CircleShape).then(ring),
        contentAlignment = Alignment.Center,
    ) {
        EText(
            text = ('A' + index).toString(),
            style = TextStyles.Small,
            color = if (exam && selected) c.onBrand else if (exam) c.exam else c.muted,
        )
    }
}

/**
 * K-04 截图：
 * - exam_run：听力分部第一题，已选 B；
 * - exam_run_last_minute：同一屏剩余 0:45，计时胶囊变红。
 */
@OptIn(ExperimentalTestApi::class)
class ExamRunShotTest {
    private fun samplePaper(): Paper = protocolSamplePaper(SAMPLE_PAPER_ID).let { paper ->
        // Mock 试卷的第一题没有指令；补上参考图里的题目说明，让题干 + 插件区域完整呈现。
        paper.copy(
            sections = paper.sections.mapIndexed { sectionIndex, section ->
                if (sectionIndex != 0) {
                    section
                } else {
                    section.copy(
                        groups = section.groups.map { group ->
                            if (group.id != "g1") {
                                group
                            } else {
                                group.copy(
                                    items = group.items.map { item ->
                                        if (item.id == "pq1") {
                                            item.copy(
                                                instruction = LocalizedText.of(
                                                    Langs.ID to "Pilih jawaban yang sesuai dengan rekaman.",
                                                    Langs.EN to "Choose the answer that matches the recording.",
                                                    Langs.ZH to "选择与录音相符的答案。",
                                                ),
                                            )
                                        } else {
                                            item
                                        }
                                    },
                                )
                            }
                        },
                    )
                }
            },
        )
    }

    private class ShotSession(
        val session: ExamSession,
        val catalog: StepCatalog,
        val audio: AudioPlayer,
        val recorder: Recorder,
        val choice: ShotChoice,
        val clock: FakeClock,
    )

    private fun newSession(): ShotSession {
        val platform = fakePlatform()
        val choice = ShotChoice()
        val catalog = StepCatalog(listOf(choice), emptyList(), emptyList())
        val runtime = ExamRuntime(catalog, ScoringEngine(builtInRules()), RecordingEvents(), platform)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val session = runtime.open(samplePaper(), practice = false, scope = scope)
        session.onResponse("pq1", "B")
        return ShotSession(session, catalog, platform.audio, platform.recorder, choice, platform.clock as FakeClock)
    }

    private fun shot(name: String, harness: ShotSession) {
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        tokens = Skins.byId("jade"),
                        strings = Strings(Langs.ID, listOf(ExamStrings, DesignStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        ExamRunScreen(
                            session = harness.session,
                            catalog = harness.catalog,
                            audio = harness.audio,
                            recorder = harness.recorder,
                            onClose = {},
                            onOpenSheet = {},
                            onFinished = {},
                        )
                    }
                }
            }
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    /** 考试页上盖一层确认面板，和宿主的真实叠放方式一致。 */
    private fun shotWithConfirm(name: String, harness: ShotSession, spec: ConfirmSpec) {
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        tokens = Skins.byId("jade"),
                        strings = Strings(Langs.ID, listOf(ExamStrings, DesignStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            ExamRunScreen(
                                session = harness.session,
                                catalog = harness.catalog,
                                audio = harness.audio,
                                recorder = harness.recorder,
                                onClose = {},
                                onOpenSheet = {},
                                onFinished = {},
                            )
                            ExamConfirmSheet(spec = spec, onDismiss = {}, onConfirm = {})
                        }
                    }
                }
            }
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun examRun() = shot("exam_run", newSession())

    /**
     * B-8：界面英文、讲解印尼语时，插件从 [StepHost] 拿到的 explainLang 必须来自
     * [LocalExplainLang]，而不是界面语言。
     */
    @Test
    fun examRunHostUsesExplainLangFromTheme() {
        val harness = newSession()
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        tokens = Skins.byId("jade"),
                        strings = Strings(Langs.EN, listOf(ExamStrings, DesignStrings)),
                        motion = MotionLevel.Off,
                        explainLang = Langs.ID,
                    ) {
                        ExamRunScreen(
                            session = harness.session,
                            catalog = harness.catalog,
                            audio = harness.audio,
                            recorder = harness.recorder,
                            onClose = {},
                            onOpenSheet = {},
                            onFinished = {},
                        )
                    }
                }
            }
            waitForIdle()
        }
        assertEquals(Langs.ID, harness.choice.lastExplainLang)
    }

    /** 第二分部（阅读）第一题：正文显示「第 2 部分」，标题里的级别不重复。 */
    @Test
    fun examRunPart2() {
        val harness = newSession()
        harness.session.submitSection()
        shot("exam_run_part2", harness)
    }

    @Test
    fun examRunLastMinute() {
        val harness = newSession()
        harness.clock.now += 1_755_000
        harness.session.tick()
        shot("exam_run_last_minute", harness)
    }

    @Test
    fun examExitConfirm() {
        shotWithConfirm("exam_exit_confirm", newSession(), exitConfirmation(practice = false))
    }

    @Test
    fun examSubmitConfirm() {
        val harness = newSession()
        val spec = submitConfirmation(
            paper = harness.session.paper,
            answered = harness.session.state.value.responses.keys,
        )
        shotWithConfirm("exam_submit_confirm", harness, spec)
    }
}
