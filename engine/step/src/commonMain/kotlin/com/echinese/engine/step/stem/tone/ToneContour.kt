package com.echinese.engine.step.stem.tone

/**
 * 五度标记法的声调。数据只给编号，调型由这里生成：
 * 1 声高平、2 声中升、3 声降升、4 声高降、轻声短平。
 */
internal enum class Tone(val number: Int) {
    First(1),
    Second(2),
    Third(3),
    Fourth(4),
    Neutral(5),
    ;

    companion object {
        /** 1–4 是四声，0 / 5 是轻声；其他编号返回 null，由渲染器降级，不崩溃。 */
        fun from(raw: Int?): Tone? = when (raw) {
            1 -> First
            2 -> Second
            3 -> Third
            4 -> Fourth
            0, 5 -> Neutral
            else -> null
        }
    }
}

/**
 * 调型坐标使用原型 SVG 的 viewBox（64 × 40），渲染时按画布尺寸缩放。
 * 参考线 y = 6 / 13 / 20 / 27 / 34 就是五度标记法的五条水平线。
 */
internal const val CONTOUR_VIEW_WIDTH = 64f
internal const val CONTOUR_VIEW_HEIGHT = 40f
internal const val CONTOUR_GRID_LEFT = 6f
internal const val CONTOUR_GRID_RIGHT = 58f
internal val CONTOUR_GRID_LEVELS = listOf(6f, 13f, 20f, 27f, 34f)

internal data class TonePoint(val x: Float, val y: Float)

/** 一段曲线：直线或二次贝塞尔。起点由上一段的终点给出。 */
internal sealed interface ToneSegment {
    val to: TonePoint

    data class Line(override val to: TonePoint) : ToneSegment

    data class Quad(val control: TonePoint, override val to: TonePoint) : ToneSegment
}

internal data class ToneShape(val start: TonePoint, val segments: List<ToneSegment>)

/** 各声调的调型。数值取自原型 #s-l-tone 的 path（一声平、二声升、三声降升、四声降）。 */
internal fun toneShape(tone: Tone): ToneShape = when (tone) {
    Tone.First -> ToneShape(
        start = TonePoint(10f, 8f),
        segments = listOf(ToneSegment.Line(TonePoint(54f, 8f))),
    )
    Tone.Second -> ToneShape(
        start = TonePoint(10f, 22f),
        segments = listOf(ToneSegment.Line(TonePoint(54f, 8f))),
    )
    Tone.Third -> ToneShape(
        start = TonePoint(10f, 22f),
        segments = listOf(
            ToneSegment.Quad(control = TonePoint(26f, 38f), to = TonePoint(38f, 34f)),
            ToneSegment.Quad(control = TonePoint(50f, 30f), to = TonePoint(54f, 12f)),
        ),
    )
    Tone.Fourth -> ToneShape(
        start = TonePoint(10f, 8f),
        segments = listOf(ToneSegment.Line(TonePoint(54f, 34f))),
    )
    Tone.Neutral -> ToneShape(
        start = TonePoint(14f, 22f),
        segments = listOf(ToneSegment.Line(TonePoint(50f, 22f))),
    )
}
