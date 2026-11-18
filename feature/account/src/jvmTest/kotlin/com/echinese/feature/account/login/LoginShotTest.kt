package com.echinese.feature.account.login

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.Langs
import com.echinese.core.model.ext.AuthProvider
import com.echinese.feature.account.login.providers.EmailProvider
import com.echinese.feature.account.login.providers.OrgAccountProvider
import com.echinese.feature.account.login.providers.PhoneOtpProvider
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/** A-03 截图：登录 / 验证码 / 输入错误。 */
@OptIn(ExperimentalTestApi::class)
class LoginShotTest {
    private val providers: List<AuthProvider> = listOf(
        PhoneOtpProvider(PhoneOtpProvider.CHANNEL_WHATSAPP),
        PhoneOtpProvider(PhoneOtpProvider.CHANNEL_SMS),
        EmailProvider,
        OrgAccountProvider,
    )

    private fun run(name: String, state: LoginUiState) {
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings(Langs.ID, listOf(AccountStrings))) {
                        LoginScreen(
                            state = state,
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
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun login() = run("login", LoginUiState())

    @Test
    fun loginCode() = run(
        "login_code",
        LoginUiState(
            stage = LoginStage.Code,
            phone = "812 3456 7890",
            codeSentTo = "+62 81234567890",
            codeHintKey = "account.code.sent_to",
            codeGeneration = 1,
            resendSec = LoginFlow.RESEND_SECONDS,
            activeProviderType = PhoneOtpProvider.TYPE_WHATSAPP,
        ),
    )

    @Test
    fun loginError() = run(
        "login_error",
        LoginUiState(
            phone = "81234",
            errorKey = "account.error.phone",
        ),
    )
}
