package com.echinese.engine.exam.runtime

import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.model.LangCode
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.Recorder
import com.echinese.engine.exam.api.ExamSession
import com.echinese.engine.step.api.OptionRenderer
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode

/**
 * 考试里给插件的宿主：一道题一个（[itemId]）。作答直接写进 [ExamSession]；
 * 考试模式不查词、不判分、没有「检查」——插件请求提交时什么都不做（交卷由考试页决定）。
 */
class ExamHost(
    private val session: ExamSession,
    private val itemId: String,
    private val catalog: StepCatalog,
    override val explainLang: LangCode,
    override val motion: MotionLevel,
    override val audio: AudioPlayer,
    override val recorder: Recorder,
) : StepHost {
    override val mode: StepMode get() = if (session.state.value.practice) StepMode.Review else StepMode.Exam
    override val pinyinDisplay: String get() = "off"
    override fun onResponse(response: Any?) = session.onResponse(itemId, response)
    override fun requestSubmit() = Unit
    override fun optionRenderer(type: String): OptionRenderer? = catalog.options[type]
}
