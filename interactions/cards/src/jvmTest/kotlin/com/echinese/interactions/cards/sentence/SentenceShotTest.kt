package com.echinese.interactions.cards.sentence

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.KindBadge
import com.echinese.core.designsystem.components.basic.LinearBar
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.DictEntry
import com.echinese.core.model.content.DictWord
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.stem.lookup.LocalLookupController
import com.echinese.engine.step.stem.lookup.LookupController
import com.echinese.engine.step.stem.lookup.LookupPanelHost
import com.echinese.engine.step.stem.lookup.LookupStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * I-12 截图：sentence_idle（句子卡片 + 发音 + 译文 + 点字提示）、
 * sentence_lookup（点「茶」后底部查词面板打开、被点的字高亮）。
 * 页面顶部进度、题型和引导语模拟课时页（由 engine:lesson 负责），这里只组合插件和查词面板。
 */
@OptIn(ExperimentalTestApi::class)
class SentenceShotTest {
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

    /** 与 core/model/src/commonTest/resources/steps/sentence.json 同构。 */
    private val payload = SentencePlugin.decode(
        buildJsonObject {
            put(
                "chars",
                buildJsonArray {
                    add(char("服", "fú"))
                    add(char("务", "wù"))
                    add(char("员", "yuán"))
                    add(char("，"))
                    add(char("请", "qǐng"))
                    add(char("给", "gěi"))
                    add(char("我", "wǒ"))
                    add(char("一", "yì"))
                    add(char("杯", "bēi"))
                    add(char("热", "rè", isNew = true))
                    add(char("茶", "chá"))
                    add(char("。"))
                },
            )
            put(
                "translation",
                text(
                    "Pelayan, tolong beri saya secangkir teh panas.",
                    "Waiter, a cup of hot tea please.",
                    "服务员，请给我一杯热茶。",
                ),
            )
            put("audio", buildJsonObject { put("url", "media/audio/s-sentence-1.m4a") })
        },
    )

    private val tea = DictEntry(
        char = "茶",
        pinyin = "chá",
        meaning = LocalizedText.of(
            Langs.ID to "teh",
            Langs.EN to "tea",
            Langs.ZH to "茶",
        ),
        words = listOf(
            DictWord("喝茶", "hē chá", LocalizedText.of(Langs.ID to "minum teh", Langs.EN to "drink tea")),
            DictWord("茶馆", "cháguǎn", LocalizedText.of(Langs.ID to "kedai teh", Langs.EN to "teahouse")),
            DictWord("红茶", "hóngchá", LocalizedText.of(Langs.ID to "teh hitam", Langs.EN to "black tea")),
        ),
    )

    private class PreviewHost(private val entry: DictEntry?) : StepHost {
        val events: MutableList<Pair<String, Map<String, String>>> = mutableListOf()

        override val mode = StepMode.Learn
        override val explainLang: LangCode = Langs.ID
        override val motion = MotionLevel.Off
        override val pinyinDisplay = "all"
        override val audio = FakeAudioPlayer()
        override val recorder = FakeRecorder()

        override fun onResponse(response: Any?) {}
        override fun requestSubmit() {}

        override suspend fun lookup(char: String): DictEntry? = entry?.takeIf { it.char == char }

        override fun event(kind: String, extra: Map<String, String>) {
            events += kind to extra
        }
    }

    @Composable
    private fun Page(host: StepHost, controller: LookupController) {
        val t = LocalTokens.current
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = t.spacing.page),
            ) {
                Spacer(Modifier.height(t.spacing.xxl))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(icon = EIcons.X, contentDescription = null, onClick = {})
                    LinearBar(0.13f, Modifier.weight(1f).padding(horizontal = t.spacing.sm))
                }
                Spacer(Modifier.height(t.spacing.xxl))
                KindBadge("KALIMAT", icon = EIcons.Book)
                Spacer(Modifier.height(t.spacing.sm))
                EText("Ketuk karakter untuk melihat bacaan dan kata", style = TextStyles.Question)
                Spacer(Modifier.height(t.spacing.lg))
                SentencePlugin.Content(payload, StepUiState<Unit>(), host)
                Spacer(Modifier.height(t.spacing.xxl))
            }
            LookupPanelHost(controller = controller, host = host)
        }
    }

    private fun capture(name: String, openLookup: Boolean) {
        // 把 Skiko 的缓存放到模块 build/ 下，避免依赖用户目录（CI 沙箱可能不可写）。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val host = PreviewHost(tea)
            val controller = LookupController(CoroutineScope(Dispatchers.Unconfined))
            setContent {
                PhoneFrame {
                    ETheme(
                        strings = Strings("id", listOf(SentenceStrings, LookupStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        CompositionLocalProvider(LocalLookupController provides controller) {
                            Page(host = host, controller = controller)
                        }
                    }
                }
            }
            if (openLookup) {
                onNodeWithTag(SentenceTags.char(10)).performClick()
                waitForIdle()
                assertEquals("lookup", host.events.last().first)
                assertEquals("茶", controller.state.selection?.char?.text)
                assertTrue(controller.state.isOpen)
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun sentence_idle() = capture("sentence_idle", openLookup = false)

    @Test
    fun sentence_lookup() = capture("sentence_lookup", openLookup = true)
}
