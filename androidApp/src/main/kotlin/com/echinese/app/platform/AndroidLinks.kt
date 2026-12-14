package com.echinese.app.platform

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import com.echinese.core.platform.api.Links

/**
 * 打开外部链接 / 深链（WhatsApp `https://wa.me/<号码>`、LINE、网页）：ACTION_VIEW 交给系统，
 * 由用户选择浏览器或对应 App。没有能处理的应用时返回 false，界面据此提示。
 *
 * 用 Application Context 时补 NEW_TASK；用户取消、没有应用都不崩溃。
 */
class AndroidLinks(
    context: Context,
    private val activityBinding: ActivityBinding<ComponentActivity>,
) : Links {
    private val appContext = context.applicationContext

    override fun open(url: String): Boolean {
        val target = url.trim()
        if (target.isEmpty()) return false
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target))
        val host: Context = activityBinding.current ?: appContext
        if (host !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            host.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }
}
