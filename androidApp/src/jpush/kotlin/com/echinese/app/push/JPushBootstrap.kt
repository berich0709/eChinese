package com.echinese.app.push

import android.content.Context
import cn.jiguang.api.utils.JCollectionAuth
import cn.jpush.android.api.JPushInterface
import com.echinese.app.BuildConfig

/**
 * 极光 SDK 初始化（sop/23，国内测试通道）。
 *
 * 合规：极光要求用户同意隐私政策后才允许采集设备信息，所以顺序固定为
 * `JCollectionAuth.setAuth(context, true)` → `JPushInterface.init(context)`。
 *
 * 本卡按测试包在应用启动时（MainActivity 创建推送服务时）直接授权；
 * **上线前必须改成隐私同意弹窗的回调**：用户点「同意」后才调用 [start]，
 * 拒绝时调 `JCollectionAuth.setAuth(context, false)` 并且不 init（极光不会开始采集）。
 */
internal object JPushBootstrap {
    fun start(context: Context) {
        val app = context.applicationContext
        JCollectionAuth.setAuth(app, true)
        // debug 包开极光日志（联调看注册 / 通道问题），release 包关闭。
        JPushInterface.setDebugMode(BuildConfig.DEBUG)
        JPushInterface.init(app)
    }
}
