package com.echinese.feature.account.onboarding

import com.echinese.core.model.route.Route

/** 登录后新手引导需要自动打开的页面。 */
enum class OnboardingStep { Goal }

/**
 * 登录后新手引导的纯状态机（不依赖 Compose，也不读仓库）。
 *
 * 规则：
 * - 每次登录（会话从空变为非空，或换了账号）重新开始；退出登录时重置；
 * - 本机没有学习进度时自动打开「目标设置」；目标页的「继续」会保存目标并直接进入课时播放器
 *   （播放快速测试卷），不再经过独立的快速测试页；
 * - 启动时已经登录（持久化的演示会话）但还没有进度时，继续走目标设置；
 * - 目标页每次登录只自动打开一次：用户关掉页面后不会反复弹，直到下一次登录。
 *
 * [top] 是当前导航栈顶：目标页已经打开时不重复压栈；用户停在其他二级页时也不打扰。
 */
class OnboardingGate(initialUserId: String? = null) {
    private var previousUserId: String? = initialUserId
    private var goalRequested = false

    fun next(userId: String?, hasProgress: Boolean, top: Route?): OnboardingStep? {
        if (userId == null) {
            reset()
            return null
        }
        if (previousUserId != userId) {
            reset()
            previousUserId = userId
        }
        // 已经有学习进度：不再进入引导，并标记目标已处理；
        // 这样同一会话里进度被清空（例如退出演示账号前）也不会突然弹回目标页。
        if (hasProgress) {
            goalRequested = true
            return null
        }
        when (top) {
            is Route.GoalRoute -> {
                goalRequested = true
                return null
            }

            // 快速测试页已删除：新的新手流程是「目标 → 课时播放器（快速测试卷）→ 结果页」，
            // 旧的 QuickCheckRoute 若还在栈顶，改为去目标页。
            is Route.QuickCheckRoute -> {
                if (!goalRequested) {
                    goalRequested = true
                    return OnboardingStep.Goal
                }
                return null
            }

            null -> Unit
            else -> return null
        }
        if (!goalRequested) {
            goalRequested = true
            return OnboardingStep.Goal
        }
        return null
    }

    private fun reset() {
        previousUserId = null
        goalRequested = false
    }
}
