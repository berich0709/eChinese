package com.echinese.app.platform

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.core.content.FileProvider
import com.echinese.core.platform.api.ShareService
import java.io.File

/**
 * 系统分享（周报分享给家长）：ACTION_SEND 文本 / 图片，交给 [Intent.createChooser] 的分享面板
 * （WhatsApp、LINE、Instagram 等由系统决定顺序）。
 *
 * 返回 false 表示没有可用的分享方式（没有能处理 ACTION_SEND 的应用、或系统拒绝启动面板），
 * 界面会改为复制链接并 Toast。用 Application Context 时补 NEW_TASK，避免直接崩溃。
 */
class AndroidShare(
    context: Context,
    private val activityBinding: ActivityBinding<ComponentActivity>,
) : ShareService {
    private val appContext = context.applicationContext

    override fun shareText(text: String): Boolean {
        if (text.isBlank()) return false
        val send = Intent(Intent.ACTION_SEND).apply {
            type = TEXT_MIME
            putExtra(Intent.EXTRA_TEXT, text)
        }
        return startChooser(send)
    }

    /**
     * 周报卡像素 → PNG 临时文件 → FileProvider content:// → ACTION_SEND image/png。
     * 临时文件写在 cacheDir/share，由 res/xml/file_paths.xml 暴露；失败时返回 false，
     * 界面退回文字分享。图片压缩是同步的（720×900 量级），调用方在协程里执行。
     */
    override fun shareImage(width: Int, height: Int, argb: IntArray, text: String?): Boolean {
        if (width <= 0 || height <= 0 || argb.size < width * height) return false
        val file = writePng(width, height, argb) ?: return false
        val uri = runCatching {
            FileProvider.getUriForFile(appContext, authority(), file)
        }.getOrNull() ?: return false
        val send = Intent(Intent.ACTION_SEND).apply {
            type = IMAGE_MIME
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(null, uri)
            if (!text.isNullOrBlank()) putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return startChooser(send)
    }

    /** 把 ARGB 像素压缩成 cacheDir/share/weekly.png；任何 IO / 编码失败都返回 null。 */
    private fun writePng(width: Int, height: Int, argb: IntArray): File? {
        val dir = File(appContext.cacheDir, SHARE_DIR)
        if (!dir.exists() && !dir.mkdirs()) return null
        val target = File(dir, WEEKLY_PNG)
        val bitmap = runCatching {
            Bitmap.createBitmap(argb, width, height, Bitmap.Config.ARGB_8888)
        }.getOrNull() ?: return null
        return try {
            target.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, out)
            }
            target.takeIf { it.length() > 0 }
        } catch (e: Exception) {
            null
        } finally {
            bitmap.recycle()
        }
    }

    private fun startChooser(send: Intent): Boolean {
        val chooser = Intent.createChooser(send, null)
        val target: Context = activityBinding.current ?: appContext
        if (target !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            target.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    /** 与 AndroidManifest 的 provider authority（${applicationId}.files）一致。 */
    private fun authority(): String = "${appContext.packageName}.files"

    private companion object {
        const val TEXT_MIME = "text/plain"
        const val IMAGE_MIME = "image/png"
        const val SHARE_DIR = "share"
        const val WEEKLY_PNG = "weekly.png"
        const val PNG_QUALITY = 100
    }
}
