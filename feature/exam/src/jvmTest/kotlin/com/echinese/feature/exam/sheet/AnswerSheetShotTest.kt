package com.echinese.feature.exam.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.data.mock.MockLearningRepository
import com.echinese.core.data.mock.SAMPLE_PAPER_ID
import com.echinese.core.data.mock.samplePaper
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.Langs
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.ext.Position
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.Recorder
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.engine.exam.api.ExamSession
import com.echinese.engine.exam.runtime.ExamRuntime
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.builtInRules
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.kit.OptionCard
import com.echinese.feature.exam.ExamStrings
import com.echinese.feature.exam.run.ExamRunScreen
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

/** 截图用的单选插件：外观与 interactions:objective 的 SingleChoice 一致，避免测试依赖其他模块。 */
private object ShotChoice : StepPlugin<JsonObject, String> {
    override val type = "single_choice"
    override val answerable = true

    override fun decode(payload: JsonObject): JsonObject = payload

    override fun encodeResponse(response: String): JsonObject =
        JsonObject(mapOf("answer" to JsonPrimitive(response)))

    override fun decodeResponse(json: JsonObject): String =
        json["answer"]?.jsonPrimitive?.content.orEmpty()

    @Composable
    override fun Content(payload: JsonObject, state: StepUiState<String>, host: StepHost) {
        val options = (payload["options"] as? JsonArray).orEmpty()
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            options.forEach { element ->
                val option = element.jsonObject
                val id = option["id"]?.jsonPrimitive?.content.orEmpty()
                val visual = if (id == state.response) OptionVisual.Selected else OptionVisual.Normal
                OptionCard(visual = visual, onClick = { host.onResponse(id) }) {
                    EText(id, Modifier.padding(horizontal = 14.dp, vertical = 12.dp), style = TextStyles.Body)
                }
            }
        }
    }
}

/**
 * K-05 截图 answer_sheet：示例试卷第 1 题已答、第 2 题标记且为当前题。
 * 面板盖在考试作答页上，与真实打开方式一致。
 */
@OptIn(ExperimentalTestApi::class)
class AnswerSheetShotTest {
    private class Harness(
        val session: ExamSession,
        val catalog: StepCatalog,
        val audio: AudioPlayer,
        val recorder: Recorder,
    )

    /** 示例试卷只有 5 题；按原型的三分部 45 / 45 / 10 补齐题号，保留原题内容和 id 规律。 */
    private fun expand(base: Paper): Paper {
        val counts = listOf(45, 45, 10)
        var next = 1
        return base.copy(
            sections = base.sections.mapIndexed { sectionIndex, section ->
                val template = section.groups.first().items
                val count = counts.getOrElse(sectionIndex) { template.size }
                val items = List(count) { template[it % template.size].copy(id = "pq${next++}") }
                section.copy(groups = listOf(section.groups.first().copy(id = "g$sectionIndex", items = items)))
            },
        )
    }

    private fun newSession(): Harness {
        val platform = fakePlatform()
        val paper = samplePaper(SAMPLE_PAPER_ID)
        val catalog = StepCatalog(listOf(ShotChoice), emptyList(), emptyList())
        val runtime = ExamRuntime(catalog, ScoringEngine(builtInRules()), MockLearningRepository(), platform)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val session = runtime.open(expand(paper), practice = false, scope = scope)
        session.onResponse("pq1", "B")
        session.toggleFlag("pq2")
        session.go(Position(0, 0, 1))
        return Harness(session, catalog, platform.audio, platform.recorder)
    }

    @Test
    fun answerSheet() {
        val harness = newSession()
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
                            AnswerSheet(session = harness.session, onDismiss = {})
                        }
                    }
                }
            }
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/answer_sheet.png")
        }
    }
}
