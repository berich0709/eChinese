package com.echinese.engine.lesson

import com.echinese.core.data.api.DictionaryRepository
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.model.LangCode
import com.echinese.core.model.content.DictEntry
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.Recorder
import com.echinese.engine.step.api.OptionRenderer
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode

/** 课时播放器提供给插件的宿主能力。 */
class LessonHost(
    private val session: LessonSession,
    private val catalog: StepCatalog,
    private val dictionary: DictionaryRepository,
    override val explainLang: LangCode,
    override val motion: MotionLevel,
    override val audio: AudioPlayer,
    override val recorder: Recorder,
    override val pinyinDisplay: String,
) : StepHost {
    override val mode: StepMode get() = session.mode
    override fun onResponse(response: Any?) = session.onResponse(response)
    override fun requestSubmit() = session.check()
    override fun event(kind: String, extra: Map<String, String>) = session.event(kind, extra)
    override suspend fun lookup(char: String): DictEntry? = dictionary.lookup(char)
    override fun optionRenderer(type: String): OptionRenderer? = catalog.options[type]
}
