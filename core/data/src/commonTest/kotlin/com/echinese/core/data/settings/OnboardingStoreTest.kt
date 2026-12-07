package com.echinese.core.data.settings

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** AU-4：退出登录清掉「首次欢迎已完成」标记，App 才能回到欢迎页。 */
class OnboardingStoreTest {
    @Test
    fun 完成欢迎引导与退出清除状态() = runTest {
        val store = MemoryOnboardingStore()
        assertFalse(store.done.value)

        store.complete()
        assertTrue(store.done.value)

        store.reset()
        assertFalse(store.done.value)
        // 重复清除没有副作用。
        store.reset()
        assertFalse(store.done.value)
    }
}
