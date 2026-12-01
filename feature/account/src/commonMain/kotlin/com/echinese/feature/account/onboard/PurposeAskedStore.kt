package com.echinese.feature.account.onboard

import com.echinese.core.data.db.EchineseDb

/**
 * 老用户补问学习目的「只问一次」的本地记录（kv 键 onboarding/purpose_asked）。
 *
 * 补问页显示之前先记一笔：用户选过目的（Goal.purposes 非空）或跳过之后都不再问。
 * 有数据库时持久化（重启、重新登录都不再问）；没有数据库时（截图测试、预览）退回内存版。
 * 与 OnboardingStore 分开：欢迎页的 onboarding/done 和「补问目的」是两件事，互不影响。
 */
interface PurposeAskedStore {
    suspend fun asked(): Boolean

    /** 记下已经问过；重复调用没有副作用。 */
    suspend fun markAsked()
}

/** 有数据库时持久化 onboarding/purpose_asked。 */
class DbPurposeAskedStore(private val db: EchineseDb) : PurposeAskedStore {
    override suspend fun asked(): Boolean = db.kvQueries.get(KEY).executeAsOneOrNull() == ASKED

    override suspend fun markAsked() {
        db.kvQueries.put(KEY, ASKED)
    }
}

/** 没有数据库时（截图测试、预览）用的内存版本。 */
class MemoryPurposeAskedStore(initial: Boolean = false) : PurposeAskedStore {
    private var value = initial

    override suspend fun asked(): Boolean = value

    override suspend fun markAsked() {
        value = true
    }
}

/** 有数据库时持久化，没有时退回内存版（与设置、会话的降级方式一致）。 */
fun createPurposeAskedStore(db: EchineseDb?): PurposeAskedStore =
    if (db != null) DbPurposeAskedStore(db) else MemoryPurposeAskedStore()

private const val KEY = "onboarding/purpose_asked"
private const val ASKED = "1"
