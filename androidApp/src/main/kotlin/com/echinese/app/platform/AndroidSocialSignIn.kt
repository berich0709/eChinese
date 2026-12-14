package com.echinese.app.platform

import androidx.activity.ComponentActivity
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.echinese.app.BuildConfig
import com.echinese.core.platform.api.CrashReporter
import com.echinese.core.platform.api.SocialCredential
import com.echinese.core.platform.api.SocialSignIn
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.CancellationException

/**
 * Google 登录的 Android 实现（需求池 15）：Credential Manager 拿 idToken，
 * 由 GoogleProvider 交给 AuthApi.exchangeExternal 换会话。
 *
 * [clientId] 是 Web 端 OAuth client id（后端用它校验 idToken 的 audience），来自
 * local.properties / 环境变量的 GOOGLE_WEB_CLIENT_ID；为空串时 [available] 返回 false，登录页不显示按钮。
 *
 * 说明：androidApp 的编译类路径里没有 play-services-base（只在运行时被间接带入），所以这里不做
 * GoogleApiAvailability 预检；设备没有 Play 服务 / 没有 Google 账号时由 [signIn] 捕获
 * [NoCredentialException] 返回 null，按钮的显隐只取决于 client id。
 */
class AndroidSocialSignIn(
    private val activityBinding: ActivityBinding<ComponentActivity>,
    private val crash: CrashReporter,
    private val clientId: String = BuildConfig.GOOGLE_WEB_CLIENT_ID,
) : SocialSignIn {

    override fun available(provider: String): Boolean = provider == PROVIDER && clientId.isNotBlank()

    override suspend fun signIn(provider: String): SocialCredential? {
        if (provider != PROVIDER || clientId.isBlank()) return null
        // 当前没有前台 Activity（后台 / 重建间隙）时拿不到 Credential Manager 的界面，按取消处理。
        val activity = activityBinding.current ?: return null
        return try {
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(
                    GetGoogleIdOption.Builder()
                        .setServerClientId(clientId)
                        .setFilterByAuthorizedAccounts(false)
                        .build(),
                )
                .build()
            val credential = CredentialManager.create(activity).getCredential(activity, request).credential
            if (credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                null
            } else {
                val google = GoogleIdTokenCredential.createFrom(credential.data)
                SocialCredential(
                    provider = PROVIDER,
                    idToken = google.idToken,
                    // Google 的 id 就是账号邮箱；真实身份以服务端验签结果为准。
                    email = google.id,
                    displayName = google.displayName,
                )
            }
        } catch (_: GetCredentialCancellationException) {
            null
        } catch (_: NoCredentialException) {
            // 设备没有 Google 账号 / 没有 Play 服务：按取消处理，不打扰用户。
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            crash.record(e, mapOf("where" to "social.sign_in", "provider" to provider))
            null
        }
    }

    private companion object {
        const val PROVIDER = "google"
    }
}
