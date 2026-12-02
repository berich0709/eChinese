package com.echinese.feature.profile.me

import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.model.account.LearningGoal
import com.echinese.core.model.account.Session
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 设置页退出登录：入口可见性 + 先远端后本地的顺序与失败忽略。 */
class MeLogoutTest {
    @Test
    fun 没有会话时不显示退出入口() {
        assertFalse(canSignOut(null))
    }

    @Test
    fun 有会话包括游客都显示退出入口() {
        assertTrue(canSignOut(Session("u-6281234567890")))
        assertTrue(canSignOut(Session("u-email-rina@example.com")))
        assertTrue(canSignOut(Session("u-guest", guest = true)))
    }

    @Test
    fun 退出先调后端再清本地会话() = runTest {
        val events = mutableListOf<String>()
        val account = RecordingAccount(Session("u-1", accessToken = "learn.session_token=a.b"), events)
        val auth = FakeAccountAuthApi(events)

        signOutAccount(auth, account)

        assertEquals(listOf("remoteSignOut", "localSignOut"), events)
        assertNull(account.session.value)
    }

    @Test
    fun 后端退出失败不阻塞本地登出() = runTest {
        val events = mutableListOf<String>()
        val account = RecordingAccount(Session("u-1", accessToken = "learn.session_token=a.b"), events)
        val auth = FakeAccountAuthApi(events, signOutFailure = AuthException(AuthError.Network))

        signOutAccount(auth, account)

        assertEquals(listOf("remoteSignOutFailed", "localSignOut"), events)
        assertNull(account.session.value)
    }

    @Test
    fun 没有凭证时不请求后端() = runTest {
        val events = mutableListOf<String>()
        val account = RecordingAccount(Session("u-guest", guest = true), events)
        val auth = FakeAccountAuthApi(events)

        signOutAccount(auth, account)

        assertEquals(listOf("localSignOut"), events)
    }
}

/** 记录调用顺序的假账号（与生产一样先 delegate 后写本地状态）。 */
internal class RecordingAccount(
    initial: Session?,
    private val events: MutableList<String>,
) : com.echinese.core.data.api.AccountRepository {
    override val session = MutableStateFlow<Session?>(initial)
    override val goal = MutableStateFlow<LearningGoal?>(null)

    override suspend fun startGuest(): Session = error("unused")
    override suspend fun signIn(session: Session) = error("unused")
    override suspend fun saveGoal(goal: LearningGoal) = error("unused")

    override suspend fun signOut() {
        events += "localSignOut"
        session.value = null
    }
}

/** 假 AuthApi：只实现退出 / 注销，记录事件；可注入失败。 */
internal class FakeAccountAuthApi(
    private val events: MutableList<String>,
    private val signOutFailure: AuthException? = null,
    private val deleteFailure: AuthException? = null,
    private val dueAt: String? = "2027-01-15T00:00:00.000Z",
) : AuthApi {
    var deletedPassword: String? = null

    override suspend fun exchangeExternal(provider: String, idToken: String): Session = error("unused")

    override suspend fun registerPushToken(token: String, platform: String) = Unit

    override suspend fun signOut(session: Session) {
        signOutFailure?.let {
            events += "remoteSignOutFailed"
            throw it
        }
        events += "remoteSignOut"
    }

    override suspend fun deleteAccount(session: Session, currentPassword: String): String {
        deletedPassword = currentPassword
        deleteFailure?.let { throw it }
        events += "remoteDelete"
        return dueAt ?: throw AuthException(AuthError.Server)
    }
}
