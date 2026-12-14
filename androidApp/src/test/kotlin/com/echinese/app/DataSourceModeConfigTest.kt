package com.echinese.app

import com.echinese.shell.DataSourceMode
import kotlin.test.Test
import kotlin.test.assertEquals

/** P0-2：发布包默认 DATA_MODE=real；只认 demo / real，其余值按 real（避免误发演示权益）。 */
class DataSourceModeConfigTest {

    @Test
    fun `P0-2 release 配置 real 解析为 Real`() {
        assertEquals(DataSourceMode.Real, dataSourceModeFrom("real"))
    }

    @Test
    fun `P0-2 只认 demo 与 real 其他取值一律按 Real`() {
        assertEquals(DataSourceMode.Demo, dataSourceModeFrom("demo"))
        assertEquals(DataSourceMode.Demo, dataSourceModeFrom(" demo "))
        for (raw in listOf("", "  ", "release", "prod", "Demo", "DEMO", "REAL", "unknown")) {
            assertEquals(DataSourceMode.Real, dataSourceModeFrom(raw), "DATA_MODE=$raw 应按 real")
        }
    }
}
