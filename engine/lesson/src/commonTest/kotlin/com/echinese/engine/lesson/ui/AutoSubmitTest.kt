package com.echinese.engine.lesson.ui

import androidx.compose.runtime.Composable
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 点选即交的判定（要不要自动判分、等多久）；界面接线由 jvmTest 的 FeedbackShotTest 覆盖。 */
class AutoSubmitTest {
    @Test fun 点选即交在学习模式等一会儿自动判分() {
        assertEquals(250L, selectToSubmitDelayMs(SelectPlugin, StepMode.Learn, StepPhase.Answering, MotionLevel.Full))
        assertEquals(250L, selectToSubmitDelayMs(SelectPlugin, StepMode.Learn, StepPhase.Answering, MotionLevel.Reduced))
    }

    @Test fun 复习模式同样自动判分() {
        assertEquals(250L, selectToSubmitDelayMs(SelectPlugin, StepMode.Review, StepPhase.Answering, MotionLevel.Full))
    }

    @Test fun 关闭动效时立即判分() {
        assertEquals(0L, selectToSubmitDelayMs(SelectPlugin, StepMode.Learn, StepPhase.Answering, MotionLevel.Off))
    }

    @Test fun 其他题型保持手动检查() {
        assertNull(selectToSubmitDelayMs(ManualPlugin, StepMode.Learn, StepPhase.Answering, MotionLevel.Full))
    }

    @Test fun 考试和预览模式不自动判分() {
        assertNull(selectToSubmitDelayMs(SelectPlugin, StepMode.Exam, StepPhase.Answering, MotionLevel.Full))
        assertNull(selectToSubmitDelayMs(SelectPlugin, StepMode.Preview, StepPhase.Answering, MotionLevel.Full))
    }

    @Test fun 已经检查过的不再自动判分() {
        assertNull(selectToSubmitDelayMs(SelectPlugin, StepMode.Learn, StepPhase.Checked, MotionLevel.Full))
        assertNull(selectToSubmitDelayMs(SelectPlugin, StepMode.Learn, StepPhase.Locked, MotionLevel.Full))
    }

    @Test fun 没有插件时不自动判分() {
        assertNull(selectToSubmitDelayMs(null, StepMode.Learn, StepPhase.Answering, MotionLevel.Full))
    }
}

/** 点选即交的题型（单选、判断）。 */
private object SelectPlugin : StepPlugin<Unit, String> {
    override val type = "select_plugin"
    override val answerable = true
    override val submitOnSelect = true
    override fun decode(payload: JsonObject) = Unit
    override fun encodeResponse(response: String) = JsonObject(mapOf("answer" to JsonPrimitive(response)))
    override fun decodeResponse(json: JsonObject) = (json["answer"] as JsonPrimitive).content
    @Composable override fun Content(payload: Unit, state: StepUiState<String>, host: StepHost) {}
}

/** 需要手动点「检查」的题型（多选、排序）。 */
private object ManualPlugin : StepPlugin<Unit, String> {
    override val type = "manual_plugin"
    override val answerable = true
    override fun decode(payload: JsonObject) = Unit
    override fun encodeResponse(response: String) = JsonObject(mapOf("answer" to JsonPrimitive(response)))
    override fun decodeResponse(json: JsonObject) = (json["answer"] as JsonPrimitive).content
    @Composable override fun Content(payload: Unit, state: StepUiState<String>, host: StepHost) {}
}
