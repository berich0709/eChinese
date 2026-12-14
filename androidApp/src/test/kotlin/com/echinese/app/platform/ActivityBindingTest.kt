package com.echinese.app.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** P0-1：进程内唯一的当前 Activity 绑定；解绑后不保留已销毁的实例，旧实例不会清掉新实例。 */
class ActivityBindingTest {

    @Test
    fun `P0-1 绑定后可取当前 Activity 解绑后清空`() {
        val binding = ActivityBinding<String>()
        val bound = mutableListOf<String>()
        val unbound = mutableListOf<String>()
        binding.onBind { bound += it }
        binding.onUnbind { unbound += it }
        assertNull(binding.current)

        binding.bind("activity-1")
        assertEquals("activity-1", binding.current)
        assertEquals(listOf("activity-1"), bound)

        binding.unbind("activity-1")
        assertNull(binding.current)
        assertEquals(listOf("activity-1"), unbound)

        // 重复解绑 / 解绑不匹配的实例都无副作用。
        binding.unbind("activity-1")
        binding.unbind("other")
        assertNull(binding.current)
        assertEquals(listOf("activity-1"), unbound)
    }

    @Test
    fun `P0-1 旧 Activity 销毁不会清掉新绑定的 Activity`() {
        val binding = ActivityBinding<String>()
        val unbound = mutableListOf<String>()
        binding.onUnbind { unbound += it }

        binding.bind("old")
        binding.bind("new")
        binding.unbind("old")

        assertEquals("new", binding.current)
        assertEquals(listOf("old"), unbound, "替换绑定时先释放旧 Activity 的资源")
    }
}
