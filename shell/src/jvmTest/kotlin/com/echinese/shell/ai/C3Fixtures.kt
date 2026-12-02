package com.echinese.shell.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.DictionaryRepository
import com.echinese.core.data.api.LearningEvents
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.play.DictEntry
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.play.Step
import com.echinese.engine.lesson.LessonHost
import com.echinese.engine.lesson.LessonSession
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.builtInRules
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.stem.AudioStem
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeClock
import com.echinese.core.platform.fake.FakeRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/*
 * C-3 截图用的最小课时：一道单选，答错后反馈条里出现标准讲解 + AI 三栏。
 * shell 是组装层，不能依赖 interactions 的具体插件，所以这里用一个和 S-03 同语义的测试插件。
 */

internal const val C3_WRONG_ANSWER = "米饭"
internal const val C3_RIGHT_ANSWER = "菜单"

/** 截图用的选项数据。 */
private data class C3Option(val id: String, val text: String, val pinyin: String)

private data class C3Payload(val options: List<C3Option>)

private val C3Explanation = LocalizedText.of(
    "id" to "「妈妈要了一杯茶」 — Ibu memesan secangkir teh.",
    "en" to "「妈妈要了一杯茶」 — Mom ordered a cup of tea.",
    "zh" to "「妈妈要了一杯茶」——妈妈点了一杯茶。",
)

private val C3Instruction = LocalizedText.of(
    "id" to "Pilih kata yang Anda dengar",
    "en" to "Choose the word you hear",
    "zh" to "选出你听到的词",
)

private fun c3Options(): JsonArray = JsonArray(
    listOf(
        option(C3_WRONG_ANSWER),
        option(C3_RIGHT_ANSWER),
        option("服务员"),
        option("茶"),
    ),
)

private fun option(id: String): JsonObject = buildJsonObject {
    put("id", id)
    put("text", id)
    put("pinyin", when (id) {
        "米饭" -> "mǐfàn"
        "菜单" -> "càidān"
        "服务员" -> "fúwùyuán"
        else -> "chá"
    })
}

private fun c3PayloadJson(): JsonObject = buildJsonObject { put("options", c3Options()) }

/** 与 single_choice 同语义：encode {answer:id}，answerText 把 id 换成选项文字。 */
private object C3Choice : StepPlugin<C3Payload, String> {
    override val type = "c3_shot_choice"
    override val answerable = true

    override fun decode(payload: JsonObject): C3Payload {
        val rows = payload["options"] as? JsonArray ?: throw PayloadException("missing options")
        val options = rows.mapNotNull { element ->
            val row = element as? JsonObject ?: return@mapNotNull null
            val id = (row["id"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            C3Option(
                id = id,
                text = (row["text"] as? JsonPrimitive)?.contentOrNull ?: id,
                pinyin = (row["pinyin"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            )
        }
        return C3Payload(options)
    }

    override fun encodeResponse(response: String): JsonObject = buildJsonObject { put("answer", response) }

    override fun decodeResponse(json: JsonObject): String = json["answer"]?.jsonPrimitive?.content.orEmpty()

    override fun answerText(payload: C3Payload, expected: JsonElement): String? =
        (expected as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
            ?.let { id -> payload.options.firstOrNull { it.id == id }?.text }

    @Composable
    override fun Content(payload: C3Payload, state: StepUiState<String>, host: StepHost) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            payload.options.forEach { option ->
                ECard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { if (state.phase == StepPhase.Answering) host.onResponse(option.id) },
                ) {
                    EText(option.text, style = TextStyles.Title)
                }
            }
        }
    }
}

private object C3NoEvents : LearningEvents {
    override suspend fun record(event: LearningEvent) = Unit
}

private object C3EmptyDictionary : DictionaryRepository {
    override suspend fun lookup(char: String): DictEntry? = null
}

/** 截图用的课时 fixture：一个步骤、一个宿主。 */
internal class C3LessonFixture {
    val catalog: StepCatalog = StepCatalog(listOf(C3Choice), listOf(AudioStem), emptyList())

    private val step = Step(
        id = "st-c3",
        type = C3Choice.type,
        payload = c3PayloadJson(),
        scoring = ScoringSpec("exact", buildJsonObject { put("answer", C3_RIGHT_ANSWER) }),
        kind = "listening",
        instruction = C3Instruction,
        explanation = C3Explanation,
        skippable = "listening",
    )

    val session: LessonSession = LessonSession(
        lesson = Lesson("ls-c3", title = LocalizedText.of("id" to "点菜"), steps = listOf(step)),
        catalog = catalog,
        scoring = ScoringEngine(builtInRules()),
        learning = C3NoEvents,
        clock = FakeClock(),
        scope = CoroutineScope(Dispatchers.Unconfined),
    )

    val host: LessonHost = LessonHost(
        session = session,
        catalog = catalog,
        dictionary = C3EmptyDictionary,
        explainLang = "id",
        motion = MotionLevel.Off,
        audio = FakeAudioPlayer(),
        recorder = FakeRecorder(),
        pinyinDisplay = "all",
    )
}
