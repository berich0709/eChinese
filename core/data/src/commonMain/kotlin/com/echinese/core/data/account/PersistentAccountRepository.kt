package com.echinese.core.data.account

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.study.ownerScopedKey
import com.echinese.core.model.EJson
import com.echinese.core.model.account.LearningGoal
import com.echinese.core.model.account.LocalOwner
import com.echinese.core.model.account.Session
import com.echinese.core.platform.api.MemorySecureStore
import com.echinese.core.platform.api.SecureStore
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
    /** 会话凭证的安全存储（REQ-001）；生产壳传 Keystore 实现，单测默认内存。 */
    private val secureStore: SecureStore = MemorySecureStore(),
) : AccountRepository {
    private val _session = MutableStateFlow(loadSession() ?: delegate.session.value)
    private val _goal = MutableStateFlow(readGoal() ?: delegate.goal.value)
    override val session: StateFlow<Session?> = _session.asStateFlow()
    override val goal: StateFlow<LearningGoal?> = _goal.asStateFlow()

    init {
        // 让 delegate 与本地保存的状态一致，再跟随 delegate 之后的变化
        _session.value?.let { s -> scope.launch { delegate.signIn(s) } }
        _goal.value?.let { g -> scope.launch { delegate.saveGoal(g) } }
        scope.launch {
            delegate.session.drop(1).collect { incoming ->
                if (incoming != _session.value) setSession(incoming)
            }
        }
    }

    override suspend fun startGuest(): Session {
        val session = delegate.startGuest()
        setSession(session)
        return session
    }

    override suspend fun signIn(session: Session) {
        val persisted = applySavedProfile(session)
        migrateGuestOnboardingIfEmpty(persisted)
        delegate.signIn(persisted)
        setSession(persisted)
    }

    /**
     * 只更新当前账号的会话资料（昵称、续期后的过期时间 / 凭证，REQ-002）：
     * 归属未变时只更新 `_session`、安全存储、脱敏 kv 与 `profile.name`，绝不触发 [onOwnerChanged]。
     */
    override suspend fun updateSession(session: Session) {
        val current = _session.value
        if (current == null || LocalOwner.of(current) != LocalOwner.of(session)) {
            signIn(session)
            return
        }
        _session.value = session
        persistSession(session)
        delegate.updateSession(session)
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
        persistSession(session)
        // 切到新账号的目标缓存：读这个 owner 自己保存的目标，没有时退回 delegate（服务端 / Mock 默认）。
        _goal.value = readGoal() ?: delegate.goal.value
        onOwnerChanged()
    }

    /**
     * 读取持久化会话（REQ-001）：
     * 1. kv 表只保存不含凭证的会话元数据；accessToken / refreshToken 从 [secureStore] 还原；
     * 2. 老版本 kv 里若仍残留明文 token，首次读取时自动迁移到 [secureStore] 并立刻擦除 kv 明文。
     */
    private fun loadSession(): Session? {
        val stored = read(KEY_SESSION, Session.serializer()) ?: return null
        val legacyAccess = stored.accessToken?.takeIf { it.isNotBlank() }
        val legacyRefresh = stored.refreshToken?.takeIf { it.isNotBlank() }
        if (legacyAccess != null || legacyRefresh != null) {
            if (legacyAccess != null) secureStore.put(KEY_SECURE_ACCESS_TOKEN, legacyAccess)
            if (legacyRefresh != null) secureStore.put(KEY_SECURE_REFRESH_TOKEN, legacyRefresh)
            db.kvQueries.put(
                KEY_SESSION,
                EJson.encodeToString(Session.serializer(), stored.copy(accessToken = null, refreshToken = null)),
            )
        }
        val token = secureStore.get(KEY_SECURE_ACCESS_TOKEN)
        val refresh = secureStore.get(KEY_SECURE_REFRESH_TOKEN)
        return stored.copy(accessToken = token, refreshToken = refresh)
    }

    /** 持久化会话：凭证写 [secureStore]，kv 表只写置空凭证后的 JSON；退出登录同步清除 [secureStore]。 */
    private fun persistSession(session: Session?) {
        if (session == null) {
            db.kvQueries.remove(KEY_SESSION)
            secureStore.remove(KEY_SECURE_ACCESS_TOKEN)
            secureStore.remove(KEY_SECURE_REFRESH_TOKEN)
            return
        }
        val access = session.accessToken?.takeIf { it.isNotBlank() }
        if (access != null) secureStore.put(KEY_SECURE_ACCESS_TOKEN, access)
        else secureStore.remove(KEY_SECURE_ACCESS_TOKEN)
        val refresh = session.refreshToken?.takeIf { it.isNotBlank() }
        if (refresh != null) secureStore.put(KEY_SECURE_REFRESH_TOKEN, refresh)
        else secureStore.remove(KEY_SECURE_REFRESH_TOKEN)

        val scrubbed = session.copy(accessToken = null, refreshToken = null)
        db.kvQueries.put(KEY_SESSION, EJson.encodeToString(Session.serializer(), scrubbed))
        val name = session.displayName?.trim().orEmpty()
        if (!session.guest && name.isNotEmpty()) {
            db.kvQueries.put(ownerScopedKey(session.userId, KEY_PROFILE_NAME), name)
        }
    }

    /** 保留用户在本机编辑过的昵称（如服务端续期返回空昵称时自动回填）。 */
    private fun applySavedProfile(session: Session): Session {
        if (session.guest) return session
        val savedName = db.kvQueries.get(ownerScopedKey(session.userId, KEY_PROFILE_NAME))
            .executeAsOneOrNull()
            ?.trim()
            .orEmpty()
        return if (session.displayName.isNullOrBlank() && savedName.isNotEmpty()) {
            session.copy(displayName = savedName)
        } else {
            session
        }
    }

    /** 游客完成 3 目的选择与定级后再登录/注册时，若新账号名下尚无目标，自动承接游客目标与定级结果。 */
    private fun migrateGuestOnboardingIfEmpty(session: Session) {
        if (session.guest || session.userId.isBlank()) return
        val userGoalKey = ownerScopedKey(session.userId, STUDY_KEY_GOAL)
        if (db.kvQueries.get(userGoalKey).executeAsOneOrNull() != null) return
        val guestGoal = db.kvQueries.get(STUDY_KEY_GOAL).executeAsOneOrNull() ?: return
        db.kvQueries.put(userGoalKey, guestGoal)
        val userPlacementKey = ownerScopedKey(session.userId, STUDY_KEY_PLACEMENT)
        if (db.kvQueries.get(userPlacementKey).executeAsOneOrNull() == null) {
            db.kvQueries.get(STUDY_KEY_PLACEMENT).executeAsOneOrNull()?.let { guestPlacement ->
                db.kvQueries.put(userPlacementKey, guestPlacement)
            }
        }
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
        const val KEY_SECURE_ACCESS_TOKEN = "session.access_token"
        const val KEY_SECURE_REFRESH_TOKEN = "session.refresh_token"
        const val KEY_GOAL = "goal"
        const val KEY_PROFILE_NAME = "profile.name"
        const val STUDY_KEY_GOAL = "study.goal"
        const val STUDY_KEY_PLACEMENT = "study.placement"
    }
}
