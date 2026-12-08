package com.echinese.app.push

import android.util.Log
import com.echinese.app.BuildConfig

/**
 * 极光联调日志（PU-2 ②③）。
 *
 * 只在 debug 包输出（[BuildConfig.DEBUG]），release 包一行都不打；统一 tag 是 "EchinesePush"，
 * 真机联调用 `adb logcat -s EchinesePush` 就能看到回调 / registrationId。
 */
internal fun logPush(message: String) {
    if (BuildConfig.DEBUG) Log.i("EchinesePush", message)
}
