package com.echinese.app.platform

import android.util.Log
import com.echinese.app.BuildConfig
import com.echinese.core.data.net.NetDiagnostics

/**
 * 调试包的脱敏网络单行日志（REQ-026）：统一 Log 标签 EchineseNet，release 一行都不打。
 *
 * 在 EchineseApp.onCreate() 调试构建时调用 [install] 挂上 [NetDiagnostics.sink]；
 * 即使误调用，BuildConfig.DEBUG 二次保护确保正式包保持静默。
 */
object AndroidNetLog {
    private const val TAG = "EchineseNet"

    fun install() {
        if (BuildConfig.DEBUG) {
            NetDiagnostics.sink = { line -> Log.i(TAG, line) }
        }
    }
}
