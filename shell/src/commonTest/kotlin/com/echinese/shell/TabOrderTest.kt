package com.echinese.shell

import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.study.Purpose
import kotlin.test.Test
import kotlin.test.assertEquals

/** RV-01：Tab 顺序按主学习目的取 AppConfig.tabsByPurpose，没有该目的时退回 tabs。 */
class TabOrderTest {
    @Test
    fun 主目的选择对应的Tab顺序() {
        val config = AppConfig()

        assertEquals(config.tabsByPurpose[Purpose.EXAM], tabOrderFor(config, emptyList()))
        assertEquals(config.tabsByPurpose[Purpose.WORK], tabOrderFor(config, listOf(Purpose.WORK)))
        assertEquals(
            config.tabsByPurpose[Purpose.HERITAGE],
            tabOrderFor(config, listOf("server_new", Purpose.HERITAGE)),
        )
        assertEquals(config.tabsByPurpose[Purpose.EXAM], tabOrderFor(config, listOf("server_new")))
    }

    @Test
    fun 配置没有该目的时退回默认tabs() {
        val config = AppConfig().copy(
            tabs = listOf("learn", "me"),
            tabsByPurpose = mapOf(Purpose.WORK to listOf("learn", "exam")),
        )

        assertEquals(listOf("learn", "exam"), tabOrderFor(config, listOf(Purpose.WORK)))
        assertEquals(listOf("learn", "me"), tabOrderFor(config, listOf(Purpose.HERITAGE)))
        // 未知目的按 exam 处理；配置里没有 exam 的路线时同样退回 tabs。
        assertEquals(listOf("learn", "me"), tabOrderFor(config, listOf("server_new")))
    }

    @Test
    fun 服务端改成空配置时Tab列表仍可回退() {
        val config = AppConfig().copy(tabsByPurpose = emptyMap())

        assertEquals(config.tabs, tabOrderFor(config, listOf(Purpose.EXAM)))
    }
}
