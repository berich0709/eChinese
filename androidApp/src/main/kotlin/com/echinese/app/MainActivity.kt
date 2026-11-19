package com.echinese.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.echinese.app.platform.AndroidAudioPlayer
import com.echinese.app.platform.AndroidCrashReporter
import com.echinese.app.platform.AndroidDevice
import com.echinese.app.platform.AndroidHaptics
import com.echinese.app.platform.AndroidRecorder
import com.echinese.app.platform.AndroidSounds
import com.echinese.core.data.db.DB_NAME
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.feature.profile.LocalProfileDebugInfo
import com.echinese.feature.profile.ProfileDebugInfo
import com.echinese.engine.step.kit.FeedbackCues
import com.echinese.engine.step.kit.LocalFeedbackCues
import com.echinese.shell.App
import com.echinese.shell.AppGraph
import com.echinese.shell.DataSourceMode

class MainActivity : ComponentActivity() {
    // 音频 / 录音 / 音效 / 震动 / 时钟用 Android 系统能力实现；其余平台服务暂时仍用假实现（C-06 的契约）。
    private val audioDelegate = lazy { AndroidAudioPlayer(this) }
    private val audio by audioDelegate
    private val recorderDelegate = lazy { AndroidRecorder(this) }
    private val recorder by recorderDelegate
    private val soundsDelegate = lazy { AndroidSounds(this) }
    private val sounds by soundsDelegate
    private val hapticsDelegate = lazy { AndroidHaptics(this) }
    private val haptics by hapticsDelegate

    // 设备档位 / 网络状态与本地崩溃记录（P-12）；其余平台服务暂时仍用假实现（C-06 的契约）。
    private val deviceDelegate = lazy { AndroidDevice(this) }
    private val device by deviceDelegate
    private val crashDelegate = lazy { AndroidCrashReporter(this) }
    private val crashReporter by crashDelegate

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
            ),
            mode = DataSourceMode.Demo,
            driver = AndroidSqliteDriver(EchineseDb.Schema, applicationContext, DB_NAME),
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

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // 在 Activity STARTED 之前创建平台服务：录音权限 launcher 必须在这一刻注册；
        // TTS 也尽早初始化，等进入跟读题时已经就绪；音效同样提前预加载，第一下点选就没有延迟。
        audioDelegate.value
        recorderDelegate.value
        // 崩溃日志尽早挂钩；设备档位 / 网络状态进入界面前就绪（调试面板和动效分级都要用）。
        crashDelegate.value
        deviceDelegate.value
        crashReporter.breadcrumb("MainActivity.onCreate")
        soundsDelegate.value
        hapticsDelegate.value
        // 返回规则在 NavState 里（二级页 → 上一级，其他 Tab → 学习，学习根页 → 退出）
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!graph.nav.backOrExit()) finish()
            }
        })
        setContent {
            val online by device.online.collectAsState()
            val metered by device.metered.collectAsState()
            val debugInfo = remember(online, metered) {
                ProfileDebugInfo(
                    ramMb = device.ramMb,
                    tier = device.tier,
                    online = online,
                    metered = metered,
                    appVersionCode = device.appVersionCode,
                    recentCrashes = { crashReporter.recentCrashFiles().map { it.name } },
                )
            }
            // 音效 / 震动开关来自设置流（「我的」→ 声音与震动）；引擎通过 CompositionLocal 使用，
            // 平台实现仍是 PlatformServices.sounds / haptics。
            val settings by graph.repos.settings.settings.collectAsState()
            val cues = remember(settings.soundOn, settings.hapticsOn) {
                FeedbackCues(sounds, haptics, settings.soundOn, settings.hapticsOn)
            }
            CompositionLocalProvider(LocalProfileDebugInfo provides debugInfo, LocalFeedbackCues provides cues) {
                App(graph, fontFamily = uiFont)
            }
        }
    }

    override fun onDestroy() {
        // Activity 销毁时释放 TTS 引擎、MediaPlayer、SoundPool 和 MediaRecorder；没初始化过的不必创建。
        if (audioDelegate.isInitialized()) audio.release()
        if (recorderDelegate.isInitialized()) recorder.release()
        if (deviceDelegate.isInitialized()) device.close()
        if (soundsDelegate.isInitialized()) sounds.release()
        super.onDestroy()
    }
}
