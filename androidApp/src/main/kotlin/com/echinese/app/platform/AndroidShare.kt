package com.echinese.app.platform

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.echinese.core.platform.api.ShareService

/**
 * 系统分享（周报分享给家长）：ACTION_SEND 纯文本，交给 [Intent.createChooser] 的分享面板
 * （有 WhatsApp 时排在最前，由系统决定顺序）。
 *
 * 返回 false 表示没有可用的分享方式（没有能处理 ACTION_SEND 的应用、或系统拒绝启动面板），
 * 界面会改为复制链接并 Toast。用 Application Context 时补 NEW_TASK，避免直接崩溃。
 */
class AndroidShare(private val context: Context) : ShareService {
    override fun shareText(text: String): Boolean {
        if (text.isBlank()) return false
        val send = Intent(Intent.ACTION_SEND).apply {
            type = TEXT_MIME
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(send, null)
        if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    private companion object {
        const val TEXT_MIME = "text/plain"
    }
}
