package com.echinese.feature.ai

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.ai.AiCorrection
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiQuota
import com.echinese.core.model.ai.AiRole
import com.echinese.core.model.ai.AiScenario
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * AI-02 截图：
 * - ai_tab：问候卡、输入入口、4 个快捷问题、情景对话、最近对话；
 * - ai_chat_streaming：流式回复中的气泡 + 三点「正在输入」；
 * - ai_chat_correction：老师纠正卡（原句 → 改正 + 说明）；
 * - ai_offline：离线黄条 + 禁用的输入栏。
 */
@OptIn(ExperimentalTestApi::class)
class AiShotTest {
    @Test
    fun aiTab() = shot("ai_tab") {
        AiTabScreen(
            state = AiTabUiState(
                online = true,
                quota = AiQuota(used = 2, limit = 10),
                scenarios = listOf(SELF_INTRO, RESTAURANT),
                recent = listOf(
                    RecentChat(
                        threadId = scenarioThread("u2"),
                        scenarioId = "u2",
                        scenarioTitle = RESTAURANT.title,
                        preview = "Baik, satu porsi mi. Mau minum apa?",
                        messageCount = 4,
                    ),
                    RecentChat(
                        threadId = FREE_THREAD,
                        scenarioId = null,
                        scenarioTitle = null,
                        preview = "Apa arti kata 菜单?",
                        messageCount = 2,
                    ),
                ),
            ),
            onOpenChat = { _, _ -> },
            onQuickAsk = {},
        )
    }

    @Test
    fun aiChatStreaming() = shot("ai_chat_streaming") {
        AiChatScreen(
            state = AiChatUiState(
                messages = listOf(userMessage("Apa arti kata 菜单?")),
                streamingText = "「菜单」càidān artinya menu. Contoh: 请给我菜单。",
                sending = true,
                quota = AiQuota(used = 3, limit = 10),
            ),
            onSend = {},
            onBack = {},
        )
    }

    @Test
    fun aiChatCorrection() = shot("ai_chat_correction") {
        AiChatScreen(
            state = AiChatUiState(
                messages = listOf(
                    userMessage("我要茶"),
                    AiMessage(
                        id = "a1",
                        role = AiRole.Assistant,
                        text = "Baik! Mau minum apa lagi? Mau tanya harganya? Nín xiǎng wèn jiàgé ma?",
                        atMs = NOW_MS + 1,
                        correction = AiCorrection(
                            original = "我要茶",
                            corrected = "我要一杯茶。",
                            note = "Tambahkan kata penggolong sebelum kata benda (mis. 杯, 碗).",
                        ),
                    ),
                ),
                quota = AiQuota(used = 4, limit = 10),
            ),
            onSend = {},
            onBack = {},
        )
    }

    @Test
    fun aiOffline() = shot("ai_offline") {
        AiChatScreen(
            state = AiChatUiState(
                messages = listOf(
                    userMessage("Bagaimana bersiap HSK?"),
                    AiMessage(
                        id = "a1",
                        role = AiRole.Assistant,
                        text = "Latihan 30 menit sehari, 10 kata baru per minggu, dan 10 menit mendengarkan. Jiāyóu!",
                        atMs = NOW_MS + 1,
                    ),
                ),
                online = false,
                quota = AiQuota(used = 4, limit = 10),
            ),
            onSend = {},
            onBack = {},
        )
    }

    private fun shot(name: String, content: @Composable () -> Unit) =
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        tokens = Skins.byId("jade"),
                        strings = Strings(Langs.ID, listOf(AiStrings)),
                    ) {
                        content()
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }

    private fun userMessage(text: String) = AiMessage(
        id = "u1",
        role = AiRole.User,
        text = text,
        atMs = NOW_MS,
    )

    private companion object {
        const val NOW_MS = 1_795_600_000_000L

        fun localized(id: String, en: String, zh: String) =
            LocalizedText.of(Langs.ID to id, Langs.EN to en, Langs.ZH to zh)

        val SELF_INTRO = AiScenario(
            id = "u1",
            title = localized("Perkenalan", "Introducing yourself", "自我介绍"),
            aiRole = localized("Teman baru", "New classmate", "新同学"),
            userRole = localized("Murid", "Student", "学生"),
            goals = listOf(
                localized("Sebutkan namamu", "Say your name", "说出你的名字"),
                localized("Sebutkan asal negaramu", "Say which country you are from", "说出你的国家"),
            ),
            opening = "你好！我叫林安，是新同学。你叫什么名字？",
            hskLevel = "HSK 1",
            unitId = "u1",
        )

        val RESTAURANT = AiScenario(
            id = "u2",
            title = localized("Di restoran", "At the restaurant", "在饭馆"),
            aiRole = localized("Pelayan", "Waiter", "服务员"),
            userRole = localized("Pelanggan", "Customer", "顾客"),
            goals = listOf(
                localized("Pesan satu hidangan", "Order a dish", "点一份菜"),
                localized("Minta secangkir teh", "Ask for a cup of tea", "要一杯茶"),
                localized("Tanyakan harganya", "Ask the price", "问价格"),
            ),
            opening = "欢迎光临！这是菜单。您想吃什么？",
            hskLevel = "HSK 1",
            unitId = "u2",
        )
    }
}
