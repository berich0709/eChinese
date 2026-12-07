package com.echinese.feature.account.onboarding

import com.echinese.core.model.route.Route

/** 登录后新手引导需要自动打开的页面。 */
enum class OnboardingStep { Goal }

/**
 * 登录后新手引导的纯状态机（不依赖 Compose，也不读仓库）。
 *
 * 规则：
 * - 每次登录（会话从空变为非空，或换了账号）重新开始；退出登录时重置；
 * - 这个账号在本机还没有目标（`study.goal`）时自动打开「首次流程」的目标设置；目标页的「继续」
 *   会保存目标并直接进入课时播放器（播放快速测试卷），不再经过独立的快速测试页；
 * - 本机已有目标时直接进学习页（只有作答、没有目标也算新账号，仍走首次流程）；
 * - 启动时已经登录（持久化的演示会话）但还没有目标时，继续走目标设置；
 * - 目标页每次登录只自动打开一次：用户关掉页面后不会反复弹，直到下一次登录。
 *
 * [top] 是当前导航栈顶：目标页已经打开时不重复压栈；用户停在其他二级页时也不打扰。
 */
class OnboardingGate(initialUserId: String? = null) {
    private var previousUserId: String? = initialUserId
    private var goalRequested = false

    fun next(userId: String?, hasGoal: Boolean, top: Route?): OnboardingStep? {
        if (userId == null) {
            reset()
            return null
        }
        if (previousUserId != userId) {
            reset()
            previousUserId = userId
        }
        // 已经有目标：不再进入引导，并标记目标已处理；
        // 这样同一会话里目标被清空（例如退出演示账号前）也不会突然弹回目标页。
        if (hasGoal) {
            goalRequested = true
            return null
        }
        when (top) {
            is Route.GoalRoute -> {
                goalRequested = true
                return null
            }

            // 定级测试说明页（QuickCheckRoute）已经是正常二级页：用户在那里时不再重复打开目标页。
            is Route.QuickCheckRoute -> return null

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
