package com.echinese.engine.lesson.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.api.DictionaryRepository
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.Langs
import com.echinese.core.model.play.DictEntry
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.StemBlock
import com.echinese.core.model.play.Step
import com.echinese.core.model.play.StepGroup
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeClock
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.lesson.LessonHost
import com.echinese.engine.lesson.LessonSession
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.lesson.RecordingEvents
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.builtInRules
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.stem.AudioStem
import com.echinese.engine.step.stem.LocalAutoplayAudioSetting
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** 展示类步骤：这一页只验证题组共享区的组合身份与共享音频的播放次数。 */
private object GroupDisplay : StepPlugin<Unit, Unit> {
    override val type = "xlg_cc4_display"
    override val answerable = false

    override fun decode(payload: JsonObject) = Unit
    override fun encodeResponse(response: Unit) = JsonObject(emptyMap())
    override fun decodeResponse(json: JsonObject) = Unit

    @Composable
    override fun Content(payload: Unit, state: StepUiState<Unit>, host: StepHost) = Unit
}

private object GroupUiDictionary : DictionaryRepository {
    override suspend fun lookup(char: String): DictEntry? = null
}

/**
 * XLG-CC-4：同组相邻小题切换时共享材料区保留同一个组合节点（同一实例、测试 tag 节点 id 不变），
 * 共享音频不重播；换到另一个题组时共享区换掉，题组结束后收起。
 */
@OptIn(ExperimentalTestApi::class)
class LessonGroupSharedUiTest {
    private val urlA = "file:///mock/group-a.mp3"
    private val urlB = "file:///mock/group-b.mp3"

    private val catalog = StepCatalog(listOf(GroupDisplay), listOf(AudioStem), emptyList())

    private fun sharedAudio(url: String) = listOf(
        StemBlock(
            type = "audio",
            data = buildJsonObject {
                put("audio", buildJsonObject { put("url", url) })
                put("slow", false)
            },
        ),
    )

    private fun step(id: String, group: StepGroup?) = Step(id = id, type = GroupDisplay.type, group = group)

    private fun session() = LessonSession(
        lesson = Lesson(
            id = "ls-xlg-cc4-group",
            steps = listOf(
                step("q1", StepGroup(id = "gr_a", shared = sharedAudio(urlA), index = 0, count = 2)),
                step("q2", StepGroup(id = "gr_a", shared = sharedAudio(urlA), index = 1, count = 2)),
                step("q3", StepGroup(id = "gr_b", shared = sharedAudio(urlB), index = 0, count = 1)),
                step("q4", null),
            ),
        ),
        catalog = catalog,
        scoring = ScoringEngine(builtInRules()),
        learning = RecordingEvents(),
        clock = FakeClock(),
        scope = CoroutineScope(Dispatchers.Unconfined),
    )

    @Test
    fun 同组切题共享区不重建且共享音频不重播() {
        val session = session()
        val audio = FakeAudioPlayer()
        val host = LessonHost(
            session = session,
            catalog = catalog,
            dictionary = GroupUiDictionary,
            explainLang = Langs.ID,
            motion = MotionLevel.Off,
            audio = audio,
            recorder = FakeRecorder(),
            pinyinDisplay = "all",
        )
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        strings = Strings(Langs.ID, listOf(LessonStrings, DesignStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        CompositionLocalProvider(LocalAutoplayAudioSetting provides true) {
                            LessonScreen(session, catalog, host, onClose = {}, onFinished = {})
                        }
                    }
                }
            }
            waitForIdle()
            // 共享音频第一次出现时自动播放一次。
            assertEquals(listOf(urlA), audio.played.map { it.first })

            val firstNodeId = onNodeWithTag(GroupSharedTags.Panel, useUnmergedTree = true).fetchSemanticsNode().id
            session.next()
            waitForIdle()
            val sameGroupNodeId = onNodeWithTag(GroupSharedTags.Panel, useUnmergedTree = true).fetchSemanticsNode().id
            assertEquals(firstNodeId, sameGroupNodeId, "同组切题共享区应还是同一个节点")
            assertEquals(1, audio.played.size, "同组切题不应重播共享音频")

            // 换到另一个题组：共享区换掉，新共享音频重新开始（只自动播放一次）。
            session.next()
            waitForIdle()
            val otherGroupNodeId = onNodeWithTag(GroupSharedTags.Panel, useUnmergedTree = true).fetchSemanticsNode().id
            assertNotEquals(sameGroupNodeId, otherGroupNodeId, "换组后共享区应是新节点")
            assertEquals(listOf(urlA, urlB), audio.played.map { it.first })

            // 离开题组（下一步没有 group）：共享区收起。
            session.next()
            waitForIdle()
            onNodeWithTag(GroupSharedTags.Panel, useUnmergedTree = true).assertDoesNotExist()
        }
    }
}
