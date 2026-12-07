package com.echinese.app.push

import cn.jpush.android.service.JCommonService

/**
 * JCore 2.0+ 官方集成要求：自定义 Service 继承 [JCommonService] 并放在 `:pushcore` 进程，
 * 让推送通道在更多机型上保持稳定。清单注册在 jpush 变体（src/jpush/AndroidManifest.xml）。
 */
class EchineseJPushCommonService : JCommonService()
