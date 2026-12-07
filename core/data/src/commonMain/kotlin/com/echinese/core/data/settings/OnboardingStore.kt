package com.echinese.core.data.settings

import app.cash.sqldelight.Query
import com.echinese.core.data.db.EchineseDb
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 新手引导是否已经看过（kv 键 onboarding/done）。
 *
 * 只记「欢迎页已经离开」这一件事：界面语言、登录、目标、快速测试的下一步都由各自的数据决定，
 * 不重复记录。第一次启动没有这个键，引导结束后写入；之后启动直接进入学习页。
 * 退出登录后 [reset] 清掉标记，App 回到欢迎页。
 */
interface OnboardingStore {
    val done: StateFlow<Boolean>

    /** 写 onboarding/done；重复调用没有副作用。 */
    suspend fun complete()

    /** 清掉 onboarding/done（退出登录回欢迎页）；重复调用没有副作用。 */
    suspend fun reset()
}

/** 有数据库时持久化 onboarding/done；同一个实例写入或清除后 [done] 立即跟着变。 */
class DbOnboardingStore(private val db: EchineseDb) : OnboardingStore {
    private val query = db.kvQueries.get(KEY)
    private val _done = MutableStateFlow(isDone())
    override val done: StateFlow<Boolean> = _done.asStateFlow()

    private val listener = object : Query.Listener {
        override fun queryResultsChanged() {
            _done.value = isDone()
        }
    }

    init {
        query.addListener(listener)
    }

    override suspend fun complete() {
        db.kvQueries.put(KEY, DONE_VALUE)
        _done.value = true
    }

    override suspend fun reset() {
        db.kvQueries.remove(KEY)
        _done.value = false
    }

    private fun isDone(): Boolean = query.executeAsOneOrNull() == DONE_VALUE

    private companion object {
        const val KEY = "onboarding/done"
        const val DONE_VALUE = "1"
    }
}

/** 没有数据库时（截图测试、预览）用的内存版本；App 与欢迎页共享同一个实例。 */
class MemoryOnboardingStore(initial: Boolean = false) : OnboardingStore {
    private val _done = MutableStateFlow(initial)
    override val done: StateFlow<Boolean> = _done.asStateFlow()

    override suspend fun complete() {
        _done.value = true
    }

    override suspend fun reset() {
        _done.value = false
    }
}

/** 有数据库时持久化，没有时退回内存版（与设置、会话的降级方式一致）。 */
fun createOnboardingStore(db: EchineseDb?): OnboardingStore =
    if (db != null) DbOnboardingStore(db) else MemoryOnboardingStore()
