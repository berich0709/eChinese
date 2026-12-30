package com.echinese.feature.profile.security

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.api.ConsentStatus
import com.echinese.core.data.api.DeviceSession
import com.echinese.core.data.api.LegalDocument
import com.echinese.core.data.api.LoginEvent
import com.echinese.core.data.mock.MockAccountRepository
import com.echinese.core.data.mock.MockAuthApi
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.account.LearningGoal
import com.echinese.core.model.account.Session
import com.echinese.core.platform.fake.FakeClock
import com.echinese.feature.profile.me.EDIT_ERROR_NETWORK
import com.echinese.feature.profile.me.MeV6Strings
import com.echinese.feature.profile.me.UpdateNameResult
import com.echinese.feature.profile.me.updateAccountDisplayName
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * REQ-002 / 003 / 004 单测：
 * - AccountSecurityStrings / MeV6Strings 三语键 100% 一致；
 * - 改昵称先走 authApi 再走 updateSession，失败不改本地；
 * - AccountSecurityModel 改密、设备管理、403 forbidden 映射、登录记录、条款同意；
 * - ConsentGateModel 仅未同意时弹一次，离线静默不阻断。
 */
class AccountSecurityTest {
    private val signedIn = Session(
        userId = "u-1",
        displayName = "Rina",
        email = "rina@example.com",
        accessToken = "tok.sig",
    )

    @Test
    fun 账号安全中心与我的页文案三语完全一致() {
        assertTrue(AccountSecurityStrings.problems().isEmpty(), AccountSecurityStrings.problems().toString())
        assertTrue(MeV6Strings.problems().isEmpty(), MeV6Strings.problems().toString())
        val zhStrings = com.echinese.core.designsystem.i18n.Strings("zh", listOf(AccountSecurityStrings))
        val enStrings = com.echinese.core.designsystem.i18n.Strings("en", listOf(AccountSecurityStrings))
        val idStrings = com.echinese.core.designsystem.i18n.Strings("id", listOf(AccountSecurityStrings))
        assertEquals("未成年人保护协议", legalDocumentLabel("minor_consent", zhStrings))
        assertEquals("未成年人保护协议", legalDocumentLabel("pdp_minor", zhStrings))
        assertEquals("Minor Protection Consent", legalDocumentLabel("minor_consent", enStrings))
        assertEquals("Persetujuan Perlindungan Anak", legalDocumentLabel("minor_consent", idStrings))
    }

    @Test
    fun 修改昵称成功走updateSession不走signIn失败不改本地() = runTest {
        val account = TrackingAccount(signedIn)
        val okAuth = StubAuthApi(updateNameResult = { s, n -> s.copy(displayName = n) })

        val ok = updateAccountDisplayName(okAuth, account, "Rina Baru")
        assertEquals(UpdateNameResult.Saved, ok)
        assertEquals("Rina Baru", account.session.value?.displayName)
        assertEquals(0, account.signInCalls)
        assertEquals(1, account.updateSessionCalls)

        val offlineAuth = StubAuthApi(updateNameResult = { _, _ -> throw AuthException(AuthError.Network) })
        val failed = updateAccountDisplayName(offlineAuth, account, "Should Not Apply")
        assertEquals(UpdateNameResult.Failed(EDIT_ERROR_NETWORK), failed)
        assertEquals("Rina Baru", account.session.value?.displayName)
        assertEquals(1, account.updateSessionCalls)
    }

    @Test
    fun 安全中心加载设备登录记录条款并支持下线与改密() = runTest {
        val clock = FakeClock()
        val auth = MockAuthApi(clock, initialConsentsAccepted = false)
        val created = auth.signUpEmail("ana@example.com", "old-password-12", "Ana")
        val account = MockAccountRepository(clock, created)
        val model = AccountSecurityModel(account, auth) { "zh" }

        model.loadAll()
        assertEquals(2, model.state.value.sessions.size)
        assertTrue(model.state.value.sessions.any { it.current })
        assertTrue(model.state.value.history.isNotEmpty())
        assertEquals(false, model.state.value.consents?.upToDate)

        // 下线非当前设备
        val otherId = model.state.value.sessions.first { !it.current }.id
        assertTrue(model.revokeSession(otherId))
        assertEquals(1, model.state.value.sessions.size)
        assertEquals(AccountSecurityModel.DEVICE_REVOKED, model.state.value.toastKey)

        // 改密码前置校验：少于 12 位与两次不一致
        model.onCurrentPasswordChange("old-password-12")
        model.onNewPasswordChange("short")
        model.onConfirmPasswordChange("short")
        assertFalse(model.submitPasswordChange())
        assertEquals(AccountSecurityModel.ERR_WEAK_PASSWORD, model.state.value.passwordErrorKey)

        model.onNewPasswordChange("new-password-123")
        model.onConfirmPasswordChange("mismatch-123456")
        assertFalse(model.submitPasswordChange())
        assertEquals(AccountSecurityModel.ERR_PASSWORD_MISMATCH, model.state.value.passwordErrorKey)

        // 当前密码错误
        model.onCurrentPasswordChange("wrong-password-1")
        model.onConfirmPasswordChange("new-password-123")
        assertFalse(model.submitPasswordChange())
        assertEquals(AccountSecurityModel.ERR_WRONG_CURRENT, model.state.value.passwordErrorKey)

        // 正确修改密码成功并清空输入
        model.onCurrentPasswordChange("old-password-12")
        assertTrue(model.submitPasswordChange())
        assertEquals("", model.state.value.currentPassword)
        assertEquals("", model.state.value.newPassword)
        assertEquals(AccountSecurityModel.PASSWORD_DONE, model.state.value.toastKey)

        // 条款同意
        assertTrue(model.acceptLatestConsents())
        assertEquals(true, model.state.value.consents?.upToDate)
    }

    @Test
    fun 设备列表超过24小时返回403_forbidden映射为友好提示() = runTest {
        val account = MockAccountRepository(FakeClock(), signedIn)
        val auth = StubAuthApi(
            listSessionsResult = { throw AuthException(AuthError.Server, code = "forbidden") },
        )
        val model = AccountSecurityModel(account, auth) { "id" }

        model.loadSessions()

        assertFalse(model.state.value.sessionsLoading)
        assertEquals(AccountSecurityModel.ERR_NOT_FRESH, model.state.value.sessionsErrorKey)
    }

    @Test
    fun 条款门控仅对未同意的已登录非游客弹一次且网络失败静默不阻断() = runTest {
        val docs = listOf(
            LegalDocument("terms", "v1", "2026-11-11"),
            LegalDocument("privacy", "v1", "2026-11-11"),
        )
        var consentsCalls = 0
        var acceptCalls = 0
        val auth = StubAuthApi(
            consentsResult = {
                consentsCalls++
                ConsentStatus(current = docs, accepted = emptyList(), upToDate = false)
            },
            acceptConsentsResult = { _, acceptedDocs, _ ->
                acceptCalls++
                ConsentStatus(current = acceptedDocs, accepted = emptyList(), upToDate = true)
            },
        )
        val gate = ConsentGateModel(auth)

        // 游客与未登录不拉接口
        gate.onSession(null)
        gate.onSession(Session("guest", guest = true, accessToken = "tok"))
        assertEquals(0, consentsCalls)
        assertFalse(gate.state.value.visible)

        // 已登录未同意：弹出一次
        gate.onSession(signedIn)
        assertEquals(1, consentsCalls)
        assertTrue(gate.state.value.visible)
        assertEquals(2, gate.state.value.pendingDocuments.size)

        // 点同意：调用接口后关闭，再触发同账号不再弹
        assertTrue(gate.accept("id"))
        assertEquals(1, acceptCalls)
        assertFalse(gate.state.value.visible)
        gate.onSession(signedIn)
        assertEquals(1, consentsCalls)
        assertFalse(gate.state.value.visible)

        // 网络失败静默不弹、不抛异常
        val offlineGate = ConsentGateModel(
            StubAuthApi(consentsResult = { throw AuthException(AuthError.Network) }),
        )
        offlineGate.onSession(signedIn)
        assertFalse(offlineGate.state.value.visible)
        assertNull(offlineGate.state.value.errorKey)
    }

    @Test
    fun 条款门控支持点击拉取CMS法务正文并缓存且离线或404友好降级() = runTest {
        val docs = listOf(
            LegalDocument("terms", "2026-12", "2026-12-01"),
            LegalDocument("privacy", "2026-12", "2026-12-01"),
        )
        var pageCalls = 0
        val cms = object : com.echinese.core.data.cms.CmsApi {
            override suspend fun channels(locale: String?) = emptyList<com.echinese.core.data.cms.CmsChannel>()
            override suspend fun placements(slot: String, locale: String?, scenario: String?, limit: Int) =
                emptyList<com.echinese.core.data.cms.CmsPlacement>()
            override suspend fun page(slug: String, locale: String?, legalVersion: String?): com.echinese.core.data.cms.CmsPage? {
                pageCalls++
                return if (slug == "terms") {
                    com.echinese.core.data.cms.CmsPage(
                        slug = "terms",
                        legalDocType = "terms",
                        legalVersion = legalVersion,
                        title = "用户协议",
                        bodyMarkdown = "# 用户协议正文",
                        resolvedLocale = locale ?: "zh",
                    )
                } else {
                    null
                }
            }
            override fun mediaUrl(assetId: String) = ""
        }
        val auth = StubAuthApi(
            consentsResult = { ConsentStatus(current = docs, accepted = emptyList(), upToDate = false) },
        )
        val gate = ConsentGateModel(auth, cmsApi = cms)
        gate.onSession(signedIn)
        assertTrue(gate.state.value.visible)

        // 点击 terms 展开拉取 CMS 正文
        gate.toggleDocumentPreview(docs[0], "zh")
        assertEquals(1, pageCalls)
        assertEquals("# 用户协议正文", gate.state.value.expandedDoc?.page?.bodyMarkdown)
        assertFalse(gate.state.value.expandedDoc?.failed ?: true)

        // 再次点击收起，第三次点击命中内存缓存不重复请求
        gate.toggleDocumentPreview(docs[0], "zh")
        assertNull(gate.state.value.expandedDoc)
        gate.toggleDocumentPreview(docs[0], "zh")
        assertEquals(1, pageCalls)
        assertEquals("# 用户协议正文", gate.state.value.expandedDoc?.page?.bodyMarkdown)

        // 点击缺失正文（404 返回 null）的 privacy 友好降级 failed = true
        gate.toggleDocumentPreview(docs[1], "zh")
        assertTrue(gate.state.value.expandedDoc?.failed == true)
        assertNull(gate.state.value.expandedDoc?.page)
    }

    private class TrackingAccount(initial: Session) : AccountRepository {
        override val session = MutableStateFlow<Session?>(initial)
        override val goal = MutableStateFlow<LearningGoal?>(null)
        var signInCalls = 0
        var updateSessionCalls = 0

        override suspend fun startGuest(): Session = Session("guest", guest = true)
        override suspend fun signIn(session: Session) {
            signInCalls++
            this.session.value = session
        }

        override suspend fun updateSession(session: Session) {
            updateSessionCalls++
            this.session.value = session
        }

        override suspend fun signOut() {
            session.value = null
        }

        override suspend fun saveGoal(goal: LearningGoal) {
            this.goal.value = goal
        }
    }

    private class StubAuthApi(
        private val updateNameResult: suspend (Session, String) -> Session = { s, n -> s.copy(displayName = n) },
        private val listSessionsResult: suspend (Session) -> List<DeviceSession> = { emptyList() },
        private val consentsResult: suspend (Session) -> ConsentStatus = { ConsentStatus() },
        private val acceptConsentsResult: suspend (Session, List<LegalDocument>, String) -> ConsentStatus = { _, d, _ ->
            ConsentStatus(current = d, upToDate = true)
        },
    ) : AuthApi {
        override suspend fun exchangeExternal(provider: String, idToken: String) = error("unused")
        override suspend fun registerPushToken(token: String, platform: String) = Unit
        override suspend fun updateDisplayName(session: Session, name: String): Session = updateNameResult(session, name)
        override suspend fun listSessions(session: Session): List<DeviceSession> = listSessionsResult(session)
        override suspend fun loginHistory(session: Session, limit: Int): List<LoginEvent> = emptyList()
        override suspend fun consents(session: Session): ConsentStatus = consentsResult(session)
        override suspend fun acceptConsents(session: Session, documents: List<LegalDocument>, locale: String): ConsentStatus =
            acceptConsentsResult(session, documents, locale)
    }
}
