package com.echinese.interactions.cards.compositecard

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
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.i18n.DesignStrings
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
import com.echinese.interactions.cards.wordcard.WordCardStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test

/**
 * XLG-CC-3 截图：一张组合讲解卡按顺序显示多个组件。
 * - composite_card_blocks：文字 + 字词卡 + 图片混排；
 * - composite_card_video：文字 + 视频（VideoPlayer，桌面测试没有播放器内核，显示封面占位）。
 * 只渲染插件本身；题型徽标、进度和底部「继续」按钮由引擎负责。
 */
@OptIn(ExperimentalTestApi::class)
class CompositeCardShotTest {

    private fun text(zh: String, id: String = zh, en: String = zh) = buildJsonObject {
        put("id", id)
        put("en", en)
        put("zh", zh)
    }

    private val textBlock = buildJsonObject {
        put("kind", "text")
        put(
            "data",
            buildJsonObject {
                put("title", text("打招呼"))
                put("body", text("见面的时候，我们说「你好」。"))
            },
        )
    }

    private val entryBlock = buildJsonObject {
        put("kind", "entry")
        put(
            "data",
            buildJsonObject {
                put(
                    "word",
                    buildJsonObject {
                        put("id", "w_ni")
                        put("hanzi", "你")
                        put("pinyin", "nǐ")
                        put("meaning", text("你", "kamu", "you"))
                        put("partOfSpeech", text("代词", "kata ganti", "pronoun"))
                        put("hskLevel", "HSK 1")
                        put("audio", buildJsonObject { put("url", "media/audio/ni.m4a") })
                    },
                )
            },
        )
    }

    private val imageBlock = buildJsonObject {
        put("kind", "image")
        put(
            "data",
            buildJsonObject {
                put("image", buildJsonObject { put("url", "https://cdn.test/media/classroom.png") })
                put("alt", text("两个同学在教室门口互相打招呼"))
                put("caption", text("早上在学校见到同学，我们说「你好」。"))
            },
        )
    }

    private val videoBlock = buildJsonObject {
        put("kind", "video")
        put(
            "data",
            buildJsonObject {
                put("type", "video")
                put("id", "video:ci_video")
                put(
                    "video",
                    buildJsonObject {
                        put("url", "https://cdn.test/media/hello.mp4")
                        put("startMs", 0)
                        put("endMs", 8000)
                        put(
                            "captions",
                            buildJsonArray {
                                add(
                                    buildJsonObject {
                                        put("lang", "zh")
                                        put("text", "你好，欢迎来到中文课。")
                                    },
                                )
                            },
                        )
                    },
                )
            },
        )
    }

    private fun payload(blocks: List<JsonObject>): CompositeCardPayload = CompositeCardPlugin.decode(
        buildJsonObject { put("blocks", buildJsonArray { blocks.forEach { add(it) } }) },
    )

    private class PreviewHost : StepHost {
        override val mode = StepMode.Learn
        override val explainLang: LangCode = Langs.ID
        override val motion = MotionLevel.Off
        override val pinyinDisplay = "all"
        override val audio = FakeAudioPlayer()
        override val recorder = FakeRecorder()

        override fun onResponse(response: Any?) {}
        override fun requestSubmit() {}
    }

    @Composable
    private fun Preview(payload: CompositeCardPayload) {
        val t = LocalTokens.current
        val host = remember { PreviewHost() }
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 40.dp)) {
                CompositeCardPlugin.Content(payload, StepUiState<Unit>(), host)
            }
        }
    }

    @Test
    fun composite_card_blocks() {
        // 把 Skiko 的缓存放到模块 build/ 下，避免依赖用户目录（CI 沙箱可能不可写）。
        System.setProperty("skiko.data.path", "build/skiko")
        val payload = payload(listOf(textBlock, entryBlock, imageBlock))
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        strings = Strings("id", listOf(DesignStrings, WordCardStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        Preview(payload)
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/composite_card_blocks.png")
        }
    }

    @Test
    fun composite_card_video() {
        System.setProperty("skiko.data.path", "build/skiko")
        val payload = payload(listOf(textBlock, videoBlock))
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        strings = Strings("id", listOf(DesignStrings, WordCardStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        Preview(payload)
                    }
                }
            }
            // VideoPlayer 在没有播放器内核时画封面占位（同一个设计系统组件的 placeholder）。
            onNodeWithTag("video.placeholder").assertExists()
            onRoot().captureRoboImage("build/outputs/roborazzi/composite_card_video.png")
        }
    }
}
