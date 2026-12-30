package com.echinese.app.platform

/**
 * 音频播放用到的纯规则（不依赖 Android API，便于单测）：
 * - [classifyAudioUrl]：把 `MediaRef.url` 分成演示语音（tts:）、网络音频、找不到的文件三类；
 * - [playbackSpeed]：把业务传入的倍速收敛到系统播放器可接受的范围；
 * - [normalizeAmplitude]：把 MediaRecorder 的振幅归一化到 0..1。
 */

internal const val TTS_URL_PREFIX = "tts:"

internal const val MIN_PLAYBACK_SPEED = 0.5f
internal const val MAX_PLAYBACK_SPEED = 2f
internal const val NORMAL_PLAYBACK_SPEED = 1f

/** MediaRecorder.getMaxAmplitude() 的上限（16 位有符号 PCM 的最大值）。 */
internal const val MAX_AMPLITUDE = 32_767f

internal sealed interface AudioSource {
    /** `tts:<中文文本>`：用系统语音合成朗读，没有音频文件。 */
    data class Tts(val text: String) : AudioSource

    /** `http(s)://…`：网络音频，用 Media3 ExoPlayer 播放（数据源带共享缓存）。 */
    data class Network(val url: String) : AudioSource

    /** 其他相对路径：离线包还没接入，先当作找不到文件。 */
    data object MissingFile : AudioSource
}

internal fun classifyAudioUrl(url: String): AudioSource {
    val trimmed = url.trim()
    if (trimmed.startsWith(TTS_URL_PREFIX)) {
        val text = trimmed.removePrefix(TTS_URL_PREFIX).trim()
        return if (text.isEmpty()) AudioSource.MissingFile else AudioSource.Tts(text)
    }
    if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("file://", ignoreCase = true)
    ) {
        return AudioSource.Network(trimmed)
    }
    return AudioSource.MissingFile
}

/** 1.0 为正常语速，0.6 为跟读示范的慢速；非法值按正常语速处理，超出范围时收敛。 */
internal fun playbackSpeed(speed: Float): Float {
    if (!speed.isFinite() || speed <= 0f) return NORMAL_PLAYBACK_SPEED
    return speed.coerceIn(MIN_PLAYBACK_SPEED, MAX_PLAYBACK_SPEED)
}

/** 振幅上限归一化到 0..1；静音、负数都返回 0。 */
internal fun normalizeAmplitude(maxAmplitude: Int): Float =
    (maxAmplitude / MAX_AMPLITUDE).coerceIn(0f, 1f)
