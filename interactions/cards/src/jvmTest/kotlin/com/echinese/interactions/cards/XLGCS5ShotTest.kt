package com.echinese.interactions.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.i18n.StringTable
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.stem.lookup.LookupStrings
import com.echinese.interactions.cards.sentence.SentencePlugin
import com.echinese.interactions.cards.sentence.SentenceStrings
import com.echinese.interactions.cards.wordcard.WordCardPlugin
import com.echinese.interactions.cards.wordcard.WordCardStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test

/**
 * XLG-CS-5 对齐网页 TermStudyCard + StrokeBox：
 * - cs5_word_single / cs5_word_double / cs5_word_multi：生词卡单字、双字、三字以上；
 * - cs5_sentence：句子卡；逐字拼音全小写、字号为汉字 0.55 倍、默认 muted。
 * 双字卡放两条例句，展示「展开更多」只在例句多于一条时出现。
 */
@OptIn(ExperimentalTestApi::class)
class XLGCS5ShotTest {
    private class Host : StepHost {
        override val mode = StepMode.Learn
        override val explainLang: LangCode = Langs.ID
        override val motion = MotionLevel.Off
        override val pinyinDisplay = "all"
        override val audio = FakeAudioPlayer()
        override val recorder = FakeRecorder()

        override fun onResponse(response: Any?) = Unit
        override fun requestSubmit() = Unit
    }

    private fun text(id: String, en: String, zh: String) = buildJsonObject {
        put("id", id)
        put("en", en)
        put("zh", zh)
    }

    private fun char(c: String, pinyin: String? = null, isNew: Boolean? = null) = buildJsonObject {
        put("c", c)
        if (pinyin != null) put("pinyin", pinyin)
        if (isNew != null) put("isNew", isNew)
    }

    private fun example(
        chars: List<Pair<String, String?>>,
        translation: String,
        audio: String? = null,
    ) = buildJsonObject {
        put("chars", buildJsonArray { chars.forEach { (c, pinyin) -> add(char(c, pinyin)) } })
        put("translation", text(translation, translation, translation))
        if (audio != null) put("audio", buildJsonObject { put("url", audio) })
    }

    private fun word(
        hanzi: String,
        pinyin: String,
        meaning: String,
        examples: List<JsonObject>,
    ) = WordCardPlugin.decode(
        buildJsonObject {
            put(
                "word",
                buildJsonObject {
                    put("id", "w-$hanzi")
                    put("hanzi", hanzi)
                    put("pinyin", pinyin)
                    put("meaning", text(meaning, meaning, meaning))
                    // 已知英文代码，按文案表映射成三语全称（印尼语界面 → kata benda）。
                    put("partOfSpeech", text("noun", "noun", "noun"))
                    put("audio", buildJsonObject { put("url", "media/audio/$hanzi.m4a") })
                    put("examples", buildJsonArray { examples.forEach { add(it) } })
                },
            )
        },
    )

    private val single = word(
        hanzi = "茶",
        pinyin = "chá",
        meaning = "teh",
        examples = listOf(
            example(
                listOf("我" to "wǒ", "喜" to "xǐ", "欢" to "huān", "喝" to "hē", "茶" to "chá", "。" to null),
                "Saya suka minum teh.",
                audio = "media/audio/cha-example.m4a",
            ),
        ),
    )

    private val double = word(
        hanzi = "菜单",
        pinyin = "càidān",
        meaning = "menu",
        examples = listOf(
            example(
                listOf(
                    "服" to "fú", "务" to "wù", "员" to "yuán", "，" to null,
                    "请" to "qǐng", "给" to "gěi", "我" to "wǒ", "菜" to "cài", "单" to "dān", "。" to null,
                ),
                "Pelayan, tolong beri saya menu.",
                audio = "media/audio/caidan-example.m4a",
            ),
            example(
                listOf(
                    "这" to "zhè", "是" to "shì", "今" to "jīn", "天" to "tiān",
                    "的" to "de", "菜" to "cài", "单" to "dān", "。" to null,
                ),
                "Ini menu hari ini.",
                audio = "media/audio/caidan-example-2.m4a",
            ),
        ),
    )

    private val multi = word(
        hanzi = "服务员",
        pinyin = "fúwùyuán",
        meaning = "pelayan",
        examples = listOf(
            example(
                listOf(
                    "服" to "fú", "务" to "wù", "员" to "yuán", "，" to null,
                    "谢" to "xiè", "谢" to "xie", "！" to null,
                ),
                "Pelayan, terima kasih!",
                audio = "media/audio/fuwuyuan-example.m4a",
            ),
        ),
    )

    private val sentence = SentencePlugin.decode(
        buildJsonObject {
            put(
                "chars",
                buildJsonArray {
                    add(char("你", "Nǐ"))
                    add(char("好", "Hǎo"))
                    add(char("，"))
                    add(char("请", "Qǐng"))
                    add(char("给", "Gěi"))
                    add(char("我", "Wǒ"))
                    add(char("一", "Yì"))
                    add(char("杯", "Bēi"))
                    add(char("热", "Rè", isNew = true))
                    add(char("茶", "Chá"))
                    add(char("。"))
                },
            )
            put(
                "translation",
                text(
                    "Halo, tolong beri saya secangkir teh panas.",
                    "Hello, a cup of hot tea please.",
                    "你好，请给我一杯热茶。",
                ),
            )
            put("audio", buildJsonObject { put("url", "media/audio/s-sentence-1.m4a") })
        },
    )

    private fun capture(name: String, strings: List<StringTable>, content: @Composable () -> Unit) {
        // 把 Skiko 的缓存放到模块 build/ 下，避免依赖用户目录（CI 沙箱可能不可写）。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", strings), motion = MotionLevel.Off) {
                        val t = LocalTokens.current
                        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 64.dp)) {
                                content()
                            }
                        }
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun cs5_word_single() = capture("cs5_word_single", listOf(WordCardStrings)) {
        val host = remember { Host() }
        WordCardPlugin.Content(single, StepUiState<Unit>(), host)
    }

    @Test
    fun cs5_word_double() = capture("cs5_word_double", listOf(WordCardStrings)) {
        val host = remember { Host() }
        WordCardPlugin.Content(double, StepUiState<Unit>(), host)
    }

    @Test
    fun cs5_word_multi() = capture("cs5_word_multi", listOf(WordCardStrings)) {
        val host = remember { Host() }
        WordCardPlugin.Content(multi, StepUiState<Unit>(), host)
    }

    @Test
    fun cs5_sentence() = capture("cs5_sentence", listOf(SentenceStrings, LookupStrings)) {
        val host = remember { Host() }
        SentencePlugin.Content(sentence, StepUiState<Unit>(), host)
    }
}
