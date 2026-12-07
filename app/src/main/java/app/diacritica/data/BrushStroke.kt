package app.diacritica.data

import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Brush-style strokes: instead of filling the printed font's outline, each stroke is "written" along its
 * middle line by stamping round dabs whose size follows a pen: a light press as it lands, full width through
 * the body, and a taper where the brush lifts off. Short strokes (dots) swell towards their end.
 * Coordinates are Make Me a Hanzi's (1024 box, y up); the dabs come out in screen orientation (y down).
 */
object BrushStroke {
    /** Full width of a stroke, in the 1024 box: a pen, a bit lighter than the font's 70–110. */
    const val BASE = 62f
    /** Strokes shorter than this are dots. */
    private const val DOT = 190f

    private fun smooth(a: Float, b: Float, t: Float): Float {
        val x = ((t - a) / (b - a)).coerceIn(0f, 1f)
        return x * x * (3 - 2 * x)
    }

    /** Width (0–~1.1, times [BASE]) at [t] (0–1 along the stroke) for a stroke [length] long. */
    fun width(t: Float, length: Float): Float =
        if (length < DOT) (0.55f + 0.55f * smooth(0f, 0.7f, t)) * (1f - 0.35f * smooth(0.85f, 1f, t))
        else {
            // Landing: a small press (the "dun" at the start), then the body, then lifting off.
            val press = 0.72f + 0.28f * smooth(0f, 0.1f, t) + 0.06f * sin((PI * (t / 0.14f).coerceIn(0f, 1f)).toFloat())
            val lift = 1f - 0.62f * smooth(0.78f, 1f, t)
            press * lift
        }

    /**
     * The dabs along [median]: x, y, radius, one after another, every [step] units; their count is the array
     * size / 3. Drawing the first k of them draws the stroke up to that point.
     */
    fun dabs(median: List<FloatArray>, step: Float = 4f): FloatArray {
        if (median.isEmpty()) return FloatArray(0)
        val pts = median.map { floatArrayOf(it[0], 900f - it[1]) }
        val seg = pts.zipWithNext { a, b -> hypot(b[0] - a[0], b[1] - a[1]) }
        val length = seg.sum()
        if (length < 1f) return floatArrayOf(pts[0][0], pts[0][1], BASE * 0.55f)
        val out = ArrayList<Float>()
        var d = 0f
        var i = 0
        var walked = 0f
        while (d <= length) {
            while (i < seg.size - 1 && walked + seg[i] < d) { walked += seg[i]; i++ }
            val f = if (seg[i] > 0f) ((d - walked) / seg[i]).coerceIn(0f, 1f) else 0f
            val a = pts[i]; val b = pts[i + 1]
            out += a[0] + (b[0] - a[0]) * f
            out += a[1] + (b[1] - a[1]) * f
            out += BASE / 2f * width(d / length, length)
            d += step
        }
        return out.toFloatArray()
    }
}
