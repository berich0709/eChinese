package com.echinese.app

import android.app.Application
import android.os.Build
import androidx.activity.ComponentActivity
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.echinese.app.platform.ActivityBinding
import com.echinese.app.platform.AndroidAudioPlayer
import com.echinese.app.platform.AndroidAvatarPicker
import com.echinese.app.platform.AndroidCrashReporter
import com.echinese.app.platform.AndroidDevice
import com.echinese.app.platform.AndroidHaptics
import com.echinese.app.platform.AndroidLinks
import com.echinese.app.platform.AndroidMediaCache
import com.echinese.app.platform.AndroidNetLog
import com.echinese.app.platform.AndroidPerfLog
import com.echinese.app.platform.AndroidRecorder
import com.echinese.app.platform.AndroidSecureStore
import com.echinese.app.platform.AndroidReminders
import com.echinese.app.platform.AndroidShare
import com.echinese.app.platform.AndroidSocialSignIn
import com.echinese.app.platform.AndroidSounds
import com.echinese.app.platform.AndroidVideoEngine
import com.echinese.app.platform.BuglyCrashReporter
import com.echinese.app.platform.MediaInfra
import com.echinese.app.platform.productionPlatformServices
import com.echinese.app.push.createPushService
import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.LearnBundle
import com.echinese.core.data.content.NoopPerfLog
import com.echinese.core.data.db.DB_NAME
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.net.ApiAuth
import com.echinese.shell.AppGraph
import com.tencent.bugly.crashreport.CrashReport
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.io.IOException

/**
 * Application（Z-11）：第三方 SDK 只放在 androidApp，Bugly 在进程启动时尽早初始化。
 *
 * P0-1：只依赖 applicationContext 的平台服务与 [AppGraph] 在 Application 创建，整个进程只有一份；
 * Activity 重建（字号 / 语言 / density / 转屏以外的配置变化）不会再产生第二份后台任务与网络客户端。
 * 需要 Activity 的服务（录音权限、社交登录、分享、通知权限 launcher、推送权限）通过
 * [activityBinding] 取当前 Activity，MainActivity onCreate 绑定、onDestroy 解绑。
 *
 * BUGLY_APP_ID 来自 local.properties / 环境变量，空串（本机开发、演示包没配）时完全不初始化 Bugly，
 * 崩溃只写 AndroidCrashReporter 的本地记录；BuglyCrashReporter 同样按这个值关闭上报。
 */
class EchineseApp : Application() {
    /** P0-1：进程内唯一的「当前 Activity」绑定；Activity onCreate 绑定、onDestroy 解绑。 */
    val activityBinding = ActivityBinding<ComponentActivity>()

    /** P0-1：进程内只有一个 AppGraph；close() 留给单测与将来的多进程场景。 */
    lateinit var graph: AppGraph
        private set

    /** MainActivity 直接使用的具体服务（语言镜像、调试面板、切后台暂停视频）。 */
    internal lateinit var reminders: AndroidReminders
        private set
    internal lateinit var localCrash: AndroidCrashReporter
        private set
    internal lateinit var video: AndroidVideoEngine
        private set

    override fun onCreate() {
        super.onCreate()
        // JPush :pushcore 等子进程不初始化 AppGraph / SQLite / SimpleCache，避免多进程双发启动请求与缓存锁冲突。
        if (!isMainProcess()) return
        // REQ-026：调试包开启脱敏单行网络日志（tag EchineseNet），正式包一行不打。
        if (BuildConfig.DEBUG) AndroidNetLog.install()
        // 音视频基础设施（sop/26）：整个进程只建一次 SimpleCache，播放与离线预取共用；顺便清理旧版缓存目录。
        val media = MediaInfra.get(this)
        initBugly()
        graph = buildGraph()
        val apiBase = BuildConfig.API_BASE_URL.trimEnd('/')
        if (apiBase.isNotEmpty()) {
            media.authHeaderProvider = { url ->
                if (url.startsWith("$apiBase/v1/exam/attempts/")) {
                    ApiAuth.bearerHeader(graph.repos.account.session.value)
                } else {
                    null
                }
            }
        }
    }

    private fun buildGraph(): AppGraph {
        val media = MediaInfra.get(this)
        localCrash = AndroidCrashReporter(this)
        // BUGLY_APP_ID 为空时不初始化 Bugly，只保留本地崩溃记录（演示包 / 本机开发）。
        val crash = BuglyCrashReporter(localCrash, enabled = BuildConfig.BUGLY_APP_ID.isNotBlank())
        val device = AndroidDevice(this)
        val audio = AndroidAudioPlayer(this, media)
        val recorder = AndroidRecorder(this, activityBinding)
        val sounds = AndroidSounds(this)
        val haptics = AndroidHaptics(this)
        reminders = AndroidReminders(this, activityBinding)
        val share = AndroidShare(this, activityBinding)
        val links = AndroidLinks(this, activityBinding)
        val social = AndroidSocialSignIn(activityBinding, crash)
        val mediaCache = AndroidMediaCache(this, media)
        val avatarPicker = AndroidAvatarPicker(this, activityBinding)
        video = AndroidVideoEngine(this, media)
        val push = createPushService(this, activityBinding)
        return AppGraph(
            // P0-3：生产壳的每个平台服务都显式给出正式实现（扫码 / 埋点用明确禁用的安全实现），
            // 不再从 core:platform 的测试替身起步。
            productionPlatformServices(
                audio = audio,
                recorder = recorder,
                device = device,
                crash = crash,
                sounds = sounds,
                haptics = haptics,
                clock = { System.currentTimeMillis() },
                reminders = reminders,
                share = share,
                links = links,
                social = social,
                push = push,
                media = mediaCache,
                // REQ-001：会话凭证用 Keystore AES/GCM 加密保存，kv 表里不再有明文 token。
                secureStore = AndroidSecureStore(this),
                avatarPicker = avatarPicker,
            ),
            // P0-2：发布模式由构建参数 DATA_MODE 决定（debug 默认 demo、release 默认 real；不认识按 real）。
            mode = dataSourceModeFrom(BuildConfig.DATA_MODE),
            driver = AndroidSqliteDriver(EchineseDb.Schema, applicationContext, DB_NAME),
            // API_BASE_URL 为空时整套走 Mock；配了就走自有后端（sop/22），Origin 用于写请求的 CSRF 校验。
            apiConfig = ApiConfig(BuildConfig.API_BASE_URL, BuildConfig.API_ORIGIN),
            // 选课表（docs/sop/24）：按「级别/目的」挂后端课程，local.properties 的 COURSE_SLOTS。
            courseSlots = BuildConfig.COURSE_SLOTS,
            // PF-2：安装包里已有的课程（assets/learn-bundle/，tools/content/bundle.py 生成）；第一次打开直接读。
            bundle = learnBundle(),
            // PF-1 ⑤：调试包把学习页 / 内容缓存耗时打到 Logcat（tag EchinesePerf），release 完全不打。
            perfLog = if (BuildConfig.DEBUG) AndroidPerfLog() else NoopPerfLog,
            // P1-13：数据层的 SQLite / 缓存读写放 IO 线程，主线程不做数据库 IO。
            ioDispatcher = Dispatchers.IO,
        )
    }

    /** 安装包里的课程文件；没有打包（没配服务器 / 构建时未联网）时返回 null，App 退回缓存 / 网络。 */
    private fun learnBundle(): LearnBundle = LearnBundle { path ->
        try {
            assets.open("learn-bundle/$path").use { it.readBytes().decodeToString() }
        } catch (_: IOException) {
            null
        }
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
