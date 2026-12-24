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
import com.echinese.app.platform.AndroidRemoteImage
import com.echinese.app.platform.ReminderNotification
import com.echinese.app.push.EXTRA_PUSH_ROUTE
import com.echinese.core.designsystem.components.video.LocalVideoFullscreenController
import com.echinese.core.designsystem.components.video.VideoFullscreenController
import com.echinese.core.designsystem.slot.LocalRemoteImage
import com.echinese.core.designsystem.slot.LocalVideoEngine
import com.echinese.feature.profile.LocalProfileDebugInfo
import com.echinese.feature.profile.ProfileDebugInfo
import com.echinese.engine.step.kit.FeedbackCues
import com.echinese.engine.step.kit.LocalFeedbackCues
import com.echinese.shell.App
import com.echinese.shell.AppGraph
import com.echinese.shell.nav.NavState
import com.echinese.shell.nav.restoreFromJson
import com.echinese.shell.nav.saveToJson

/**
 * 单 Activity 壳。
 *
 * P0-1：AppGraph 与平台服务由 [EchineseApp] 持有（进程内只有一份），Activity 不再创建
 * 数据库 / 网络 / 播放器 / 后台作用域；只负责把自己的生命周期绑定到 [EchineseApp.activityBinding]。
 */
class MainActivity : ComponentActivity() {
    private val app: EchineseApp get() = application as EchineseApp
    private val graph: AppGraph get() = app.graph

    // 界面圆体（Nunito 拉丁子集，OFL，见 docs/licenses）；汉字由系统字体回退
    private val uiFont = FontFamily(
        Font(R.font.nunito_500, FontWeight.Medium),
        Font(R.font.nunito_600, FontWeight.SemiBold),
        Font(R.font.nunito_700, FontWeight.Bold),
        Font(R.font.nunito_800, FontWeight.ExtraBold),
        Font(R.font.nunito_800, FontWeight.Black),
    )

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
        // 手机平时锁竖屏（平板交给系统）：与退出视频全屏后的方向恢复用同一条规则。
        requestedOrientation = defaultOrientation(resources.configuration.smallestScreenWidthDp)
        // P0-1：Activity 在 STARTED 之前绑定自己：录音 / 通知权限 launcher 必须在
        // onCreate 阶段注册；解绑发生在 onDestroy。
        app.activityBinding.bind(this)
        // 崩溃日志尽早挂钩；设备档位 / 网络状态、提醒渠道、音视频服务都已在 Application 创建。
        graph.platform.crash.breadcrumb("MainActivity.onCreate")
        // Z-1：Activity 重建（进程恢复）后回到上次停留的二级页；快照里的 currentTab 一起恢复。
        graph.nav.restoreFromJson(savedInstanceState?.getString(NAV_STATE_KEY))
        // 返回规则在 NavState 里（二级页 → 上一级，其他 Tab → 学习，学习根页 → 退出）
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!graph.nav.backOrExit()) finish()
            }
        })
        setContent {
            val online by graph.platform.device.online.collectAsState()
            val metered by graph.platform.device.metered.collectAsState()
            val settings by graph.repos.settings.settings.collectAsState()
            // Receiver 里读不到设置流：把当前界面语言镜像到提醒的本地存储，通知按它取文案。
            LaunchedEffect(settings.uiLang) {
                app.reminders.updateUiLang(settings.uiLang)
            }
            val debugInfo = remember(online, metered) {
                ProfileDebugInfo(
                    ramMb = graph.platform.device.ramMb,
                    tier = graph.platform.device.tier,
                    online = online,
                    metered = metered,
                    appVersionCode = graph.platform.device.appVersionCode,
                    recentCrashes = { app.localCrash.recentCrashFiles().map { it.name } },
                    // 实测入口：2 分钟后发一条测试提醒（权限未授予时先请求）。
                    testReminder = { app.reminders.scheduleTestIn() },
                    // REQ-020 / REQ-026：后端健康探针、实时 SSE 状态与诊断日志分享。
                    checkBackendHealth = graph.backendHealth?.let { probe -> { probe.check() } },
                    realtimeState = graph.realtimeState,
                    share = graph.platform.share,
                )
            }
            // 音效 / 震动开关来自设置流（「我的」→ 声音与震动）；引擎通过 CompositionLocal 使用，
            // 平台实现仍是 PlatformServices.sounds / haptics。
            val cues = remember(settings.soundOn, settings.hapticsOn) {
                FeedbackCues(graph.platform.sounds, graph.platform.haptics, settings.soundOn, settings.hapticsOn)
            }
            val videoFullscreen = remember {
                VideoFullscreenController { on -> setVideoFullscreen(on) }
            }
            CompositionLocalProvider(
                LocalProfileDebugInfo provides debugInfo,
                LocalFeedbackCues provides cues,
                LocalVideoEngine provides app.video,
                LocalVideoFullscreenController provides videoFullscreen,
                LocalRemoteImage provides AndroidRemoteImage,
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
        // 切后台暂停视频并断开 SSE 长连接（sop/26 / REQ-019）。
        app.video.pauseAll()
        graph.onAppBackground()
        super.onStop()
    }

    /**
     * 共享层的全屏层通过 [VideoFullscreenController] 通知平台：横屏 + 隐藏系统栏。
     * 退出时恢复竖屏 / 系统栏；播放本身在共享层，转屏不重新加载。
     * 退出全屏按设备尺寸选方向（手机锁竖屏、平板交给系统），不能一律 UNSPECIFIED：
     * 手机平放时 UNSPECIFIED 会让系统保持横屏（12-18 真机回归）。
     */
    private fun setVideoFullscreen(on: Boolean) {
        requestedOrientation = if (on) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            defaultOrientation(resources.configuration.smallestScreenWidthDp)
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
        // P0-1：Activity 销毁只解绑自己（录音等 Activity 资源随之释放）；进程级服务与 AppGraph
        // 留在 EchineseApp，Activity 重建不会产生第二份后台任务 / 数据库 / 网络客户端。
        app.activityBinding.unbind(this)
        super.onDestroy()
    }

    private companion object {
        /** savedInstanceState 里导航快照的键。 */
        const val NAV_STATE_KEY = "echinese.nav.state"
    }
}

/** 平板判定阈值（dp）：最短边 ≥ 600dp 按大屏处理，不锁方向。 */
internal const val LARGE_SCREEN_SMALLEST_WIDTH_DP = 600

/**
 * 手机（最短边 < 600dp）锁竖屏；平板（≥ 600dp）保持系统方向（UNSPECIFIED）。
 * App 启动时与退出视频全屏后用同一条规则：全屏进入固定 SENSOR_LANDSCAPE，退出回到这里选的方向。
 */
internal fun defaultOrientation(smallestScreenWidthDp: Int): Int =
    if (smallestScreenWidthDp < LARGE_SCREEN_SMALLEST_WIDTH_DP) {
        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    } else {
        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
