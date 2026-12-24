package com.echinese.app.platform

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import com.echinese.core.platform.api.AvatarPicker
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Android 头像选图与压缩实现（REQ-016）：
 * - 通过 [ActivityBinding] 在当前 Activity 上注册 [ActivityResultContracts.GetContent]（系统图片选择器）；
 * - 选中图片后在 IO 线程用 [BitmapFactory] 二阶段解码并等比缩放至最大边 ≤ 512px；
 * - 压缩为 JPEG（确保解码后 < 2MB，匹配后端 `AVATAR_MAX_BYTES`），编码为严格无换行的
 *   `data:image/jpeg;base64,...` data URL；取消或解码失败返回 null。
 */
class AndroidAvatarPicker(
    context: Context,
    private val binding: ActivityBinding<ComponentActivity>,
) : AvatarPicker {
    private val appContext = context.applicationContext
    private var pendingPick: CancellableContinuation<Uri?>? = null
    private var contentLauncher: ActivityResultLauncher<String>? = null
    private var launcherActivity: ComponentActivity? = null

    init {
        binding.onBind { activity ->
            launcherActivity = activity
            contentLauncher = activity.registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                val pending = pendingPick
                pendingPick = null
                pending?.resume(uri)
            }
        }
        binding.onUnbind { activity ->
            if (launcherActivity === activity) {
                launcherActivity = null
                contentLauncher = null
                cancelPending()
            }
        }
    }

    override suspend fun pickAvatarDataUrl(): String? {
        val uri = pickImageUri() ?: return null
        return withContext(Dispatchers.IO) {
            encodeUriToAvatarDataUrl(uri)
        }
    }

    private suspend fun pickImageUri(): Uri? = withContext(Dispatchers.Main.immediate) {
        val launcher = contentLauncher ?: return@withContext null
        suspendCancellableCoroutine { continuation ->
            pendingPick?.resume(null)
            pendingPick = continuation
            continuation.invokeOnCancellation {
                if (pendingPick === continuation) pendingPick = null
            }
            val launched = runCatching { launcher.launch(IMAGE_MIME_FILTER) }.isSuccess
            if (!launched && pendingPick === continuation) {
                pendingPick = null
                continuation.resume(null)
            }
        }
    }

    private fun cancelPending() {
        val pending = pendingPick
        pendingPick = null
        pending?.resume(null)
    }

    private fun encodeUriToAvatarDataUrl(uri: Uri): String? {
        val resolver = appContext.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
        }.getOrNull() ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = computeAvatarSampleSize(bounds.outWidth, bounds.outHeight, MAX_AVATAR_DIMENSION)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        }.getOrNull() ?: return null

        val (targetW, targetH) = computeScaledSize(decoded.width, decoded.height, MAX_AVATAR_DIMENSION)
        val finalBitmap = if (targetW != decoded.width || targetH != decoded.height) {
            try {
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } catch (_: Exception) {
                decoded.recycle()
                return null
            }
        } else {
            decoded
        }

        val jpegBytes = try {
            compressBitmapUnderLimit(finalBitmap, MAX_AVATAR_BYTES)
        } finally {
            finalBitmap.recycle()
        } ?: return null

        val base64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        return "$JPEG_DATA_URL_PREFIX$base64"
    }

    private fun compressBitmapUnderLimit(bitmap: Bitmap, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        for (quality in JPEG_QUALITIES) {
            out.reset()
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)) return null
            if (out.size() in 1..maxBytes) return out.toByteArray()
        }
        return null
    }

    internal companion object {
        const val IMAGE_MIME_FILTER = "image/*"
        const val MAX_AVATAR_DIMENSION = 512
        /** 留出充足安全余量（后端解码后上限 2MB = 2,097,152 字节）。 */
        const val MAX_AVATAR_BYTES = 1_500_000
        const val JPEG_DATA_URL_PREFIX = "data:image/jpeg;base64,"
        val JPEG_QUALITIES = listOf(85, 75, 65, 55, 45)
    }
}

/** 计算二次采样倍率（2 的幂），避免对超大图直接全分辨率解码导致 OOM。 */
internal fun computeAvatarSampleSize(width: Int, height: Int, maxDim: Int): Int {
    if (width <= 0 || height <= 0 || maxDim <= 0) return 1
    var sample = 1
    while (width / (sample * 2) >= maxDim && height / (sample * 2) >= maxDim) {
        sample *= 2
    }
    return sample
}

/** 计算保持宽高比且最大边不超过 [maxDim] 的目标像素尺寸。 */
internal fun computeScaledSize(width: Int, height: Int, maxDim: Int): Pair<Int, Int> {
    if (width <= 0 || height <= 0 || maxDim <= 0) return 1 to 1
    val longest = max(width, height)
    if (longest <= maxDim) return width to height
    val ratio = maxDim.toFloat() / longest.toFloat()
    val scaledW = (width * ratio).roundToInt().coerceAtLeast(1)
    val scaledH = (height * ratio).roundToInt().coerceAtLeast(1)
    return scaledW to scaledH
}
