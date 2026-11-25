package com.echinese.feature.account.login.providers

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.mock.content.MockAuthApi
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.Langs
import com.echinese.core.model.ext.AuthProvider
import com.echinese.feature.account.login.AccountStrings
import com.echinese.feature.account.login.LoginScreen
import com.echinese.feature.account.login.LoginUiState
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/** Y-04 截图：平台可用（FakeSocialSignIn.available = true）时登录页出现「用 Google 继续」。 */
@OptIn(ExperimentalTestApi::class)
class GoogleLoginShotTest {
    private val providers: List<AuthProvider> = listOf(
        PhoneOtpProvider(PhoneOtpProvider.CHANNEL_WHATSAPP),
        PhoneOtpProvider(PhoneOtpProvider.CHANNEL_SMS),
        GoogleProvider(FakeSocialSignIn(availableValue = true), MockAuthApi()),
        EmailProvider,
        OrgAccountProvider,
    )

    @Test
    fun loginGoogle() {
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings(Langs.ID, listOf(AccountStrings))) {
                        LoginScreen(
                            state = LoginUiState(),
                            providers = providers,
                            onClose = {},
                            onPhoneChange = {},
                            onSendCode = {},
                            onCodeChange = {},
                            onVerifyCode = {},
                            onResend = {},
                            onOpenPassword = {},
                            onIdentifierChange = {},
                            onPasswordChange = {},
                            onSubmitPassword = {},
                            onExternal = {},
                            onBack = {},
                        )
                    }
                }
            }
            waitForIdle()
            onNodeWithText("Lanjutkan dengan Google").assertExists()
            onRoot().captureRoboImage("build/outputs/roborazzi/login_google.png")
        }
    }
}
