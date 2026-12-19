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
 * 页面切换（体感规范，docs/体感规范.md）：
 * - 推入二级页：新页从右侧 [slideFraction] 宽度处滑入并淡入，旧页向左移 [slideFraction]/3 并淡出；返回反向。
 * - 全屏页（课时、考试）：从底部滑入 [fullScreenFraction] 高度并淡入；关闭反向。
 * - Tab 切换：只做 [tabFadeMillis] 淡入淡出，不位移。
 * [durationMillis] 为 0 表示直接切换。
 */
@Immutable
data class PageMotion(
    val durationMillis: Int,
    val slideFraction: Float,
    val fullScreenFraction: Float,
    val tabFadeMillis: Int,
)

/** 课时内换题：旧题向左滑出 [offsetFraction] 宽度并淡出，新题从右侧滑入并淡入。 */
@Immutable
data class StepSwapMotion(
    val durationMillis: Int,
    val offsetFraction: Float,
)

/** 选中：边框 / 底色过渡 [colorMillis]；被选中的元素缩放 1 → [popScale] → 1，用时 [popMillis]。 */
@Immutable
data class SelectMotion(
    val colorMillis: Int,
    val popScale: Float,
    val popMillis: Int,
)

/** 数字滚动与进度条增长：数字从旧值滚到新值、进度条宽度过渡，用时 [durationMillis]；进度条前进后末端高光扫过 [highlightMillis]（0 不播放）。 */
@Immutable
data class CountMotion(
    val durationMillis: Int,
    val highlightMillis: Int,
)

/** 底部面板与弹窗：遮罩淡入 [scrimMillis]，面板从底部滑入 [sheetMillis]；内容淡入（骨架 → 内容）[contentFadeMillis]。 */
@Immutable
data class OverlayMotion(
    val scrimMillis: Int,
    val sheetMillis: Int,
    val contentFadeMillis: Int,
)

/**
 * 落章：一次性从 [startScale] 放大到 1，用时 [durationMillis]。
 * [animated] 为 false 时（Off 档位）直接画终态；只播放一次，不循环。
 */
@Immutable
data class SealMotion(
    val durationMillis: Int,
    val startScale: Float,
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
    val page: PageMotion,
    val stepSwap: StepSwapMotion,
    val select: SelectMotion,
    val count: CountMotion,
    val overlay: OverlayMotion,
    /** 按压时的缩放（与下沉同时发生）；1 表示不缩放。 */
    val pressScale: Float,
    /** 印章落章：完成 / 通过 / 未通过通用的一次性缩放。 */
    val seal: SealMotion,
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
            page = PageMotion(durationMillis = 280, slideFraction = 0.25f, fullScreenFraction = 0.12f, tabFadeMillis = 150),
            stepSwap = StepSwapMotion(durationMillis = 250, offsetFraction = 0.2f),
            select = SelectMotion(colorMillis = 120, popScale = 1.03f, popMillis = 160),
            count = CountMotion(durationMillis = 400, highlightMillis = 450),
            overlay = OverlayMotion(scrimMillis = 200, sheetMillis = 240, contentFadeMillis = 180),
            pressScale = 0.97f,
            seal = SealMotion(durationMillis = 200, startScale = 0.86f, animated = true),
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
            // 中端机：只淡入淡出，不位移、不缩放
            page = PageMotion(durationMillis = 160, slideFraction = 0f, fullScreenFraction = 0f, tabFadeMillis = 100),
            stepSwap = StepSwapMotion(durationMillis = 140, offsetFraction = 0f),
            select = SelectMotion(colorMillis = 80, popScale = 1f, popMillis = 0),
            count = CountMotion(durationMillis = 250, highlightMillis = 0),
            overlay = OverlayMotion(scrimMillis = 120, sheetMillis = 140, contentFadeMillis = 100),
            pressScale = 1f,
            seal = SealMotion(durationMillis = 200, startScale = 0.94f, animated = true),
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
            page = PageMotion(durationMillis = 0, slideFraction = 0f, fullScreenFraction = 0f, tabFadeMillis = 0),
            stepSwap = StepSwapMotion(durationMillis = 0, offsetFraction = 0f),
            select = SelectMotion(colorMillis = 0, popScale = 1f, popMillis = 0),
            count = CountMotion(durationMillis = 0, highlightMillis = 0),
            overlay = OverlayMotion(scrimMillis = 0, sheetMillis = 0, contentFadeMillis = 0),
            pressScale = 1f,
            seal = SealMotion(durationMillis = 0, startScale = 1f, animated = false),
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
