package app.diacritica.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrushStrokeTest {
    @Test fun aLineIsStampedAlongItsLengthAndFlipped() {
        val d = BrushStroke.dabs(listOf(floatArrayOf(100f, 500f), floatArrayOf(700f, 500f)), step = 10f)
        assertEquals(0, d.size % 3)
        assertTrue(d.size / 3 >= 60)
        assertEquals(100f, d[0], 0.01f)
        assertEquals(400f, d[1], 0.01f) // 900 − 500
        assertEquals(400f, d[d.size - 2], 0.01f)
    }

    @Test fun pressBodyAndLift() {
        val len = 600f
        val start = BrushStroke.width(0f, len)
        val body = BrushStroke.width(0.5f, len)
        val end = BrushStroke.width(1f, len)
        assertTrue(start < body)
        assertTrue(end < 0.5f * body)
        assertEquals(1f, body, 0.05f)
    }

    @Test fun dotsSwellTowardsTheEnd() {
        assertTrue(BrushStroke.width(0.8f, 120f) > BrushStroke.width(0f, 120f))
    }

    @Test fun singlePointStillDraws() {
        assertEquals(3, BrushStroke.dabs(listOf(floatArrayOf(512f, 512f))).size)
    }
}
