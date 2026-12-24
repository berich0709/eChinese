package com.echinese.core.data.mock

import com.echinese.core.data.api.AuthException
import com.echinese.core.data.api.ProfilePatch
import com.echinese.core.data.api.ProfileVisibility
import com.echinese.core.data.api.ResourceCapability
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** MockAuthApi 针对 REQ-016 / 017 / 018 扩展接口的行为单测。 */
class MockAccountExtendedTest {
    @Test
    fun 演示模式资料更新头像上传与校验规则完整生效() = runTest {
        val api = MockAuthApi(FakeClock())
        val session = api.signUpEmail("sari@example.com", "secret-pass-1234", "Sari")

        val me = api.fetchMe(session)
        assertEquals("sari@example.com", me.email)
        assertFalse(me.emailVerified)
        assertTrue(me.hasPassword)

        // 保留词拒绝
        val reservedErr = assertFailsWith<AuthException> {
            api.updateProfile(session, ProfilePatch(username = "admin"))
        }
        assertEquals("username_reserved", reservedErr.code)

        // 正常更新
        val updated = api.updateProfile(
            session,
            ProfilePatch(name = "Sari Chen", username = "sari_chen", bio = "HSK 4", countryCode = "ID", visibility = ProfileVisibility.Public),
        )
        assertEquals("sari_chen", updated.username)
        assertEquals("HSK 4", updated.bio)
        assertEquals("ID", updated.countryCode)
        assertEquals(ProfileVisibility.Public, updated.visibility)

        // 上传合法 data URL
        val avatar = api.uploadAvatar(session, "data:image/jpeg;base64,/9j/4AAQ")
        assertTrue(avatar.imageUrl.startsWith("/v1/avatar/"))
        assertTrue(avatar.resolvedUrl.startsWith("data:image/jpeg;base64,"))

        // 非法类型拒绝
        val badType = assertFailsWith<AuthException> {
            api.uploadAvatar(session, "data:image/svg+xml;base64,PHN2Zz4=")
        }
        assertEquals("avatar_type_not_allowed", badType.code)
    }

    @Test
    fun 演示模式邮箱验证换绑解绑手机号冷静期恢复及数据导出与能力查询() = runTest {
        val api = MockAuthApi(FakeClock())
        val emailSession = api.signUpEmail("budi@example.com", "secret-pass-1234", "Budi")

        api.sendVerificationEmail("budi@example.com")
        api.verifyEmail("demo-verify-ok")
        assertTrue(api.fetchMe(emailSession).emailVerified)

        val sameEmailErr = assertFailsWith<AuthException> {
            api.requestEmailChange(emailSession, "budi@example.com")
        }
        assertEquals("email_unchanged", sameEmailErr.code)

        val alreadyBoundErr = assertFailsWith<AuthException> {
            api.bindEmail(emailSession, "other@example.com", "another-pass-1234")
        }
        assertEquals("email_already_bound", alreadyBoundErr.code)

        // 纯手机号账号解绑最后一种登录方式报错
        api.sendPhoneOtp("+628123456789")
        val phoneSession = api.verifyPhoneOtp("+628123456789", "123456")
        val lastMethodErr = assertFailsWith<AuthException> { api.unbindPhoneNumber(phoneSession) }
        assertEquals("last_login_method", lastMethodErr.code)

        // 冷静期恢复登录
        api.seedPendingPhoneDeletionForTest(
            phoneNumber = "+628123456789",
            session = phoneSession,
            cancelToken = "mock-cancel-token-1234567890123456",
            dueAt = "2027-01-20T00:00:00.000Z",
        )
        val pendingErr = assertFailsWith<AuthException> { api.verifyPhoneOtp("+628123456789", "123456") }
        assertEquals("ACCOUNT_DELETION_PENDING", pendingErr.code)
        assertNotNull(pendingErr.pendingDeletion)
        val recovered = api.cancelDeletionAndSignIn(pendingErr.pendingDeletion!!.cancelToken)
        assertEquals(phoneSession.userId, recovered.userId)

        // 邮件撤销注销
        api.cancelAccountDeletion("valid-mail-cancel-token-1234")
        val badCancel = assertFailsWith<AuthException> { api.cancelAccountDeletion("invalid-deletion-token") }
        assertEquals("invalid_deletion_token", badCancel.code)

        // 导出与能力查询
        val exported = api.exportMyData(emailSession)
        assertTrue(exported.contains("\"exportedAt\""))
        assertTrue(exported.contains("\"identity\""))

        val caps = api.capabilities(emailSession)
        assertEquals(listOf("learner"), caps.contexts)

        api.seedResourceCapabilitiesForTest(
            emailSession.userId,
            listOf(ResourceCapability("course", "hsk-1", listOf("course.read"))),
        )
        val resCaps = api.resourceCapabilities(emailSession, scopeKind = "course", scopeId = "hsk-1")
        assertEquals(listOf("course.read"), resCaps.permissionsFor("course", "hsk-1"))
        assertTrue(api.resourceCapabilities(emailSession, scopeKind = "series").resources.isEmpty())

        // 清空国家代码
        val cleared = api.updateProfile(emailSession, ProfilePatch(clearCountryCode = true))
        assertNull(cleared.countryCode)
    }
}
