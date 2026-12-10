package com.echinese.app.platform

import android.util.Log
import com.echinese.app.BuildConfig
import com.echinese.core.data.content.PerfLog

/**
 * 调试包的耗时日志（PF-1 ⑤）：统一 Log 标签 EchinesePerf，release 一行都不打。
 *
 * 壳在 BuildConfig.DEBUG 时才创建它；这里的判断是第二道保险，避免误把实现传进正式包时还打日志。
 * 只在主线程 / 后台协程里拼接短字符串，不采集堆栈，不影响低端机流畅度。
 */
class AndroidPerfLog : PerfLog {
    override fun log(message: String) {
        if (BuildConfig.DEBUG) Log.i(TAG, message)
    }

    private companion object {
        const val TAG = "EchinesePerf"
    }
}
