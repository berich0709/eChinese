package com.echinese.feature.commerce.unlock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.commerce.Offer
import com.echinese.feature.commerce.CommerceStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/** 解锁面板截图：空输入（unlock_sheet）与兑换失败红框（unlock_error）。 */
@OptIn(ExperimentalTestApi::class)
class UnlockShotTest {
    private val offer = Offer(
        id = "of-hsk4-mock",
        title = LocalizedText.of(
            "id" to "Buka Simulasi HSK 4 lengkap",
            "en" to "Unlock all HSK 4 mock tests",
            "zh" to "解锁全部 HSK 4 模考",
        ),
        benefits = listOf(
            LocalizedText.of(
                "id" to "10 set simulasi lengkap + pembahasan",
                "en" to "10 full mock tests + explanations",
                "zh" to "10 套全真模考 + 解析",
            ),
            LocalizedText.of(
                "id" to "Menulis & berbicara dinilai AI dan guru",
                "en" to "Writing & speaking graded by AI and teachers",
                "zh" to "写作和口语由 AI 与老师评分",
            ),
            LocalizedText.of(
                "id" to "Laporan poin lemah per bagian",
                "en" to "Weak-point report for every section",
                "zh" to "按部分给出薄弱点报告",
            ),
        ),
        providers = listOf("redeem_code"),
    )

    private fun run(name: String, state: UnlockUiState) {
        // 必须在 runDesktopComposeUiTest 构造 SkikoComposeUiTest 之前设置，否则原生库已经按默认目录加载。
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(CommerceStrings))) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            UnlockSheet(
                                state = state,
                                onCodeChange = {},
                                onActivate = {},
                                onScan = {},
                                onContact = {},
                                onDismiss = {},
                            )
                        }
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun sheet() = run("unlock_sheet", UnlockUiState(offer = offer))

    @Test
    fun error() = run(
        "unlock_error",
        UnlockUiState(
            offer = offer,
            code = "HSK4-WRONG-2026",
            errorKey = "commerce.redeem_invalid",
        ),
    )
}
