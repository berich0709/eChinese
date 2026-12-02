package com.echinese.feature.account.login

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.api.AuthApi
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.Langs
import com.echinese.core.model.ext.AuthProvider
import com.echinese.feature.account.login.providers.EmailProvider
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/** AU-2 截图：邮箱登录与注册失败态。 */
@OptIn(ExperimentalTestApi::class)
class LoginShotTest {
    private val providers: List<AuthProvider> = listOf(EmailProvider(NoopAuthApi))

    private fun run(name: String, state: LoginUiState) {
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings(Langs.ID, listOf(AccountStrings))) {
                        LoginScreen(
                            state = state,
                            providers = providers,
                            onClose = {},
                            onModeChange = {},
                            onEmailChange = {},
                            onPasswordChange = {},
                            onNameChange = {},
                            onSubmit = {},
                            onForgotPassword = {},
                            onExternal = {},
                        )
                    }
                }
            }
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun loginEmailSignIn() = run("login_email_signin", LoginUiState())

    @Test
    fun loginEmailSignUpError() = run(
        "login_email_signup_error",
        LoginUiState(
            mode = LoginMode.SignUp,
            name = "Rina",
            email = "rina@example.com",
            password = "secret-password-12",
            errorKey = "account.error.email_taken",
        ),
    )

    private object NoopAuthApi : AuthApi {
        override suspend fun exchangeExternal(provider: String, idToken: String) = error("unused")
        override suspend fun registerPushToken(token: String, platform: String) = Unit
    }
}
