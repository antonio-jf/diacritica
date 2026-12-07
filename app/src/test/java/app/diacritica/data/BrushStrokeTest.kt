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

    @Test fun penIsEven() {
        val w = listOf(0.1f, 0.3f, 0.5f, 0.7f).map { BrushStroke.width(it, 600f, app.diacritica.settings.StrokeStyle.PEN) }
        assertTrue(w.max() - w.min() < 0.1f)
    }

    @Test fun kaishuPressesAtCorners() {
        // A 横折: across, then down. The dabs near the corner are bigger than those mid-way along the top.
        val d = BrushStroke.dabs(listOf(floatArrayOf(100f, 800f), floatArrayOf(600f, 800f), floatArrayOf(600f, 200f)), app.diacritica.settings.StrokeStyle.KAISHU, step = 10f)
        val radii = (0 until d.size / 3).map { d[3 * it + 2] }
        val atCorner = radii[50]
        val midTop = radii[25]
        assertTrue(atCorner > midTop * 1.15f)
    }

    @Test fun kaishuDabIsFlatAndTilted() {
        val o = BrushStroke.kaishuDab(0f, 0f, 10f, n = 4)
        // The first point lies on the long axis, at the brush angle.
        assertEquals(10f * kotlin.math.cos(BrushStroke.KAISHU_ANGLE), o[0], 0.01f)
        assertEquals(10f * kotlin.math.sin(BrushStroke.KAISHU_ANGLE), o[1], 0.01f)
    }
}
