package com.echinese.feature.practice.discover

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.Langs
import com.echinese.core.model.ai.AiCorrection
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiRole
import com.echinese.core.model.explore.ExploreFeed
import com.echinese.core.model.explore.ExploreKind
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * C-1 截图（产品设计 v1，docs/sop/19 第 06 节）：
 * - discover_home：探索首页——AI 老师大卡 + 三个小工具 + 内容流筛选与卡片；
 * - ai_chat_scenario：情景对话——角色与目标清单、AI 蓝紫气泡、我的墨绿气泡、朱红纠正与绿色「很地道」；
 * - explore_item_culture：文化文章详情——书名头式标题 + 作者 · 分钟 + 正文段落。
 * 数据用内置示例内容与手工构造的对话状态，不联网。
 */
@OptIn(ExperimentalTestApi::class)
class DiscoverShotTest {
    private val strings = Strings(Langs.ID, listOf(DiscoverStrings, DesignStrings))

    @Test
    fun discoverHome() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = discoverUiState(
            goal = Goal(level = 3, purposes = listOf(Purpose.EXAM)),
            filter = ExploreFilter.All,
            feed = ExploreFeed.DEFAULT,
        )
        setContent {
            PhoneFrame {
                ShotTheme {
                    DiscoverScreen(
                        state = state,
                        onFilter = {},
                        onOpenScenarios = {},
                        onCloseScenarios = {},
                        onScenario = {},
                        onFreeChat = {},
                        onAsk = {},
                        onAiText = {},
                        onItem = {},
                    )
                }
            }
        }
        waitForIdle()
        onNodeWithText(strings["discover.title"]).assertExists()
        onNodeWithText(strings["discover.ai.kicker"]).assertExists()
        onNodeWithText(strings["discover.tool.text"]).assertExists()
        onNodeWithText(strings["discover.filter.all"]).assertExists()
        onNodeWithText("Kapan memakai 「了」?").assertExists()
        onNodeWithText("5 aturan makan orang Tionghoa").assertExists()
        onRoot().captureRoboImage("build/outputs/roborazzi/discover_home.png")
    }

    @Test
    fun aiChatScenario() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ShotTheme {
                    AiChatScreen(
                        state = chatScenarioState(),
                        onBack = {},
                        onDraftChange = {},
                        onSend = {},
                    )
                }
            }
        }
        waitForIdle()
        onNodeWithText("Di restoran").assertExists()
        onNodeWithText("Tujuan").assertExists()
        onNodeWithText("我要一个炒饭。").assertExists()
        onNodeWithText("✎ Ubah: 我要一份炒饭。").assertExists()
        onNodeWithText("✓ Bagus sekali").assertExists()
        onNodeWithText("Kirim").assertExists()
        onRoot().captureRoboImage("build/outputs/roborazzi/ai_chat_scenario.png")
    }

    @Test
    fun exploreItemCulture() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val item = ExploreFeed.DEFAULT.items.first { it.kind == ExploreKind.Culture }
        setContent {
            PhoneFrame {
                ShotTheme {
                    ExploreItemScreen(
                        state = ExploreItemUiState(loaded = true, item = item),
                        onBack = {},
                    )
                }
            }
        }
        waitForIdle()
        onNodeWithText("5 aturan makan orang Tionghoa").assertExists()
        onNodeWithText("Redaksi · 3 mnt").assertExists()
        onNodeWithText("Jangan menancapkan sumpit di nasi.").assertExists()
        onRoot().captureRoboImage("build/outputs/roborazzi/explore_item_culture.png")
    }

    private fun chatScenarioState(): AiChatUiState {
        val scenario = discoverScenario()
        return AiChatUiState(
            loaded = true,
            scenario = scenario,
            messages = listOf(
                AiChatMessageUi(
                    message = AiMessage(
                        id = "a-opening",
                        role = AiRole.Assistant,
                        text = scenario.opening,
                        atMs = 1,
                    ),
                ),
                AiChatMessageUi(
                    message = AiMessage(
                        id = "u-1",
                        role = AiRole.User,
                        text = "我要一个炒饭。",
                        atMs = 2,
                    ),
                    correction = AiCorrection(
                        original = "我要一个炒饭。",
                        corrected = "我要一份炒饭。",
                        note = "名词前要加量词，比如「杯」「碗」。",
                    ),
                ),
                AiChatMessageUi(
                    message = AiMessage(
                        id = "a-2",
                        role = AiRole.Assistant,
                        text = "好的，一份炒饭。要辣的吗？",
                        atMs = 3,
                    ),
                ),
                AiChatMessageUi(
                    message = AiMessage(
                        id = "u-2",
                        role = AiRole.User,
                        text = "不要太辣，谢谢。",
                        atMs = 4,
                    ),
                    checked = true,
                ),
            ),
            completedGoals = setOf(1),
            lang = Langs.ID,
            level = 1,
        )
    }

    @Composable
    private fun ShotTheme(content: @Composable () -> Unit) {
        ETheme(
            tokens = Skins.default,
            strings = strings,
            motion = MotionLevel.Off,
            content = content,
        )
    }
}
