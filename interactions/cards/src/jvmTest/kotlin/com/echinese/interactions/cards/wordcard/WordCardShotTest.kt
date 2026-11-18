package com.echinese.interactions.cards.wordcard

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
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test

/**
 * I-10 截图：word_card。词卡上依次是汉字、拼音、发音、释义、词性、HSK 等级、例句（逐字拼音 + 译文）。
 * 只渲染插件本身；题型徽标、进度和底部「继续」按钮由引擎负责（引擎页在 :engine:lesson，本模块不依赖它）。
 */
@OptIn(ExperimentalTestApi::class)
class WordCardShotTest {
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

    /** 与 core/model/src/commonTest/resources/steps/word_card.json 同构。 */
    private val payload = WordCardPlugin.decode(
        buildJsonObject {
            put(
                "word",
                buildJsonObject {
                    put("id", "w-caidan")
                    put("hanzi", "菜单")
                    put("pinyin", "càidān")
                    put("meaning", text("menu", "menu", "菜单"))
                    put("partOfSpeech", text("kata benda", "noun", "名词"))
                    put("hskLevel", "HSK 2")
                    put("audio", buildJsonObject { put("url", "media/audio/caidan.m4a") })
                    put(
                        "examples",
                        buildJsonArray {
                            add(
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
                                            add(char("菜", "cài"))
                                            add(char("单", "dān"))
                                            add(char("。"))
                                        },
                                    )
                                    put(
                                        "translation",
                                        text(
                                            "Pelayan, tolong beri saya menu.",
                                            "Waiter, the menu please.",
                                            "服务员，请给我菜单。",
                                        ),
                                    )
                                },
                            )
                        },
                    )
                },
            )
        },
    )

    private class PreviewHost : StepHost {
        override val mode = StepMode.Learn
        override val explainLang: LangCode = Langs.ID
        override val motion = MotionLevel.Off

        /** 截图要看到例句上的拼音，所以三档设置用 all。 */
        override val pinyinDisplay = "all"
        override val audio = FakeAudioPlayer()
        override val recorder = FakeRecorder()

        override fun onResponse(response: Any?) {}
        override fun requestSubmit() {}
    }

    @Composable
    private fun Preview() {
        val t = LocalTokens.current
        val host = remember { PreviewHost() }
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 64.dp)) {
                WordCardPlugin.Content(payload, StepUiState<Unit>(), host)
            }
        }
    }

    @Test
    fun word_card() {
        // 把 Skiko 的缓存放到模块 build/ 下，避免依赖用户目录（CI 沙箱可能不可写）。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(WordCardStrings)), motion = MotionLevel.Off) {
                        Preview()
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/word_card.png")
        }
    }
}
