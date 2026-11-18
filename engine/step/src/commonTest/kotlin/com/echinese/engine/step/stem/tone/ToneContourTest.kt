package com.echinese.engine.step.stem.tone

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ToneContourTest {
    @Test
    fun toneNumbersMapToContours() {
        assertEquals(Tone.First, Tone.from(1))
        assertEquals(Tone.Second, Tone.from(2))
        assertEquals(Tone.Third, Tone.from(3))
        assertEquals(Tone.Fourth, Tone.from(4))
        assertEquals(Tone.Neutral, Tone.from(0))
        assertEquals(Tone.Neutral, Tone.from(5))
        assertNull(Tone.from(null))
        assertNull(Tone.from(6))
    }

    @Test
    fun gridUsesFiveReferenceLevels() {
        assertEquals(5, CONTOUR_GRID_LEVELS.size)
        assertEquals(CONTOUR_GRID_LEVELS.sorted(), CONTOUR_GRID_LEVELS)
        assertEquals(CONTOUR_GRID_LEVELS.first(), 6f)
        assertEquals(CONTOUR_GRID_LEVELS.last(), 34f)
    }

    @Test
    fun firstToneIsHighAndFlat() {
        val shape = toneShape(Tone.First)
        assertEquals(8f, shape.start.y)
        shape.segments.forEach { assertEquals(8f, it.to.y) }
        assertTrue(shape.start.x < shape.segments.last().to.x)
    }

    @Test
    fun secondToneRisesFromMidToHigh() {
        val shape = toneShape(Tone.Second)
        assertEquals(22f, shape.start.y)
        assertEquals(8f, shape.segments.last().to.y)
        assertTrue(shape.segments.last().to.y < shape.start.y)
    }

    @Test
    fun thirdToneFallsThenRises() {
        val shape = toneShape(Tone.Third)
        assertEquals(22f, shape.start.y)
        val fall = shape.segments[0] as ToneSegment.Quad
        val rise = shape.segments[1] as ToneSegment.Quad
        assertTrue(fall.control.y > shape.start.y, "三声先降")
        assertTrue(rise.to.y < fall.to.y, "三声后升")
        assertEquals(12f, rise.to.y)
    }

    @Test
    fun fourthToneFallsFromHighToLow() {
        val shape = toneShape(Tone.Fourth)
        assertEquals(8f, shape.start.y)
        assertEquals(34f, shape.segments.last().to.y)
        assertTrue(shape.segments.last().to.y > shape.start.y)
    }

    @Test
    fun neutralToneIsShortAndMidLevel() {
        val shape = toneShape(Tone.Neutral)
        assertEquals(22f, shape.start.y)
        shape.segments.forEach { assertEquals(22f, it.to.y) }
        assertTrue(shape.start.x > 10f, "轻声比四声短")
    }

    @Test
    fun allContoursStayInTheViewBox() {
        Tone.entries.forEach { tone ->
            val shape = toneShape(tone)
            val points = listOf(shape.start) +
                shape.segments.flatMap { segment ->
                    when (segment) {
                        is ToneSegment.Line -> listOf(segment.to)
                        is ToneSegment.Quad -> listOf(segment.control, segment.to)
                    }
                }
            points.forEach { point ->
                assertTrue(point.x in 0f..CONTOUR_VIEW_WIDTH, "${tone.name} x=${point.x}")
                assertTrue(point.y in 0f..CONTOUR_VIEW_HEIGHT, "${tone.name} y=${point.y}")
            }
        }
    }
}
