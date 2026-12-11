package com.echinese.app

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.echinese.app.platform.AndroidAudioPlayer
import com.echinese.app.platform.AndroidCrashReporter
import com.echinese.app.platform.AndroidDevice
import com.echinese.app.platform.AndroidHaptics
import com.echinese.app.platform.AndroidLinks
import com.echinese.app.platform.AndroidMediaCache
import com.echinese.app.platform.AndroidPerfLog
import com.echinese.app.platform.AndroidRecorder
import com.echinese.app.platform.AndroidSounds
import com.echinese.app.platform.AndroidReminders
import com.echinese.app.platform.AndroidShare
import com.echinese.app.platform.AndroidSocialSignIn
import com.echinese.app.platform.AndroidVideoEngine
import com.echinese.app.platform.BuglyCrashReporter
import com.echinese.app.platform.MediaInfra
import com.echinese.app.platform.ReminderNotification
import com.echinese.app.push.EXTRA_PUSH_ROUTE
import com.echinese.app.push.createPushService
import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.LearnBundle
import com.echinese.core.data.content.NoopPerfLog
import com.echinese.core.data.db.DB_NAME
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.designsystem.components.video.LocalVideoFullscreenController
import com.echinese.core.designsystem.components.video.VideoFullscreenController
import com.echinese.core.designsystem.slot.LocalVideoEngine
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.feature.profile.LocalProfileDebugInfo
import com.echinese.feature.profile.ProfileDebugInfo
import com.echinese.engine.step.kit.FeedbackCues
import com.echinese.engine.step.kit.LocalFeedbackCues
import com.echinese.shell.App
import com.echinese.shell.AppGraph
import com.echinese.shell.DataSourceMode
import com.echinese.shell.nav.NavState
import com.echinese.shell.nav.restoreFromJson
import com.echinese.shell.nav.saveToJson
import java.io.IOException

class MainActivity : ComponentActivity() {
    // 音频 / 录音 / 音效 / 震动 / 时钟用 Android 系统能力实现；其余平台服务暂时仍用假实现（C-06 的契约）。
    // 音频播放用 Media3 ExoPlayer，数据源是 Application 里创建的 MediaInfra（与离线预取共用同一个缓存）。
    private val audioDelegate = lazy { AndroidAudioPlayer(this, MediaInfra.get(this)) }
    private val audio by audioDelegate
    private val recorderDelegate = lazy { AndroidRecorder(this) }
    private val recorder by recorderDelegate
    private val soundsDelegate = lazy { AndroidSounds(this) }
    private val sounds by soundsDelegate
    private val hapticsDelegate = lazy { AndroidHaptics(this) }
    private val haptics by hapticsDelegate

    // 设备档位 / 网络状态与本地崩溃记录（P-12）、Bugly 上报（Z-11）；其余平台服务暂时仍用假实现（C-06 的契约）。
    private val deviceDelegate = lazy { AndroidDevice(this) }
    private val device by deviceDelegate
    private val localCrashDelegate = lazy { AndroidCrashReporter(this) }
    private val localCrash by localCrashDelegate
    // BUGLY_APP_ID 为空时不初始化 Bugly，只保留本地崩溃记录（演示包 / 本机开发）。
    private val crashDelegate = lazy {
        BuglyCrashReporter(localCrash, enabled = BuildConfig.BUGLY_APP_ID.isNotBlank())
    }
    private val crashReporter by crashDelegate

    // 每日学习提醒（P-11）：需要 Activity 才能请求 Android 13+ 的通知权限。
    private val remindersDelegate = lazy { AndroidReminders(this) }
    private val reminders by remindersDelegate

    // 周报分享给家长（P25）：系统分享面板；没有可用分享方式时返回 false，界面改为复制链接。
    private val shareDelegate = lazy { AndroidShare(this) }
    private val share by shareDelegate

    // 外部链接 / 深链（Y-03）：WhatsApp、LINE、网页都交给系统 ACTION_VIEW；没有应用时返回 false。
    private val linksDelegate = lazy { AndroidLinks(this) }
    private val links by linksDelegate

    // Google 登录（Y-04）：没配 GOOGLE_WEB_CLIENT_ID 时 available=false，登录页不显示按钮。
    private val socialDelegate = lazy { AndroidSocialSignIn(this, crashReporter) }
    private val social by socialDelegate

    // 媒体离线（CT-8 / sop/26）：图片进 Coil 磁盘缓存，音频 / 视频用 CacheWriter 写进播放器同一个 SimpleCache。
    private val mediaDelegate = lazy { AndroidMediaCache(this, MediaInfra.get(this)) }
    private val media by mediaDelegate

    // 视频播放器内核（MD-2）：ExoPlayer + 共享缓存 + PlayerSurface；控制条等界面在共享层。
    private val videoDelegate = lazy { AndroidVideoEngine(this, MediaInfra.get(this)) }
    private val video by videoDelegate

    // 推送（Y-06 / sop/23）：实现由构建变体提供（fcm 的 FCM / jpush 的极光），壳只认 PushService；
    // 没配对应参数时实现自己关闭。onCreate 里创建以注册 Android 13+ 通知权限 launcher。
    private val pushDelegate = lazy { createPushService(this) }
    private val push by pushDelegate

    private val graph by lazy {
        AppGraph(
            fakePlatform().copy(
                audio = audio,
                recorder = recorder,
                device = device,
                crash = crashReporter,
                sounds = sounds,
                haptics = haptics,
                clock = { System.currentTimeMillis() },
                reminders = reminders,
                share = share,
                links = links,
                social = social,
                push = push,
                media = media,
            ),
            mode = DataSourceMode.Demo,
            driver = AndroidSqliteDriver(EchineseDb.Schema, applicationContext, DB_NAME),
            // API_BASE_URL 为空时整套走 Mock；配了就走自有后端（sop/22），Origin 用于写请求的 CSRF 校验。
            apiConfig = ApiConfig(BuildConfig.API_BASE_URL, BuildConfig.API_ORIGIN),
            // 选课表（docs/sop/24）：按「级别/目的」挂后端课程，local.properties 的 COURSE_SLOTS。
            courseSlots = BuildConfig.COURSE_SLOTS,
            // PF-2：安装包里已有的课程（assets/learn-bundle/，tools/content/bundle.py 生成）；第一次打开直接读。
            bundle = learnBundle(),
            // PF-1 ⑤：调试包把学习页 / 内容缓存耗时打到 Logcat（tag EchinesePerf），release 完全不打。
            perfLog = if (BuildConfig.DEBUG) AndroidPerfLog() else NoopPerfLog,
        )
    }

    // 界面圆体（Nunito 拉丁子集，OFL，见 docs/licenses）；汉字由系统字体回退
    private val uiFont = FontFamily(
        Font(R.font.nunito_500, FontWeight.Medium),
        Font(R.font.nunito_600, FontWeight.SemiBold),
        Font(R.font.nunito_700, FontWeight.Bold),
        Font(R.font.nunito_800, FontWeight.ExtraBold),
        Font(R.font.nunito_800, FontWeight.Black),
    )

    /** 安装包里的课程文件；没有打包（没配服务器 / 构建时未联网）时返回 null，App 退回缓存 / 网络。 */
    private fun learnBundle(): LearnBundle = LearnBundle { path ->
        try {
            assets.open("learn-bundle/$path").use { it.readBytes().decodeToString() }
        } catch (_: IOException) {
            null
        }
    }

    // 宋体（Noto Serif SC 子集，OFL）：标题 / 课名 / 汉字。半粗一份，特粗一份按字重复用。
    private val serifFont = FontFamily(
        Font(R.font.noto_serif_sc_semibold, FontWeight.SemiBold),
        Font(R.font.noto_serif_sc_black, FontWeight.Bold),
        Font(R.font.noto_serif_sc_black, FontWeight.ExtraBold),
        Font(R.font.noto_serif_sc_black, FontWeight.Black),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // 在 Activity STARTED 之前创建平台服务：录音权限 launcher 必须在这一刻注册；
        // TTS 也尽早初始化，等进入跟读题时已经就绪；音效同样提前预加载，第一下点选就没有延迟。
        audioDelegate.value
        recorderDelegate.value
        // 推送的权限 launcher 也必须在 Activity STARTED 之前注册（Android 13+ 通知权限）。
        pushDelegate.value
        // 崩溃日志尽早挂钩；设备档位 / 网络状态进入界面前就绪（调试面板和动效分级都要用）。
        crashDelegate.value
        deviceDelegate.value
        // 提醒渠道尽早创建；通知在 App 不运行时也要能显示。
        remindersDelegate.value
        crashReporter.breadcrumb("MainActivity.onCreate")
        soundsDelegate.value
        hapticsDelegate.value
        // 视频引擎尽早创建：进入课时后点播放不需要再等播放器初始化。
        videoDelegate.value
        // Z-1：Activity 重建（旋转 / 进程恢复）后回到上次停留的二级页；快照里的 currentTab 一起恢复。
        graph.nav.restoreFromJson(savedInstanceState?.getString(NAV_STATE_KEY))
        // 返回规则在 NavState 里（二级页 → 上一级，其他 Tab → 学习，学习根页 → 退出）
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!graph.nav.backOrExit()) finish()
            }
        })
        setContent {
            val online by device.online.collectAsState()
            val metered by device.metered.collectAsState()
            val settings by graph.repos.settings.settings.collectAsState()
            // Receiver 里读不到设置流：把当前界面语言镜像到提醒的本地存储，通知按它取文案。
            LaunchedEffect(settings.uiLang) {
                reminders.updateUiLang(settings.uiLang)
            }
            val debugInfo = remember(online, metered) {
                ProfileDebugInfo(
                    ramMb = device.ramMb,
                    tier = device.tier,
                    online = online,
                    metered = metered,
                    appVersionCode = device.appVersionCode,
                    recentCrashes = { localCrash.recentCrashFiles().map { it.name } },
                    // 实测入口：2 分钟后发一条测试提醒（权限未授予时先请求）。
                    testReminder = { reminders.scheduleTestIn() },
                )
            }
            // 音效 / 震动开关来自设置流（「我的」→ 声音与震动）；引擎通过 CompositionLocal 使用，
            // 平台实现仍是 PlatformServices.sounds / haptics。
            val cues = remember(settings.soundOn, settings.hapticsOn) {
                FeedbackCues(sounds, haptics, settings.soundOn, settings.hapticsOn)
            }
            val videoFullscreen = remember {
                VideoFullscreenController { on -> setVideoFullscreen(on) }
            }
            CompositionLocalProvider(
                LocalProfileDebugInfo provides debugInfo,
                LocalFeedbackCues provides cues,
                LocalVideoEngine provides video,
                LocalVideoFullscreenController provides videoFullscreen,
            ) {
                App(graph, fontFamily = uiFont, serifFontFamily = serifFont)
            }
        }
        openLearnIfRequested(intent)
        openPushRouteIfRequested(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(NAV_STATE_KEY, graph.nav.saveToJson())
        super.onSaveInstanceState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openLearnIfRequested(intent)
        openPushRouteIfRequested(intent)
    }

    /**
     * 通知点开（[ReminderNotification.ACTION_OPEN_LEARN]）时切到学习 Tab。
     * 消费后清掉 action / extra，避免 Activity 重建时再次跳转。
     */
    private fun openLearnIfRequested(intent: Intent?) {
        if (intent == null) return
        val open = intent.getBooleanExtra(ReminderNotification.EXTRA_OPEN_LEARN, false) ||
            intent.action == ReminderNotification.ACTION_OPEN_LEARN
        if (!open) return
        intent.removeExtra(ReminderNotification.EXTRA_OPEN_LEARN)
        if (intent.action == ReminderNotification.ACTION_OPEN_LEARN) intent.action = null
        graph.nav.switchTab(NavState.LEARN_TAB)
    }

    /**
     * 推送通知点开（sop/23）：极光接收器把 extras 里的 route 放进启动 Intent，
     * 这里交给 shell 的 LinkRouter（与前台推送 Toast 的点击同一个深链入口）解析成导航目标。
     * 不是本 App 认识的深链时忽略，不崩溃。消费后清掉 extra，避免 Activity 重建时重复跳转。
     */
    private fun openPushRouteIfRequested(intent: Intent?) {
        if (intent == null) return
        val route = intent.getStringExtra(EXTRA_PUSH_ROUTE)?.trim().orEmpty()
        if (route.isEmpty()) return
        intent.removeExtra(EXTRA_PUSH_ROUTE)
        val target = graph.links.route(route) ?: return
        graph.nav.go(target)
    }

    override fun onStop() {
        // 切后台暂停视频（sop/26：回来不自动播）；播放器内核留给共享层继续持有画面。
        if (videoDelegate.isInitialized()) video.pauseAll()
        super.onStop()
    }

    /**
     * 共享层的全屏层通过 [VideoFullscreenController] 通知平台：横屏 + 隐藏系统栏。
     * 退出时恢复竖屏 / 系统栏；播放本身在共享层，转屏不重新加载。
     */
    private fun setVideoFullscreen(on: Boolean) {
        requestedOrientation = if (on) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (on) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onDestroy() {
        // Activity 销毁时释放 TTS 引擎、ExoPlayer、SoundPool 和 MediaRecorder；没初始化过的不必创建。
        // SimpleCache 属于整个进程（MediaInfra），不随 Activity 释放，避免重建后缓存被占用。
        if (videoDelegate.isInitialized()) video.release()
        if (audioDelegate.isInitialized()) audio.release()
        if (recorderDelegate.isInitialized()) recorder.release()
        if (deviceDelegate.isInitialized()) device.close()
        if (soundsDelegate.isInitialized()) sounds.release()
        super.onDestroy()
    }

    private companion object {
        /** savedInstanceState 里导航快照的键。 */
        const val NAV_STATE_KEY = "echinese.nav.state"
    }
}
