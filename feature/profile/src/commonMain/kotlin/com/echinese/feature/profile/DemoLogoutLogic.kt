package com.echinese.feature.profile

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.DemoDataTools
import com.echinese.core.model.account.Session

/** 演示账号的固定 userId（与 feature:account 的 DemoAccountProvider 一致）。 */
internal const val DEMO_USER_ID = "u-demo"

/**
 * 当前会话是不是演示账号。只有演示账号退出时才需要让用户选择保存 / 清空本机进度，
 * 其他账号（手机号、邮箱、机构）保持直接退出。
 */
internal fun isDemoAccount(session: Session?): Boolean = session?.userId == DEMO_USER_ID

/**
 * 演示账号退出：保存进度时只退出登录；不保存时先清空本机学习记录（目标、作答、课进度、快照、收藏、成绩），
 * 界面语言等设置保留。
 */
internal suspend fun signOutDemo(
    demo: DemoDataTools?,
    account: AccountRepository,
    saveProgress: Boolean,
) {
    if (!saveProgress) demo?.clearAll()
    account.signOut()
}
