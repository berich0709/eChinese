package com.echinese.feature.account.onboarding

import androidx.compose.runtime.staticCompositionLocalOf
import com.echinese.core.data.settings.OnboardingStore

/**
 * 新手引导状态（onboarding/done）由 App 在根部提供，欢迎页和 App 共享同一个实例：
 * 欢迎页点「开始」写入后 App 立即切换到登录页，不需要重新读仓库。
 *
 * 没有提供时（单独的截图测试）欢迎页退回一份内存状态，页面仍可渲染。
 */
val LocalOnboardingStore = staticCompositionLocalOf<OnboardingStore?> { null }
