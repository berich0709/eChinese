package com.echinese.app

import android.app.Application
import android.os.Build
import com.echinese.app.platform.MediaInfra
import com.tencent.bugly.crashreport.CrashReport
import java.io.File

/**
 * Application（Z-11）：第三方 SDK 只放在 androidApp，Bugly 在进程启动时尽早初始化。
 *
 * BUGLY_APP_ID 来自 local.properties / 环境变量，空串（本机开发、演示包没配）时完全不初始化 Bugly，
 * 崩溃只写 AndroidCrashReporter 的本地记录；MainActivity 里的 BuglyCrashReporter 同样按这个值关闭上报。
 */
class EchineseApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // 音视频基础设施（sop/26）：整个进程只建一次 SimpleCache，播放与离线预取共用；顺便清理旧版缓存目录。
        MediaInfra.get(this)
        initBugly()
    }

    private fun initBugly() {
        val appId = BuildConfig.BUGLY_APP_ID
        if (appId.isBlank()) return
        val debug = BuildConfig.DEBUG
        val versionName = readVersionName()
        val uploadProcess = isMainProcess()
        CrashReport.initCrashReport(
            this,
            appId,
            debug,
            CrashReport.UserStrategy(this).apply {
                appVersion = versionName
                appChannel = if (debug) CHANNEL_DEV else CHANNEL_RELEASE
                // 多进程时只在主进程上报（目前 App 只有主进程；按官方推荐用进程名判断）。
                isUploadProcess = uploadProcess
            },
        )
    }

    @Suppress("DEPRECATION")
    private fun readVersionName(): String =
        runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull().orEmpty()

    /** API 28+ 用 Application.getProcessName()；更低版本读 /proc/self/cmdline。读不到时按主进程处理。 */
    private fun isMainProcess(): Boolean {
        val process = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Application.getProcessName()
        } else {
            runCatching { File("/proc/self/cmdline").readText().substringBefore('\u0000') }.getOrNull()
        }
        return process.isNullOrBlank() || process == packageName
    }

    private companion object {
        const val CHANNEL_DEV = "dev"
        const val CHANNEL_RELEASE = "release"
    }
}
