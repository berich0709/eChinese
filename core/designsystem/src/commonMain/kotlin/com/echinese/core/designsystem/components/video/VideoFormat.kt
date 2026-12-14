package com.echinese.core.designsystem.components.video

import com.echinese.core.designsystem.slot.VideoCaption
import kotlin.math.roundToLong

/*
 * 视频播放器的纯逻辑：进度换算、时间文案、续播、字幕选择（docs/sop/26 第 2 节）。
 * 不依赖 Compose / 平台，单测直接覆盖；界面文件只负责画。
 */

/** 播放器画面固定 16:9（原型 px = dp）。 */
internal const val VIDEO_ASPECT_RATIO: Float = 16f / 9f

/** 双击左右半屏的前进 / 后退步长。 */
internal const val VIDEO_SEEK_STEP_MS: Long = 10_000L

/** 控制条无操作自动隐藏的等待时间。 */
internal const val VIDEO_CONTROLS_HIDE_MS: Long = 3_000L

/** 缓冲超过这个时间才显示加载圈（避免一闪而过的转圈）。 */
internal const val VIDEO_SPINNER_DELAY_MS: Long = 300L

/** 看到这个比例之后再打开就从 0 重新开始（任务卡：≥ 95% 下次从头）。 */
internal const val VIDEO_RESUME_RESET_RATIO: Float = 0.95f

/** 看到这个比例算「看完」（sop/26：≥ 90% 算完成这一步）。 */
internal const val VIDEO_COMPLETE_RATIO: Float = 0.9f

/** 播放进度事件的间隔：契约要求每秒最多一次，这里每 5 秒报一次，避免学习事件过密。 */
internal const val VIDEO_PROGRESS_STEP_MS: Long = 5_000L

/**
 * 续播位置的落库间隔（P1-13）：播放中每 15 秒写一次，暂停 / 结束 / 离开组合时另外各写一次，
 * 不再每 5 秒同步写一次 `StudyStore`。
 */
internal const val VIDEO_POSITION_SAVE_INTERVAL_MS: Long = 15_000L

internal val VIDEO_SPEEDS: List<Float> = listOf(0.75f, 1f, 1.25f, 1.5f)

/** 0..1 的播放进度；时长未知时为 0。 */
internal fun videoProgress(positionMs: Long, durationMs: Long): Float {
    if (durationMs <= 0L) return 0f
    return (positionMs.toDouble() / durationMs).toFloat().coerceIn(0f, 1f)
}

/** 0..1 的已缓冲进度；缓冲位置可能超过时长（HLS 的 manifest），收敛到 1。 */
internal fun videoBuffered(bufferedMs: Long, durationMs: Long): Float = videoProgress(bufferedMs, durationMs)

/** 拖动条位置（0..1）→ 毫秒。 */
internal fun videoPositionOf(fraction: Float, durationMs: Long): Long {
    if (durationMs <= 0L) return 0L
    return (fraction.coerceIn(0f, 1f) * durationMs).roundToLong()
}

/** 已播 / 总时长：不足一小时用 M:SS，超过一小时用 H:MM:SS。负数收敛到 0。 */
internal fun videoTimeLabel(ms: Long): String {
    val seconds = (ms.coerceAtLeast(0L) / 1_000L)
    val hours = seconds / 3_600L
    val minutes = (seconds % 3_600L) / 60L
    val rest = seconds % 60L
    return if (hours > 0) {
        "$hours:${minutes.twoDigits()}:${rest.twoDigits()}"
    } else {
        "$minutes:${rest.twoDigits()}"
    }
}

private fun Long.twoDigits(): String = if (this < 10L) "0$this" else toString()

/**
 * 退出 / 切后台时记下的位置：看完（≥ 95%）记 0，下次从头；否则记当前位置。
 * 时长未知（0）时照原样记，避免把已加载的位置抹掉。
 */
internal fun savedVideoPosition(positionMs: Long, durationMs: Long): Long {
    val position = positionMs.coerceAtLeast(0L)
    if (durationMs <= 0L) return position
    return if (videoProgress(position, durationMs) >= VIDEO_RESUME_RESET_RATIO) 0L else position
}

/** 是否已经算「看完」（用于发 Completed 事件，不影响续播的 95% 规则）。 */
internal fun videoCompleted(positionMs: Long, durationMs: Long): Boolean =
    durationMs > 0L && videoProgress(positionMs, durationMs) >= VIDEO_COMPLETE_RATIO

/** 倍速按钮：按 0.75 / 1 / 1.25 / 1.5 循环。 */
internal fun nextVideoSpeed(speed: Float): Float {
    val index = VIDEO_SPEEDS.indexOfFirst { it == speed }
    return if (index < 0) VIDEO_SPEEDS.first() else VIDEO_SPEEDS[(index + 1) % VIDEO_SPEEDS.size]
}

/** 倍速文案（0.75× / 1× / 1.25× / 1.5×）：数字 + 乘号，不随语言变化。 */
internal fun videoSpeedLabel(speed: Float): String =
    if (speed == speed.toLong().toFloat()) "${speed.toLong()}×" else "$speed×"

/**
 * 字幕语言的可选项：中文 → 拼音 → 界面语言（只列数据里真有的轨道，去重）。
 * 顺序即控制条上「CC」菜单的顺序。
 */
internal fun videoCaptionLangs(captions: List<VideoCaption>, uiLang: String): List<String> {
    val available = captions.map { it.lang }.toSet()
    return listOf(CAPTION_ZH, CAPTION_PINYIN, uiLang)
        .filter { it.isNotBlank() && it in available }
        .distinct()
}

internal const val CAPTION_ZH: String = "zh"
internal const val CAPTION_PINYIN: String = "zh-pinyin"

/** 字幕轨道的界面文案 key；不认识的轨道返回 null（不显示该选项）。 */
internal fun videoCaptionLabelKey(lang: String, uiLang: String): String? = when (lang) {
    CAPTION_ZH -> "ds.video.caption.zh"
    CAPTION_PINYIN -> "ds.video.caption.pinyin"
    uiLang -> "ds.video.caption.ui"
    else -> null
}

/** 当前时间点要显示的字幕；没有轨道、没有 cue、文本为空时返回 null。 */
internal fun videoCaptionText(caption: VideoCaption?, positionMs: Long): String? {
    val track = caption ?: return null
    return track.cues
        .firstOrNull { positionMs >= it.startMs && positionMs < it.endMs }
        ?.text
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
}
