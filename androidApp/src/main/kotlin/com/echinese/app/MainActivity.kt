package com.echinese.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.activity.enableEdgeToEdge
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.echinese.app.platform.AndroidAudioPlayer
import com.echinese.app.platform.AndroidRecorder
import com.echinese.core.data.db.DB_NAME
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.shell.App
import com.echinese.shell.AppGraph
import com.echinese.shell.DataSourceMode

class MainActivity : ComponentActivity() {
    // 音频 / 录音 / 时钟用 Android 系统能力实现；其余平台服务暂时仍用假实现（C-06 的契约）。
    private val audioDelegate = lazy { AndroidAudioPlayer(this) }
    private val audio by audioDelegate
    private val recorderDelegate = lazy { AndroidRecorder(this) }
    private val recorder by recorderDelegate

    private val graph by lazy {
        AppGraph(
            fakePlatform().copy(audio = audio, recorder = recorder, clock = { System.currentTimeMillis() }),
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
        // TTS 也尽早初始化，等进入跟读题时已经就绪。
        audioDelegate.value
        recorderDelegate.value
        // 返回规则在 NavState 里（二级页 → 上一级，其他 Tab → 学习，学习根页 → 退出）
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!graph.nav.backOrExit()) finish()
            }
        })
        setContent { App(graph, fontFamily = uiFont) }
    }

    override fun onDestroy() {
        // Activity 销毁时释放 TTS 引擎、MediaPlayer 和 MediaRecorder；没初始化过的不必创建。
        if (audioDelegate.isInitialized()) audio.release()
        if (recorderDelegate.isInitialized()) recorder.release()
        super.onDestroy()
    }
}
