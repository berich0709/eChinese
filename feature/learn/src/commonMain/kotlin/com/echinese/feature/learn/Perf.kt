package com.echinese.feature.learn

import androidx.compose.runtime.staticCompositionLocalOf
import com.echinese.core.data.content.NoopPerfLog
import com.echinese.core.data.content.PerfLog

/**
 * 学习页的耗时日志出口（PF-1 ⑤）。壳在根 [com.echinese.shell.App] 里提供 graph 的实现；
 * 截图测试 / 预览 / 单测没有提供时用 [NoopPerfLog]，不打日志。
 */
val LocalPerfLog = staticCompositionLocalOf<PerfLog> { NoopPerfLog }
