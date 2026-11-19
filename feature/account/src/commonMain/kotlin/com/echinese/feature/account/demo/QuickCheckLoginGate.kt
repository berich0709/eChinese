package com.echinese.feature.account.demo

/**
 * 登录后是否自动进入快速水平测试的纯状态机（不依赖 Compose，也不读仓库）。
 *
 * 规则：只有「会话从空变为非空」这一次变化、并且本机没有保存的学习进度时返回 true；
 * 同一次登录只返回一次 true。退出登录后重置，下一次登录可以再次触发。
 *
 * [initialUserId] 是 App 首次组合时已经存在的会话：启动即登录（持久化会话）不算一次登录，
 * 所以不会自动进入快速测试。
 */
class QuickCheckLoginGate(initialUserId: String? = null) {
    private var previousUserId: String? = initialUserId
    private var startedForThisLogin = false

    fun shouldOpen(userId: String?, hasProgress: Boolean): Boolean {
        if (userId == null) {
            previousUserId = null
            startedForThisLogin = false
            return false
        }
        val justLoggedIn = previousUserId == null
        val open = justLoggedIn && !hasProgress && !startedForThisLogin
        if (open) startedForThisLogin = true
        previousUserId = userId
        return open
    }
}
