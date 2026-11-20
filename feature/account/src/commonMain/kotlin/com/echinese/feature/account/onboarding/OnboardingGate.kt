package com.echinese.feature.account.onboarding

import com.echinese.core.model.route.Route

/** 登录后新手引导需要自动打开的页面。 */
enum class OnboardingStep { Goal, QuickCheck }

/**
 * 登录后新手引导的纯状态机（不依赖 Compose，也不读仓库）。
 *
 * 规则：
 * - 每次登录（会话从空变为非空，或换了账号）重新开始；退出登录时重置；
 * - 本机没有学习进度时，先「目标设置」，再「快速测试」；有进度则直接进学习页；
 * - 启动时已经登录（持久化的演示会话）但还没有进度时，继续走目标设置；
 * - 同一步每次登录只自动打开一次：用户关掉页面后不会反复弹，直到下一次登录。
 *
 * [top] 是当前导航栈顶：目标 / 快速测试已经打开时不重复压栈；用户停在其他二级页时也不打扰。
 */
class OnboardingGate(initialUserId: String? = null) {
    private var previousUserId: String? = initialUserId
    private var goalRequested = false
    private var quickCheckRequested = false

    fun next(userId: String?, hasProgress: Boolean, top: Route?): OnboardingStep? {
        if (userId == null) {
            reset()
            return null
        }
        if (previousUserId != userId) {
            reset()
            previousUserId = userId
        }
        // 已经有学习进度：不再进入引导，并把两步都标记为已完成；
        // 这样同一会话里进度被清空（例如退出演示账号前）也不会突然弹回目标页。
        if (hasProgress) {
            goalRequested = true
            quickCheckRequested = true
            return null
        }
        when (top) {
            is Route.GoalRoute -> {
                goalRequested = true
                return null
            }

            is Route.QuickCheckRoute -> {
                goalRequested = true
                quickCheckRequested = true
                return null
            }

            null -> Unit
            else -> return null
        }
        if (!goalRequested) {
            goalRequested = true
            return OnboardingStep.Goal
        }
        if (!quickCheckRequested) {
            quickCheckRequested = true
            return OnboardingStep.QuickCheck
        }
        return null
    }

    private fun reset() {
        previousUserId = null
        goalRequested = false
        quickCheckRequested = false
    }
}
