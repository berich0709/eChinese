package com.echinese.app.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import com.echinese.core.platform.api.Recorder
import com.echinese.core.platform.api.Recording
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Android 录音：MediaRecorder 录 AAC 到 cacheDir/recordings/<时间戳>.m4a。
 *
 * - [level] 在录音期间每 100ms 读一次 [MediaRecorder.getMaxAmplitude] 并归一化到 0..1；
 * - [requestPermission] 用 Activity 的 `registerForActivityResult(RequestPermission)` 挂起等待系统弹窗结果，
 *   必须在主线程调用（界面里通过 rememberCoroutineScope 调用）；
 * - 没有录音权限时 [start] 返回 false，不抛异常。
 *
 * 进程内只有一个实例（P0-1）；权限 launcher 在 [ActivityBinding.onBind] 里按当前 Activity 注册，
 * Activity 解绑时自动 [release]。
 */
class AndroidRecorder(
    context: Context,
    private val binding: ActivityBinding<ComponentActivity>,
) : Recorder {
    private val appContext = context.applicationContext
    private var pendingPermission: CancellableContinuation<Boolean>? = null
    private var permissionLauncher: ActivityResultLauncher<String>? = null
    private var launcherActivity: ComponentActivity? = null

    init {
        binding.onBind { activity ->
            launcherActivity = activity
            permissionLauncher = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                val pending = pendingPermission
                pendingPermission = null
                pending?.resume(granted)
            }
        }
        binding.onUnbind { activity ->
            if (launcherActivity === activity) {
                launcherActivity = null
                permissionLauncher = null
                release()
            }
        }
    }

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs = 0L

    override val level: Flow<Float> = flow {
        while (true) {
            emit(readLevel())
            delay(LEVEL_SAMPLE_MS)
        }
    }

    override suspend fun hasPermission(): Boolean =
        appContext.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    override suspend fun requestPermission(): Boolean {
        if (hasPermission()) return true
        val launcher = permissionLauncher ?: return false
        return suspendCancellableCoroutine { continuation ->
            // 同时只保留一个等待者：新的请求让旧的直接失败，避免弹窗回调丢失。
            pendingPermission?.resume(false)
            pendingPermission = continuation
            continuation.invokeOnCancellation {
                if (pendingPermission === continuation) pendingPermission = null
            }
            launcher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    override suspend fun start(): Boolean {
        if (!hasPermission()) return false
        if (recorder != null) return false
        val dir = File(appContext.cacheDir, RECORDINGS_DIR)
        if (!dir.isDirectory && !dir.mkdirs()) return false
        val nowMs = System.currentTimeMillis()
        // REQ-015：开始新录音前自动清理超过 24 小时或超出最近 20 个的旧录音文件。
        pruneOldRecordings(dir, nowMs)
        val file = File(dir, "$nowMs$RECORDING_SUFFIX")
        val created = createRecorder()
        return try {
            created.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioChannels(AUDIO_CHANNELS)
                setAudioSamplingRate(AUDIO_SAMPLE_RATE)
                setAudioEncodingBitRate(AUDIO_BIT_RATE)
                setOutputFile(file.absolutePath)
            }
            created.prepare()
            created.start()
            recorder = created
            outputFile = file
            startedAtMs = System.currentTimeMillis()
            true
        } catch (_: Exception) {
            runCatching { created.release() }
            file.delete()
            false
        }
    }

    override suspend fun stop(): Recording? {
        val active = recorder ?: return null
        recorder = null
        val file = outputFile
        outputFile = null
        val durationMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
        startedAtMs = 0L
        return try {
            active.stop()
            active.release()
            if (file != null && file.exists()) Recording(file.absolutePath, durationMs) else null
        } catch (_: RuntimeException) {
            // 录音太短或设备异常时 stop() 会抛异常：释放并丢弃半截文件，不崩溃。
            runCatching { active.release() }
            file?.delete()
            null
        }
    }

    /** 释放录音器；Activity 销毁时调用。录音中的半截文件会删除。 */
    fun release() {
        val pending = pendingPermission
        pendingPermission = null
        pending?.resume(false)
        val active = recorder
        recorder = null
        if (active != null) {
            runCatching { active.stop() }
            runCatching { active.release() }
        }
        outputFile?.delete()
        outputFile = null
        startedAtMs = 0L
    }

    private fun readLevel(): Float {
        val active = recorder ?: return 0f
        val amplitude = runCatching { active.maxAmplitude }.getOrDefault(0)
        return normalizeAmplitude(amplitude)
    }

    private fun createRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(appContext)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

    internal companion object {
        const val RECORDINGS_DIR = "recordings"
        const val RECORDING_SUFFIX = ".m4a"
        const val LEVEL_SAMPLE_MS = 100L
        /** REQ-015：语音评测 16000Hz 单声道 24kbps，减小体积并契合语音识别采样率。 */
        const val AUDIO_CHANNELS = 1
        const val AUDIO_SAMPLE_RATE = 16_000
        const val AUDIO_BIT_RATE = 24_000
        /** 旧录音自动清理阈值：超过 24 小时或超出最近 20 个即删除。 */
        const val MAX_RECORDING_AGE_MS = 24L * 60 * 60 * 1_000
        const val MAX_RECORDINGS = 20
    }
}

/**
 * 清理 [dir] 中超过 [maxAgeMs] 或超出最近 [maxKeep] 个的旧录音文件（REQ-015）。
 * 只删除普通文件，不碰子目录；删除失败静默跳过，不阻塞新录音。
 */
internal fun pruneOldRecordings(
    dir: File,
    nowMs: Long,
    maxAgeMs: Long = AndroidRecorder.MAX_RECORDING_AGE_MS,
    maxKeep: Int = AndroidRecorder.MAX_RECORDINGS,
) {
    if (!dir.isDirectory) return
    val files = dir.listFiles()?.filter { it.isFile } ?: return
    val retained = mutableListOf<File>()
    for (file in files) {
        if (nowMs - file.lastModified() > maxAgeMs) {
            runCatching { file.delete() }
        } else {
            retained += file
        }
    }
    if (retained.size <= maxKeep) return
    retained
        .sortedWith(compareByDescending<File> { it.lastModified() }.thenByDescending { it.name })
        .drop(maxKeep)
        .forEach { old -> runCatching { old.delete() } }
}
