package com.echinese.app.platform

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.echinese.core.platform.api.Haptics

/** 点选：10ms 轻震。 */
internal const val TAP_DURATION_MS = 10L

/** 答错：比点选稍长。 */
internal const val ERROR_DURATION_MS = 30L
internal const val ERROR_AMPLITUDE = 200

/**
 * 答对 / 成功：双击。波形数组从「停」开始，偶数下标是停、奇数下标是震：
 * 震 12ms → 停 50ms → 再震 12ms。
 */
internal val SUCCESS_WAVEFORM = longArrayOf(0L, 12L, 50L, 12L)
internal const val SUCCESS_AMPLITUDE = 160
internal val SUCCESS_AMPLITUDES = intArrayOf(0, SUCCESS_AMPLITUDE, 0, SUCCESS_AMPLITUDE)

/**
 * Android 震动（体感规范第 3 节）：点选 10ms 轻震，答对双击，答错稍长。
 *
 * - API 26+ 用 [VibrationEffect]（有振幅控制的设备用自定义振幅，没有的由系统按默认强度执行）；
 * - API 24 / 25 退回已废弃的时长 / 波形接口；
 * - 设备没有振动器、或系统不允许震动时静默，不崩溃（需要 manifest 声明 VIBRATE 权限）。
 */
class AndroidHaptics(context: Context) : Haptics {
    private val vibrator: Vibrator? = defaultVibrator(context.applicationContext)
    private val canVibrate: Boolean = vibrator?.hasVibrator() == true

    override fun tap() = vibrateOnce(TAP_DURATION_MS, VibrationEffect.DEFAULT_AMPLITUDE)

    override fun success() = vibrateDoubleTap()

    override fun error() = vibrateOnce(ERROR_DURATION_MS, ERROR_AMPLITUDE)

    private fun vibrateOnce(durationMs: Long, amplitude: Int) {
        val device = activeVibrator() ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                device.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
            } else {
                @Suppress("DEPRECATION")
                device.vibrate(durationMs)
            }
        }
    }

    private fun vibrateDoubleTap() {
        val device = activeVibrator() ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val amplitudes = if (device.hasAmplitudeControl()) SUCCESS_AMPLITUDES else null
                val effect = if (amplitudes != null) {
                    VibrationEffect.createWaveform(SUCCESS_WAVEFORM, amplitudes, NO_REPEAT)
                } else {
                    VibrationEffect.createWaveform(SUCCESS_WAVEFORM, NO_REPEAT)
                }
                device.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                device.vibrate(SUCCESS_WAVEFORM, NO_REPEAT)
            }
        }
    }

    /** 没有振动器或系统不允许震动（例如缺少 VIBRATE 权限）时返回 null，调用方静默。 */
    private fun activeVibrator(): Vibrator? {
        val device = vibrator ?: return null
        return device.takeIf { canVibrate }
    }

    private companion object {
        const val NO_REPEAT = -1

        fun defaultVibrator(context: Context): Vibrator? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
    }
}
