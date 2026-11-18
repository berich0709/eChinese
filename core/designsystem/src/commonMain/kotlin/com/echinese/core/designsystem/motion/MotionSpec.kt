package com.echinese.core.designsystem.motion

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 按压下沉：按下时元素向下的位移。
 * [animated] 为 false 时直接落到 [depth]，不播放过渡。
 */
@Immutable
data class PressMotion(
    val durationMillis: Int,
    val depth: Dp,
    val animated: Boolean,
)

/**
 * 星星弹出：从 [startScale] 放大到 [overshootScale]（进度到 [overshootAt] 时），
 * 再回落到 1；同时从 [startRotationDegrees] 转正。
 * [staggerMillis] 是同一组元素之间的延迟，用于三颗星依次弹出。
 */
@Immutable
data class PopMotion(
    val durationMillis: Int,
    val staggerMillis: Int,
    val startScale: Float,
    val overshootScale: Float,
    val startRotationDegrees: Float,
    val overshootAt: Float,
    val animated: Boolean,
)

/** 答错抖动：左右往复 [amplitude]，最后回到原位。 */
@Immutable
data class ShakeMotion(
    val durationMillis: Int,
    val amplitude: Dp,
)

/** 当前节点呼吸：从 [startScale] 扩散到 [endScale]，透明度从 [startAlpha] 到 [endAlpha]，循环播放。 */
@Immutable
data class PulseMotion(
    val durationMillis: Int,
    val startScale: Float,
    val endScale: Float,
    val startAlpha: Float,
    val endAlpha: Float,
)

/** 反馈浮层上滑：从自身高度的 [fromHeightFraction] 倍处滑入，再淡入。 */
@Immutable
data class SlideUpMotion(
    val durationMillis: Int,
    val fromHeightFraction: Float,
    val animated: Boolean,
)

/**
 * 一套动效规格。界面只读 [LocalMotion] 选 [MotionSpec.of]，不要按动画类型各写一套时长。
 * 数值取自原型 `design/eChinese原型.html` 的 keyframes / transition。
 */
@Immutable
data class MotionSpec(
    val level: MotionLevel,
    val press: PressMotion,
    val pop: PopMotion,
    val shake: ShakeMotion?,
    val pulse: PulseMotion?,
    val slideUp: SlideUpMotion,
) {
    /** 是否包含需要一直跑的动画（呼吸）。低端机和 Reduced 都应为 false。 */
    val hasContinuousMotion: Boolean get() = pulse != null

    companion object {
        /** 完整动效：与原型一致。 */
        val Full = MotionSpec(
            level = MotionLevel.Full,
            press = PressMotion(durationMillis = 80, depth = 2.dp, animated = true),
            pop = PopMotion(
                durationMillis = 500,
                staggerMillis = 150,
                startScale = 0f,
                overshootScale = 1.2f,
                startRotationDegrees = -30f,
                overshootAt = 0.7f,
                animated = true,
            ),
            shake = ShakeMotion(durationMillis = 300, amplitude = 5.dp),
            pulse = PulseMotion(
                durationMillis = 1800,
                startScale = 0.9f,
                endScale = 1.25f,
                startAlpha = 0.6f,
                endAlpha = 0f,
            ),
            slideUp = SlideUpMotion(durationMillis = 220, fromHeightFraction = 1.05f, animated = true),
        )

        /** 缩减动效：保留短促的状态反馈，去掉循环呼吸和星星错峰。 */
        val Reduced = MotionSpec(
            level = MotionLevel.Reduced,
            press = PressMotion(durationMillis = 40, depth = 2.dp, animated = true),
            pop = PopMotion(
                durationMillis = 160,
                staggerMillis = 0,
                startScale = 0.96f,
                overshootScale = 1f,
                startRotationDegrees = 0f,
                overshootAt = 1f,
                animated = true,
            ),
            shake = ShakeMotion(durationMillis = 120, amplitude = 3.dp),
            pulse = null,
            slideUp = SlideUpMotion(durationMillis = 120, fromHeightFraction = 1f, animated = true),
        )

        /** 关闭动效：抖动和呼吸不播放，弹出直接到终态；按压和上滑只保留位姿变化。 */
        val Off = MotionSpec(
            level = MotionLevel.Off,
            press = PressMotion(durationMillis = 0, depth = 2.dp, animated = false),
            pop = PopMotion(
                durationMillis = 0,
                staggerMillis = 0,
                startScale = 1f,
                overshootScale = 1f,
                startRotationDegrees = 0f,
                overshootAt = 1f,
                animated = false,
            ),
            shake = null,
            pulse = null,
            slideUp = SlideUpMotion(durationMillis = 0, fromHeightFraction = 0f, animated = false),
        )

        fun of(level: MotionLevel): MotionSpec = when (level) {
            MotionLevel.Full -> Full
            MotionLevel.Reduced -> Reduced
            MotionLevel.Off -> Off
        }
    }
}

/** [MotionSpec.of] 的简写，方便业务代码在 `remember` 里使用。 */
fun motionSpec(level: MotionLevel): MotionSpec = MotionSpec.of(level)
