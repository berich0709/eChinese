package com.echinese.feature.ai.scenario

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
import com.echinese.core.model.ai.AiRole
import com.echinese.core.model.ai.AiScenario
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * AI-03 截图：
 * - scenario_goals：情景标题与角色、目标清单（1/3 完成打勾）、对话、两条「提示我」、输入栏；
 * - scenario_done：全部目标完成，老师总结 + 完成卡（用时 / 说了几句 / 纠正几处）+ 两个按钮。
 */
@OptIn(ExperimentalTestApi::class)
class ScenarioShotTest {
    @Test
    fun scenarioGoals() = shot("scenario_goals") {
        ScenarioScreen(
            state = ScenarioUiState(
                scenario = RESTAURANT,
                messages = listOf(
                    opening(),
                    user("我要一份面条", START_MS + 20_000),
                    assistant(
                        "[goal:1] 好的，一份面条。Hǎo de, yí fèn miàntiáo. 您想喝点什么？Nín xiǎng hē diǎn shénme?",
                        START_MS + 35_000,
                    ),
                ),
            ),
            onSend = {},
            onRestart = {},
            onBack = {},
        )
    }

    @Test
    fun scenarioDone() = shot("scenario_done") {
        ScenarioScreen(
            state = ScenarioUiState(
                scenario = RESTAURANT,
                messages = listOf(
                    user("我要一份面条", START_MS),
                    assistant(
                        "[goal:1] 好的，一份面条。您想喝点什么？",
                        START_MS + 20_000,
                    ),
                    user("我要茶", START_MS + 50_000),
                    assistant(
                        "[goal:2] 好的，一杯茶。您想问价格吗？",
                        START_MS + 70_000,
                        correction = AiCorrection(
                            original = "我要茶",
                            corrected = "我要一杯茶。",
                            note = "Tambahkan kata penggolong sebelum kata benda.",
                        ),
                    ),
                    user("多少钱？", START_MS + 90_000),
                    assistant(
                        "[goal:3] 一共五十八块。谢谢，欢迎再来！",
                        START_MS + 150_000,
                    ),
                ),
            ),
            onSend = {},
            onRestart = {},
            onBack = {},
        )
    }

    private fun shot(name: String, content: @Composable () -> Unit) =
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        tokens = Skins.byId("jade"),
                        strings = Strings(Langs.ID, listOf(ScenarioStrings)),
                    ) {
                        content()
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }

    private fun opening() = AiMessage(
        id = "opening",
        role = AiRole.Assistant,
        text = RESTAURANT.opening,
        atMs = START_MS,
    )

    private fun user(text: String, atMs: Long) = AiMessage(
        id = "user-$atMs",
        role = AiRole.User,
        text = text,
        atMs = atMs,
    )

    private fun assistant(text: String, atMs: Long, correction: AiCorrection? = null) = AiMessage(
        id = "assistant-$atMs",
        role = AiRole.Assistant,
        text = text,
        atMs = atMs,
        correction = correction,
    )

    private companion object {
        const val START_MS = 1_795_600_000_000L

        fun localized(id: String, en: String, zh: String) =
            LocalizedText.of(Langs.ID to id, Langs.EN to en, Langs.ZH to zh)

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
            opening = "欢迎光临！这是菜单。Huānyíng guānglín! Zhè shì càidān. 您想吃什么？Nín xiǎng chī shénme?",
            hskLevel = "HSK 1",
            unitId = "u2",
        )
    }
}
