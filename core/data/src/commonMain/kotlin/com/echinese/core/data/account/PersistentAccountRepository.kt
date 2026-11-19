package com.echinese.core.data.account

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.model.EJson
import com.echinese.core.model.account.LearningGoal
import com.echinese.core.model.account.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * 登录状态与学习目标的本地持久化：包一层 [delegate]（Mock 或以后的真实账号仓库），
 * 会话和目标以 JSON 存在 kv 表（键 session / goal），重启 App 后仍是登录状态；退出登录清除。
 * delegate 自己改了会话（例如加入班级后带上机构）也会同步写库。
 */
class PersistentAccountRepository(
    private val db: EchineseDb,
    private val delegate: AccountRepository,
    scope: CoroutineScope,
) : AccountRepository {
    private val _session = MutableStateFlow(read(KEY_SESSION, Session.serializer()) ?: delegate.session.value)
    private val _goal = MutableStateFlow(read(KEY_GOAL, LearningGoal.serializer()) ?: delegate.goal.value)
    override val session: StateFlow<Session?> = _session.asStateFlow()
    override val goal: StateFlow<LearningGoal?> = _goal.asStateFlow()

    init {
        // 让 delegate 与本地保存的状态一致，再跟随 delegate 之后的变化
        _session.value?.let { s -> scope.launch { delegate.signIn(s) } }
        _goal.value?.let { g -> scope.launch { delegate.saveGoal(g) } }
        scope.launch { delegate.session.drop(1).collect { setSession(it) } }
    }

    override suspend fun startGuest(): Session = delegate.startGuest().also(::setSession)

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
        db.kvQueries.put(KEY_GOAL, EJson.encodeToString(LearningGoal.serializer(), goal))
    }

    private fun setSession(session: Session?) {
        _session.value = session
        if (session == null) db.kvQueries.remove(KEY_SESSION)
        else db.kvQueries.put(KEY_SESSION, EJson.encodeToString(Session.serializer(), session))
    }

    private fun <T> read(key: String, serializer: kotlinx.serialization.KSerializer<T>): T? {
        val raw = db.kvQueries.get(key).executeAsOneOrNull() ?: return null
        return runCatching { EJson.decodeFromString(serializer, raw) }.getOrNull()
    }

    private companion object {
        const val KEY_SESSION = "session"
        const val KEY_GOAL = "goal"
    }
}
