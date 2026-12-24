package com.echinese.feature.profile.security

import com.echinese.core.data.api.AccountCapabilities
import com.echinese.core.data.api.AccountMe
import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.api.AvatarUploadResult
import com.echinese.core.data.api.ProfilePatch
import com.echinese.core.data.api.ProfileVisibility
import com.echinese.core.data.api.UserProfile
import com.echinese.core.data.mock.MockAccountRepository
import com.echinese.core.data.mock.MockAuthApi
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.account.Session
import com.echinese.core.platform.api.ShareService
import com.echinese.core.platform.fake.FakeClock
import com.echinese.feature.profile.me.AvatarUploadUiResult
import com.echinese.feature.profile.me.EDIT_AVATAR_ERR_TOO_LARGE
import com.echinese.feature.profile.me.EDIT_ERROR_USERNAME_COOLDOWN
import com.echinese.feature.profile.me.MeV6Strings
import com.echinese.feature.profile.me.ProfileDraft
import com.echinese.feature.profile.me.ProfileSaveResult
import com.echinese.feature.profile.me.saveAccountProfile
import com.echinese.feature.profile.me.syncAccountMe
import com.echinese.feature.profile.me.uploadAccountAvatar
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * REQ-016 / 017 / 018 业务状态机与文案完整性单测：
 * - AccountSecurityExtStrings / MeV6Strings 三语键 100% 匹配；
 * - syncAccountMe 离线降级与在线同步；
 * - saveAccountProfile 仅传变更字段、错误码映射；uploadAccountAvatar 上传并回写 Session；
 * - AccountSecurityExtendedModel 邮箱验证、换绑/绑定邮箱、解绑手机号 last_login_method、能力上下文与数据导出分享。
 */
class AccountSecurityExtendedTest {
    private val signedIn = Session(
        userId = "u-1",
        displayName = "Rina",
        email = "rina@example.com",
        accessToken = "tok.sig",
    )

    @Test
    fun 新增安全扩展文案与资料编辑文案三语键完全一致() {
        assertTrue(AccountSecurityExtStrings.problems().isEmpty(), AccountSecurityExtStrings.problems().toString())
        assertTrue(MeV6Strings.problems().isEmpty(), MeV6Strings.problems().toString())
    }

    @Test
    fun syncAccountMe在线同步最新字段且离线失败保留本地不白屏() = runTest {
        val account = MockAccountRepository(FakeClock(), signedIn)
        val okAuth = FakeExtendedAuthApi(
            me = AccountMe(
                userId = "u-1",
                email = "rina@example.com",
                displayName = "Rina Sync",
                avatarUrl = "https://api.test/v1/avatar/abc",
                emailVerified = true,
                phoneNumber = "+628123456789",
                hasPassword = true,
                profile = UserProfile(username = "rina_sync", bio = "Hi", countryCode = "ID"),
            ),
        )

        val synced = syncAccountMe(okAuth, account)
        assertNotNull(synced)
        assertEquals("Rina Sync", account.session.value?.displayName)
        assertEquals("https://api.test/v1/avatar/abc", account.session.value?.avatarUrl)
        assertEquals(true, account.session.value?.emailVerified)
        assertEquals("+628123456789", account.session.value?.phoneNumber)

        val offlineAuth = FakeExtendedAuthApi(failMe = AuthException(AuthError.Network))
        assertNull(syncAccountMe(offlineAuth, account))
        assertEquals("Rina Sync", account.session.value?.displayName, "离线失败保留本地已有展示")
    }

    @Test
    fun 完整资料编辑只提交变更字段并支持头像上传落库() = runTest {
        val account = MockAccountRepository(FakeClock(), signedIn)
        val patches = mutableListOf<ProfilePatch>()
        val auth = FakeExtendedAuthApi(
            onUpdateProfile = { patch ->
                patches += patch
                UserProfile(username = patch.username ?: "rina_id", bio = patch.bio ?: "", countryCode = patch.countryCode, visibility = patch.visibility ?: ProfileVisibility.Private)
            },
        )
        val orig = ProfileDraft(displayName = "Rina", username = "rina_id", bio = "", countryCode = "ID", visibility = ProfileVisibility.Private)
        val edited = orig.copy(displayName = "Rina New", bio = "HSK 4", visibility = ProfileVisibility.Public)

        val saveRes = saveAccountProfile(auth, account, orig, edited, UserProfile(username = "rina_id", countryCode = "ID"))
        assertTrue(saveRes is ProfileSaveResult.Saved)
        assertEquals(1, patches.size)
        assertEquals("Rina New", patches[0].name)
        assertNull(patches[0].username, "未改 username 不应下发以防触发 30 天冷却")
        assertEquals("HSK 4", patches[0].bio)
        assertEquals(ProfileVisibility.Public, patches[0].visibility)
        assertEquals("Rina New", account.session.value?.displayName)

        // 头像上传：POST /v1/me/avatar → PATCH /v1/me/profile { image } → 更新 Session.avatarUrl
        val uploaded = uploadAccountAvatar(auth, account, "data:image/jpeg;base64,/9j/4AAQ")
        assertTrue(uploaded is AvatarUploadUiResult.Uploaded)
        assertEquals("https://api.test/v1/avatar/uuid-1", account.session.value?.avatarUrl)
        assertEquals("/v1/avatar/uuid-1", patches.last().image)

        // 30 天冷却错误映射
        val cooldownAuth = FakeExtendedAuthApi(
            onUpdateProfile = { throw AuthException(AuthError.Server, code = "username_cooldown") },
        )
        val failed = saveAccountProfile(cooldownAuth, account, orig, orig.copy(username = "rina_2"), UserProfile(username = "rina_id"))
        assertEquals(ProfileSaveResult.Failed(EDIT_ERROR_USERNAME_COOLDOWN), failed)

        // 头像过大错误映射
        val bigAvatarAuth = FakeExtendedAuthApi(failAvatar = AuthException(AuthError.Server, code = "avatar_too_large"))
        assertEquals(
            AvatarUploadUiResult.Failed(EDIT_AVATAR_ERR_TOO_LARGE),
            uploadAccountAvatar(bigAvatarAuth, account, "data:image/jpeg;base64,/9j/4AAQ"),
        )
    }

    @Test
    fun 安全中心绑定验证换绑解绑手机号能力查询与个人数据导出全闭环() = runTest {
        val clock = FakeClock()
        val auth = MockAuthApi(clock)
        val created = auth.signUpEmail("ana@example.com", "old-password-12", "Ana")
        val account = MockAccountRepository(clock, created)
        val share = RecordingShare(available = true)
        val model = AccountSecurityExtendedModel(account, auth, share)

        model.loadAll()
        assertEquals(false, model.state.value.accountMe?.emailVerified)
        assertEquals(listOf("learner"), model.state.value.capabilities?.contexts)

        // 重发验证邮件 + 输入 token 验证邮箱
        assertTrue(model.resendVerificationEmail())
        assertEquals(AccountSecurityExtendedModel.TOAST_VERIFY_SENT, model.state.value.toastKey)
        model.toggleVerifyForm()
        model.onVerifyTokenChange("invalid")
        assertFalse(model.submitVerifyEmail())
        assertEquals(AccountSecurityExtendedModel.ERR_TOKEN_INVALID, model.state.value.bindingErrorKey)
        model.onVerifyTokenChange("valid-token-123")
        assertTrue(model.submitVerifyEmail())
        assertEquals(true, model.state.value.accountMe?.emailVerified)

        // 更换邮箱：同邮箱报错，不同邮箱成功
        model.toggleEmailForm()
        model.onNewEmailChange("ana@example.com")
        assertFalse(model.submitEmailAction())
        assertEquals(AccountSecurityExtendedModel.ERR_EMAIL_UNCHANGED, model.state.value.bindingErrorKey)
        model.onNewEmailChange("ana2@example.com")
        assertTrue(model.submitEmailAction())
        assertEquals(AccountSecurityExtendedModel.TOAST_EMAIL_CHANGE_SENT, model.state.value.toastKey)

        // 个人数据导出触发系统分享
        assertTrue(model.exportPersonalData())
        assertEquals(1, share.sharedTexts.size)
        assertTrue(share.sharedTexts.single().contains("\"exportedAt\""))
        assertEquals(1, model.state.value.exportedModuleCount)
        assertEquals(AccountSecurityExtendedModel.TOAST_EXPORT_SHARED, model.state.value.toastKey)
    }

    @Test
    fun 手机号唯一登录方式解绑时清晰提示并支持绑定邮箱设密() = runTest {
        val clock = FakeClock()
        val auth = MockAuthApi(clock)
        auth.sendPhoneOtp("+628123456789")
        val phoneSession = auth.verifyPhoneOtp("+628123456789", "123456")
        val account = MockAccountRepository(clock, phoneSession)
        val model = AccountSecurityExtendedModel(account, auth, RecordingShare(available = false))

        model.loadAll()
        assertNull(model.state.value.accountMe?.email)
        assertEquals("+628123456789", model.state.value.accountMe?.phoneNumber)
        assertEquals(false, model.state.value.accountMe?.hasPassword)

        // 解绑唯一手机号 → last_login_method
        model.setUnbindConfirm(true)
        assertFalse(model.confirmUnbindPhone())
        assertEquals(AccountSecurityExtendedModel.ERR_LAST_LOGIN_METHOD, model.state.value.bindingErrorKey)

        // 绑定邮箱并设置密码
        model.toggleEmailForm()
        model.onNewEmailChange("phoneuser@example.com")
        model.onBindPasswordChange("short")
        assertFalse(model.submitEmailAction())
        assertEquals(AccountSecurityExtendedModel.ERR_PASSWORD_WEAK, model.state.value.bindingErrorKey)

        model.onBindPasswordChange("strong-password-123")
        assertTrue(model.submitEmailAction())
        assertEquals(AccountSecurityExtendedModel.TOAST_EMAIL_BIND_SENT, model.state.value.toastKey)

        // 系统分享不可用时给出降级提示
        assertTrue(model.exportPersonalData())
        assertEquals(AccountSecurityExtendedModel.TOAST_EXPORT_UNAVAILABLE, model.state.value.toastKey)
    }

    @Test
    fun 第三方已绑定方式同步到Session并支持二次确认解绑与唯一方式保护() = runTest {
        val clock = FakeClock()
        val auth = MockAuthApi(clock)
        // 1. 邮箱 + Google 双登录方式：可成功解绑 Google
        val emailSession = auth.signUpEmail("social@example.com", "strong-password-12", "SocialUser")
        auth.seedLinkedProvidersForTest(emailSession.userId, listOf("google", "apple"))
        val account = MockAccountRepository(clock, emailSession)
        val model = AccountSecurityExtendedModel(account, auth, RecordingShare(available = true))

        model.loadAccountMe()
        assertEquals(listOf("google", "apple"), model.state.value.accountMe?.linkedProviders)
        assertEquals(listOf("google", "apple"), account.session.value?.linkedProviders)

        model.requestUnlinkSocial("google")
        assertEquals("google", model.state.value.unlinkProviderConfirm)
        assertTrue(model.confirmUnlinkSocial("google"))
        assertEquals(AccountSecurityExtendedModel.TOAST_SOCIAL_UNLINK_DONE, model.state.value.toastKey)
        assertNull(model.state.value.unlinkProviderConfirm)
        assertEquals(listOf("apple"), model.state.value.accountMe?.linkedProviders)
        assertEquals(listOf("apple"), account.session.value?.linkedProviders)

        // 2. 仅剩单一 Google 第三方登录（无邮箱无手机）解绑 → 409 last_login_method 友好提示
        val googleOnly = auth.exchangeExternal("google", "fake.token")
        val socialOnlyAccount = MockAccountRepository(clock, googleOnly)
        val socialOnlyModel = AccountSecurityExtendedModel(socialOnlyAccount, auth, RecordingShare(available = true))
        socialOnlyModel.loadAccountMe()
        assertEquals(listOf("google"), socialOnlyModel.state.value.accountMe?.linkedProviders)

        socialOnlyModel.requestUnlinkSocial("google")
        assertFalse(socialOnlyModel.confirmUnlinkSocial("google"))
        assertEquals(AccountSecurityExtendedModel.ERR_LAST_LOGIN_METHOD, socialOnlyModel.state.value.bindingErrorKey)
        assertEquals(listOf("google"), socialOnlyModel.state.value.accountMe?.linkedProviders)
    }

    private class RecordingShare(private val available: Boolean) : ShareService {
        val sharedTexts = mutableListOf<String>()
        override fun shareText(text: String): Boolean {
            sharedTexts += text
            return available
        }
    }

    private class FakeExtendedAuthApi(
        private val me: AccountMe = AccountMe(userId = "u-1", email = "rina@example.com", displayName = "Rina"),
        private val failMe: AuthException? = null,
        private val failAvatar: AuthException? = null,
        private val onUpdateProfile: (ProfilePatch) -> UserProfile = { UserProfile() },
    ) : AuthApi {
        override suspend fun exchangeExternal(provider: String, idToken: String) = error("unused")
        override suspend fun registerPushToken(token: String, platform: String) = Unit
        override suspend fun fetchMe(session: Session): AccountMe = failMe?.let { throw it } ?: me
        override suspend fun updateProfile(session: Session, patch: ProfilePatch): UserProfile = onUpdateProfile(patch)
        override suspend fun uploadAvatar(session: Session, dataUrl: String): AvatarUploadResult =
            failAvatar?.let { throw it } ?: AvatarUploadResult(
                imageUrl = "/v1/avatar/uuid-1",
                objectId = "uuid-1",
                resolvedUrl = "https://api.test/v1/avatar/uuid-1",
            )
        override suspend fun capabilities(session: Session): AccountCapabilities =
            AccountCapabilities(userId = session.userId, contexts = listOf("learner", "staff"))
    }
}
