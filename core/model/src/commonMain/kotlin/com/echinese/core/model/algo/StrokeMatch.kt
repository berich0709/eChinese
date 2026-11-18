package com.echinese.core.model.algo

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * 描红的一笔是否合格（纯几何，坐标系 0–100）。
 * 描红插件在落笔时用它给即时反馈，判分规则 stroke 用它复核，两边保证同一个算法。
 */
object StrokeMatch {
    data class Point(val x: Float, val y: Float)

    data class Tolerance(val start: Float = 16f, val end: Float = 18f, val mean: Float = 9f, val minPoints: Int = 3)

    enum class Verdict { Ok, TooShort, WrongStart, WrongEnd, OffPath }

    /** [track] 是用户这一笔的轨迹点，[median] 是标准笔画的中线点列（按书写方向）。 */
    fun judge(track: List<Point>, median: List<Point>, t: Tolerance = Tolerance()): Verdict {
        if (track.size < t.minPoints || median.size < 2) return Verdict.TooShort
        if (distance(track.first(), median.first()) > t.start) return Verdict.WrongStart
        if (distance(track.last(), median.last()) > t.end) return Verdict.WrongEnd
        val mean = track.sumOf { distanceToPolyline(it, median).toDouble() } / track.size
        return if (mean < t.mean) Verdict.Ok else Verdict.OffPath
    }

    fun distance(a: Point, b: Point): Float = hypot(a.x - b.x, a.y - b.y)

    fun distanceToPolyline(p: Point, line: List<Point>): Float {
        var best = Float.MAX_VALUE
        for (i in 1 until line.size) best = min(best, distanceToSegment(p, line[i - 1], line[i]))
        return best
    }

    private fun distanceToSegment(p: Point, a: Point, b: Point): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len2 = dx * dx + dy * dy
        val t = if (len2 == 0f) 0f else max(0f, min(1f, ((p.x - a.x) * dx + (p.y - a.y) * dy) / len2))
        return distance(p, Point(a.x + t * dx, a.y + t * dy))
    }
}
