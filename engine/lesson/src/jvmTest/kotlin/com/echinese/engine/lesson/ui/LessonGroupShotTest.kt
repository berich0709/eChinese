package com.echinese.engine.lesson.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.DictionaryRepository
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.DictEntry
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.play.StemBlock
import com.echinese.core.model.play.Step
import com.echinese.core.model.play.StepGroup
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeClock
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.lesson.LessonHost
import com.echinese.engine.lesson.LessonSession
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.lesson.RecordingEvents
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.builtInRules
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.kit.OptionCard
import com.echinese.engine.step.stem.TextOption
import com.echinese.engine.step.stem.passage.PassageStem
import com.echinese.engine.step.stem.passage.PassageStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test

/** 截图用的假单选插件：只负责选项区，判分和反馈由引擎负责。 */
private data class GroupShotPayload(val options: List<JsonObject>)

private object GroupShotChoice : StepPlugin<GroupShotPayload, String> {
    override val type = "xlg_cc4_choice"
    override val answerable = true

    override fun decode(payload: JsonObject): GroupShotPayload {
        val options = (payload["options"] as? JsonArray)?.map { it.jsonObject }
            ?: throw PayloadException("missing options")
        return GroupShotPayload(options)
    }

    override fun encodeResponse(response: String) = JsonObject(mapOf("answer" to JsonPrimitive(response)))
    override fun decodeResponse(json: JsonObject) = (json["answer"] as JsonPrimitive).content

    @Composable
    override fun Content(payload: GroupShotPayload, state: StepUiState<String>, host: StepHost) {
        val expected = ((state.result as? ScoreResult.Graded)?.detail?.get("expected") as? JsonPrimitive)?.content
        val showResult = state.phase != StepPhase.Answering && host.mode != StepMode.Exam
        fun visualOf(id: String): OptionVisual = when {
            !showResult -> if (id == state.response) OptionVisual.Selected else OptionVisual.Normal
            id == expected -> OptionVisual.Right
            id == state.response -> OptionVisual.Wrong
            else -> OptionVisual.Disabled
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            payload.options.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { option ->
                        val id = option["id"]?.jsonPrimitive?.content.orEmpty()
                        OptionCard(
                            visual = visualOf(id),
                            modifier = Modifier.weight(1f),
                            onClick = { if (state.phase == StepPhase.Answering) host.onResponse(id) },
                        ) {
                            Box(
                                Modifier.fillMaxWidth().padding(vertical = 18.dp, horizontal = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                TextOption.Render(option, visualOf(id), host)
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

private object GroupShotDictionary : DictionaryRepository {
    override suspend fun lookup(char: String): DictEntry? = null
}

/**
 * XLG-CC-4 截图：题组共享材料固定在上方（题组第 1 题、第 2 题共享区不变、折叠态）。
 * 共享材料是一篇短文（passage），两个小题只换下方的题干和选项。
 */
@OptIn(ExperimentalTestApi::class)
class LessonGroupShotTest {
    private val expected = "一杯茶"

    private fun option(id: String, pinyin: String) = buildJsonObject {
        put("id", id)
        put("render", "text")
        put("text", id)
        put("pinyin", pinyin)
    }

    private val payload = buildJsonObject {
        put(
            "options",
            JsonArray(
                listOf(
                    option("一碗面条", "yì wǎn miàntiáo"),
                    option("一杯茶", "yì bēi chá"),
                    option("一杯咖啡", "yì bēi kāfēi"),
                    option("米饭", "mǐfàn"),
                ),
            ),
        )
    }

    private val sharedPassage = StemBlock(
        type = "passage",
        data = Json.parseToJsonElement(
            """
            {
              "sentences": [
                {
                  "chars": [
                    { "c": "今", "pinyin": "jīn" }, { "c": "天", "pinyin": "tiān" },
                    { "c": "是", "pinyin": "shì" }, { "c": "星", "pinyin": "xīng" },
                    { "c": "期", "pinyin": "qī" }, { "c": "六", "pinyin": "liù" }, { "c": "。" }
                  ]
                },
                {
                  "chars": [
                    { "c": "小", "pinyin": "xiǎo" }, { "c": "明", "pinyin": "míng" },
                    { "c": "和", "pinyin": "hé" }, { "c": "妈", "pinyin": "mā" },
                    { "c": "妈", "pinyin": "ma" }, { "c": "去", "pinyin": "qù" },
                    { "c": "饭", "pinyin": "fàn" }, { "c": "馆", "pinyin": "guǎn" },
                    { "c": "吃", "pinyin": "chī" }, { "c": "饭", "pinyin": "fàn" }, { "c": "。" }
                  ]
                }
              ]
            }
            """.trimIndent(),
        ).jsonObject,
    )

    private fun groupStep(id: String, index: Int) = Step(
        id = id,
        type = GroupShotChoice.type,
        payload = payload,
        scoring = ScoringSpec("exact", buildJsonObject { put("answer", expected) }),
        kind = "reading",
        instruction = LocalizedText.of("id" to "Pilih jawaban yang benar"),
        group = StepGroup(id = "gr_xlg_cc4", shared = listOf(sharedPassage), index = index, count = 2),
    )

    private val catalog = StepCatalog(listOf(GroupShotChoice), listOf(PassageStem), listOf(TextOption))

    private fun session() = LessonSession(
        lesson = Lesson(
            id = "ls-xlg-cc4-shot",
            steps = listOf(groupStep("q1", index = 0), groupStep("q2", index = 1)),
        ),
        catalog = catalog,
        scoring = ScoringEngine(builtInRules()),
        learning = RecordingEvents(),
        clock = FakeClock(),
        scope = CoroutineScope(Dispatchers.Unconfined),
    )

    private fun host(session: LessonSession) = LessonHost(
        session = session,
        catalog = catalog,
        dictionary = GroupShotDictionary,
        explainLang = "id",
        motion = MotionLevel.Off,
        audio = FakeAudioPlayer(),
        recorder = FakeRecorder(),
        pinyinDisplay = "all",
    )

    private fun capture(name: String, session: LessonSession, act: ComposeUiTest.() -> Unit = {}) {
        System.setProperty("skiko.data.path", "build/skiko")
        val host = host(session)
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        strings = Strings("id", listOf(LessonStrings, PassageStrings, DesignStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        LessonScreen(session, catalog, host, onClose = {}, onFinished = {})
                    }
                }
            }
            waitForIdle()
            act()
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun groupQ1() {
        capture("lesson_group_q1", session())
    }

    @Test
    fun groupQ2() {
        val session = session()
        capture("lesson_group_q2", session) {
            session.onResponse(expected)
            session.check()
            session.next()
        }
    }

    @Test
    fun groupCollapsed() {
        capture("lesson_group_collapsed", session()) {
            onNodeWithTag(GroupSharedTags.Header).performClick()
        }
    }
}
