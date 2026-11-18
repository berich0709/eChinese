package com.echinese.feature.account.login.providers

import com.echinese.core.model.ext.AuthInput
import com.echinese.core.model.ext.AuthResult
import com.echinese.core.model.ext.AuthStep
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** 三种 Mock AuthProvider 的成功与失败路径。 */
class AuthProvidersTest {
    private val whatsapp = PhoneOtpProvider(PhoneOtpProvider.CHANNEL_WHATSAPP)
    private val sms = PhoneOtpProvider(PhoneOtpProvider.CHANNEL_SMS)

    @Test
    fun whatsappStartAcceptsIndonesianNumber() = runTest {
        val step = whatsapp.start(AuthInput(mapOf("phone" to "81234567890")))
        assertEquals(AuthStep.NeedInput("account.code.sent_to", listOf("code")), step)
    }

    @Test
    fun whatsappStartAcceptsLeadingZeroAndPlus62() = runTest {
        assertEquals(
            AuthStep.NeedInput("account.code.sent_to", listOf("code")),
            whatsapp.start(AuthInput(mapOf("phone" to "0812 3456 7890"))),
        )
        assertEquals(
            AuthStep.NeedInput("account.code.sent_to", listOf("code")),
            whatsapp.start(AuthInput(mapOf("phone" to "+6281234567890"))),
        )
    }

    @Test
    fun whatsappStartRejectsInvalidNumbers() = runTest {
        assertEquals(AuthStep.Failed("account.error.phone"), whatsapp.start(AuthInput(mapOf("phone" to "71234567890"))))
        assertEquals(AuthStep.Failed("account.error.phone"), whatsapp.start(AuthInput(mapOf("phone" to "8123"))))
        assertEquals(AuthStep.Failed("account.error.phone"), whatsapp.start(AuthInput(mapOf("phone" to "8123456789012"))))
        assertEquals(AuthStep.Failed("account.error.phone"), whatsapp.start(AuthInput(emptyMap())))
    }

    @Test
    fun whatsappCompleteWithMockCodeSucceeds() = runTest {
        val result = whatsapp.complete(AuthInput(mapOf("phone" to "81234567890", "code" to "123456")))
        val success = assertIs<AuthResult.Success>(result)
        assertEquals("u-6281234567890", success.session.userId)
        assertEquals("+6281234567890", success.session.displayName)
        assertFalse(success.session.guest)
    }

    @Test
    fun whatsappCompleteWithWrongCodeFails() = runTest {
        val result = whatsapp.complete(AuthInput(mapOf("phone" to "81234567890", "code" to "654321")))
        assertEquals(AuthResult.Failed("account.error.code"), result)
    }

    @Test
    fun smsChannelHasDistinctTypeAndSameBehaviour() = runTest {
        assertEquals(PhoneOtpProvider.TYPE_SMS, sms.type)
        assertEquals(PhoneOtpProvider.TYPE_WHATSAPP, whatsapp.type)
        assertEquals(AuthStep.NeedInput("account.code.sent_to", listOf("code")), sms.start(AuthInput(mapOf("phone" to "81234567890"))))
        assertIs<AuthResult.Success>(sms.complete(AuthInput(mapOf("phone" to "81234567890", "code" to "123456"))))
    }

    @Test
    fun emailValidCredentialsSucceed() = runTest {
        val result = EmailProvider.complete(
            AuthInput(mapOf("email" to "Rina@Example.com", "password" to "secret1")),
        )
        val success = assertIs<AuthResult.Success>(result)
        assertEquals("u-email-rina@example.com", success.session.userId)
        assertEquals("rina", success.session.displayName)
    }

    @Test
    fun emailInvalidFormatFails() = runTest {
        val result = EmailProvider.complete(AuthInput(mapOf("email" to "rina.example.com", "password" to "secret1")))
        assertEquals(AuthResult.Failed("account.error.email"), result)
    }

    @Test
    fun emailShortPasswordFails() = runTest {
        val result = EmailProvider.complete(AuthInput(mapOf("email" to "rina@example.com", "password" to "12345")))
        assertEquals(AuthResult.Failed("account.error.password"), result)
    }

    @Test
    fun emailStartValidatesAndReturnsFormFields() = runTest {
        assertEquals(
            AuthStep.NeedInput("account.form.email_hint", listOf("email", "password")),
            EmailProvider.start(AuthInput(mapOf("email" to "rina@example.com", "password" to "secret1"))),
        )
        assertEquals(
            AuthStep.Failed("account.error.email"),
            EmailProvider.start(AuthInput(mapOf("email" to "bad", "password" to "secret1"))),
        )
    }

    @Test
    fun orgDemoAccountSucceedsWithOrgId() = runTest {
        val result = OrgAccountProvider.complete(
            AuthInput(mapOf("account" to "jaya001", "password" to "123456")),
        )
        val success = assertIs<AuthResult.Success>(result)
        assertEquals("u-jaya001", success.session.userId)
        assertEquals(listOf("org-jaya"), success.session.orgIds)
    }

    @Test
    fun orgWrongCredentialsFail() = runTest {
        assertEquals(
            AuthResult.Failed("account.error.org"),
            OrgAccountProvider.complete(AuthInput(mapOf("account" to "jaya001", "password" to "654321"))),
        )
        assertEquals(
            AuthResult.Failed("account.error.org"),
            OrgAccountProvider.complete(AuthInput(mapOf("account" to "other", "password" to "123456"))),
        )
    }

    @Test
    fun orgStartValidatesAndReturnsFormFields() = runTest {
        assertEquals(
            AuthStep.NeedInput("account.form.org_hint", listOf("account", "password")),
            OrgAccountProvider.start(AuthInput(mapOf("account" to "jaya001", "password" to "123456"))),
        )
        assertEquals(
            AuthStep.Failed("account.error.password"),
            OrgAccountProvider.start(AuthInput(mapOf("account" to "jaya001", "password" to "123"))),
        )
    }

    @Test
    fun phoneNormalizationHandlesSpacesAndPrefixes() {
        assertTrue(isValidIndonesianPhone("+62 812-3456-7890"))
        assertEquals("81234567890", normalizeIndonesianPhone("+62 812-3456-7890"))
        assertEquals("81234567890", normalizeIndonesianPhone("0812 3456 7890"))
        assertFalse(isValidIndonesianPhone("1234567890"))
    }
}
