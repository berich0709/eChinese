package com.echinese.engine.step.stem.lookup

import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.DictEntry
import com.echinese.core.model.play.DictWord
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.Recorder
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.stem.text.HanziTextChar
import com.echinese.engine.step.stem.text.HanziTextData

/**
 * 查词测试数据：与原型 #s-l-sentence 的「服务员，请给我一杯热茶。」和 core:data 的 dict.json 同构。
 * 测试只用这份 Mock，不联网、不依赖 core:data。
 */
object LookupFixtures {
    val chars: List<HanziTextChar> = listOf(
        HanziTextChar("服", "fú"),
        HanziTextChar("务", "wù"),
        HanziTextChar("员", "yuán"),
        HanziTextChar("，"),
        HanziTextChar("请", "qǐng"),
        HanziTextChar("给", "gěi"),
        HanziTextChar("我", "wǒ"),
        HanziTextChar("一", "yì"),
        HanziTextChar("杯", "bēi"),
        HanziTextChar("热", "rè", isNew = true),
        HanziTextChar("茶", "chá"),
        HanziTextChar("。"),
    )

    val sentence: HanziTextData = HanziTextData(
        chars = chars,
        translation = LocalizedText.of(
            Langs.ID to "Pelayan, tolong beri saya secangkir teh panas.",
            Langs.EN to "Waiter, a cup of hot tea please.",
            Langs.ZH to "服务员，请给我一杯热茶。",
        ),
    )

    val tea: DictEntry = DictEntry(
        char = "茶",
        pinyin = "chá",
        meaning = LocalizedText.of(Langs.ID to "teh", Langs.EN to "tea", Langs.ZH to "茶"),
        words = listOf(
            DictWord("喝茶", "hē chá", LocalizedText.of(Langs.ID to "minum teh", Langs.EN to "drink tea")),
            DictWord("茶馆", "cháguǎn", LocalizedText.of(Langs.ID to "kedai teh", Langs.EN to "teahouse")),
            DictWord("红茶", "hóngchá", LocalizedText.of(Langs.ID to "teh hitam", Langs.EN to "black tea")),
        ),
        pointId = "C-茶",
    )
}

/** 记录 lookup / add_word 事件、按字返回词条的测试宿主。 */
class LookupTestHost(private val entry: DictEntry? = LookupFixtures.tea) : StepHost {
    val events: MutableList<Pair<String, Map<String, String>>> = mutableListOf()

    override val mode = StepMode.Learn
    override val explainLang = Langs.ID
    override val motion = MotionLevel.Off
    override val audio: AudioPlayer = FakeAudioPlayer()
    override val recorder: Recorder = FakeRecorder()

    override fun onResponse(response: Any?) {}
    override fun requestSubmit() {}

    override suspend fun lookup(char: String): DictEntry? = entry?.takeIf { it.char == char }

    override fun event(kind: String, extra: Map<String, String>) {
        events += kind to extra
    }
}
