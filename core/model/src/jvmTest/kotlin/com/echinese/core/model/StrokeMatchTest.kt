package com.echinese.core.model

import com.echinese.core.model.algo.StrokeMatch
import com.echinese.core.model.algo.StrokeMatch.Point
import com.echinese.core.model.algo.StrokeMatch.Verdict
import kotlin.test.Test
import kotlin.test.assertEquals

class StrokeMatchTest {
    private val pie = listOf(Point(50f, 14f), Point(50f, 27f), Point(50f, 40f), Point(48.5f, 52f), Point(44f, 64f), Point(36f, 75f), Point(22f, 86f))

    @Test fun 沿中线描写合格() = assertEquals(Verdict.Ok, StrokeMatch.judge(pie.map { Point(it.x + 2, it.y + 1) }, pie))
    @Test fun 方向写反() = assertEquals(Verdict.WrongStart, StrokeMatch.judge(pie.reversed(), pie))
    @Test fun 整体偏离() = assertEquals(Verdict.OffPath, StrokeMatch.judge(listOf(Point(50f, 14f), Point(70f, 40f), Point(60f, 70f), Point(22f, 86f)), pie))
    @Test fun 点太少() = assertEquals(Verdict.TooShort, StrokeMatch.judge(listOf(Point(50f, 14f), Point(22f, 86f)), pie))
    @Test fun 终点不到位() = assertEquals(Verdict.WrongEnd, StrokeMatch.judge(pie.take(4), pie))
}
