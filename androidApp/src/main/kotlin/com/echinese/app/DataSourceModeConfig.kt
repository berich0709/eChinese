package com.echinese.app

import com.echinese.shell.DataSourceMode

/**
 * P0-2：把构建参数 DATA_MODE（local.properties / 环境变量）解析成 [DataSourceMode]。
 *
 * 只认 `demo` / `real`（忽略首尾空白）；其他取值（含空串、大小写不符）一律按 [DataSourceMode.Real]，
 * 避免发布包因为配置写错而悄悄发放演示权益。debug 默认 demo、release 默认 real 由构建脚本填默认值。
 */
internal fun dataSourceModeFrom(value: String): DataSourceMode =
    if (value.trim() == DEMO_MODE_VALUE) DataSourceMode.Demo else DataSourceMode.Real

private const val DEMO_MODE_VALUE: String = "demo"
