package com.echinese.core.data.account

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.study.ownerScopedKey
import com.echinese.core.model.EJson
import com.echinese.core.model.account.LearningGoal
import com.echinese.core.model.account.LocalOwner
import com.echinese.core.model.account.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * 登录状态与学习目标的本地持久化：包一层 [delegate]（Mock 或以后的真实账号仓库），
 * 会话以 JSON 存在 kv 表（键 session，整机一份），重启 App 后仍是登录状态；退出登录清除。
 * delegate 自己改了会话（例如加入班级后带上机构）也会同步写库。
 *
 * 会话是整机一份（同一时刻只有一个登录账号）；目标跟着本机学习数据的归属走：
 * 游客用不带前缀的 `goal`，登录账号用 `u/<owner>/goal`，换账号时切到新账号自己的目标。
 * 归属变化后调用并等待 [onOwnerChanged]，让按 owner 读写的研究仓库立即刷新（不必等下一次写入）；
 * 挂起实现可以在数据层调度器上完成刷新，串行调用方（登录 / 登出）会等它完成（P1-13）。
 */
class PersistentAccountRepository(
    private val db: EchineseDb,
    private val delegate: AccountRepository,
    scope: CoroutineScope,
    /** 本机学习数据归属（[LocalOwner]）变化后的回调；挂起实现可在数据层调度器上刷新后返回。 */
    private val onOwnerChanged: suspend () -> Unit = {},
) : AccountRepository {
    private val _session = MutableStateFlow(read(KEY_SESSION, Session.serializer()) ?: delegate.session.value)
    private val _goal = MutableStateFlow(readGoal() ?: delegate.goal.value)
    override val session: StateFlow<Session?> = _session.asStateFlow()
    override val goal: StateFlow<LearningGoal?> = _goal.asStateFlow()

    init {
        // 让 delegate 与本地保存的状态一致，再跟随 delegate 之后的变化
        _session.value?.let { s -> scope.launch { delegate.signIn(s) } }
        _goal.value?.let { g -> scope.launch { delegate.saveGoal(g) } }
        scope.launch { delegate.session.drop(1).collect { setSession(it) } }
    }

    override suspend fun startGuest(): Session {
        val session = delegate.startGuest()
        setSession(session)
        return session
    }

    override suspend fun signIn(session: Session) {
        delegate.signIn(session)
        setSession(session)
    }

    override suspend fun signOut() {
        delegate.signOut()
        setSession(null)
    }

    override suspend fun saveGoal(goal: LearningGoal) {
        delegate.saveGoal(goal)
        _goal.value = goal
        db.kvQueries.put(goalKey(), EJson.encodeToString(LearningGoal.serializer(), goal))
    }

    private suspend fun setSession(session: Session?) {
        _session.value = session
        if (session == null) db.kvQueries.remove(KEY_SESSION)
        else db.kvQueries.put(KEY_SESSION, EJson.encodeToString(Session.serializer(), session))
        // 切到新账号的目标缓存：读这个 owner 自己保存的目标，没有时退回 delegate（服务端 / Mock 默认）。
        _goal.value = readGoal() ?: delegate.goal.value
        onOwnerChanged()
    }

    private fun readGoal(): LearningGoal? = read(goalKey(), LearningGoal.serializer())

    /** 目标的 kv 键按当前会话的 [LocalOwner] 区分；游客沿用老键 `goal`。 */
    private fun goalKey(): String = ownerScopedKey(LocalOwner.of(_session.value), KEY_GOAL)

    private fun <T> read(key: String, serializer: kotlinx.serialization.KSerializer<T>): T? {
        val raw = db.kvQueries.get(key).executeAsOneOrNull() ?: return null
        return runCatching { EJson.decodeFromString(serializer, raw) }.getOrNull()
    }

    private companion object {
        const val KEY_SESSION = "session"
        const val KEY_GOAL = "goal"
    }
}
