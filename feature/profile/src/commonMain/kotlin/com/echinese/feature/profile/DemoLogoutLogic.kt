package com.echinese.feature.profile

import androidx.compose.runtime.staticCompositionLocalOf
import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.LocalProgress
import com.echinese.core.model.account.Session

/** 演示账号的固定 userId（与 feature:account 的 DemoAccountProvider 一致）。 */
internal const val DEMO_USER_ID = "u-demo"

/**
 * 当前会话是不是演示账号。只有演示账号退出时才需要让用户选择保存 / 清空本机进度，
 * 其他账号（手机号、邮箱、机构）保持直接退出。
 */
internal fun isDemoAccount(session: Session?): Boolean = session?.userId == DEMO_USER_ID

/**
 * 演示账号退出：保存进度时只退出登录；不保存时先清空本机学习数据再退出（界面语言等设置由
 * [LocalProgress.clear] 的契约保留，这里不碰 settings）。
 */
internal suspend fun signOutDemo(
    localProgress: LocalProgress?,
    account: AccountRepository,
    saveProgress: Boolean,
) {
    if (!saveProgress) localProgress?.clear()
    account.signOut()
}

/**
 * 把 AppGraph.localProgress 提供给「我的」Tab。Tab 由 shell 注册，不能改 ProfileTab 的注册行
 * （Plugins.kt 只允许新增行），所以用 CompositionLocal 注入；截图测试和单测可以传 null。
 */
val LocalAppProgress = staticCompositionLocalOf<LocalProgress?> { null }
