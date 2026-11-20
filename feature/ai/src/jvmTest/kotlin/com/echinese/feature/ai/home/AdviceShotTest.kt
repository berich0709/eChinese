package com.echinese.feature.ai.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.ai.AiAction
import com.echinese.core.model.ai.AiAdvice
import com.echinese.core.model.route.Route
import com.echinese.feature.ai.AiStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * AI-05 截图：
 * - learn_ai_advice：学习页顶部（页面左右留白）的建议卡，加载完成；
 * - learn_ai_advice_loading：加载中的骨架态。
 */
@OptIn(ExperimentalTestApi::class)
class AdviceShotTest {
    private val advice = AiAdvice(
        text = "Ada 14 kata jatuh tempo hari ini. Ulas 5 menit dulu, lalu lanjut satu pelajaran.",
        actions = listOf(
            AiAction(
                label = LocalizedText.of(
                    Langs.ID to "Ulangi sekarang",
                    Langs.EN to "Review now",
                    Langs.ZH to "去复习",
                ),
                route = Route.ReviewRoute("due"),
            ),
            AiAction(
                label = LocalizedText.of(
                    Langs.ID to "Lanjut belajar",
                    Langs.EN to "Continue learning",
                    Langs.ZH to "继续学习",
                ),
                route = Route.TabRoute("learn"),
            ),
        ),
    )

    private fun shot(name: String, state: AdviceUiState) = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(
                    tokens = Skins.byId("jade"),
                    strings = Strings(Langs.ID, listOf(AiStrings, AdviceStrings)),
                ) {
                    val t = LocalTokens.current
                    Column(
                        Modifier.fillMaxSize().background(t.colors.bg),
                    ) {
                        AdviceCard(
                            state = state,
                            onAction = {},
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = t.spacing.page, vertical = t.spacing.lg),
                        )
                    }
                }
            }
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test
    fun learnAiAdvice() = shot(
        "learn_ai_advice",
        AdviceUiState(advice = advice, lang = Langs.ID, online = true, loading = false),
    )

    @Test
    fun learnAiAdviceLoading() = shot(
        "learn_ai_advice_loading",
        AdviceUiState(lang = Langs.ID, online = true, loading = true),
    )
}
