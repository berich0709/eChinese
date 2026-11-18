package com.echinese.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.shell.App
import com.echinese.shell.AppGraph

class MainActivity : ComponentActivity() {
    // 平台服务暂用假实现（音频、录音的 Android 实现在后续任务接入）
    private val graph by lazy { AppGraph(fakePlatform()) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { App(graph) }
    }
}
