package app.diacritica.data

import app.diacritica.settings.StrokeStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Hand-drawn stroke styles: instead of filling the printed font's outline, each stroke is "written" along its
 * middle line by stamping dabs whose size follows the tool:
 * - **Brush:** a soft pen: a light press as it lands, full through the body, tapering as it lifts off; dots swell.
 * - **Kaishu:** a brush held at a fixed angle (flat, slanted dabs), so horizontals come out thin and verticals
 *   thick, with a firmer press where it lands and at corners (横折), and a sharper lift.
 * - **Pen:** an even line, like everyday handwriting.
 * Coordinates are Make Me a Hanzi's (1024 box, y up); dabs come out in screen orientation (y down).
 */
object BrushStroke {
    /** Strokes shorter than this are dots. */
    private const val DOT = 190f
    /** Kaishu: the brush tip's angle on screen (radians, pointing down-left to up-right) and its flatness. */
    const val KAISHU_ANGLE = -0.75f
    const val KAISHU_FLAT = 0.42f

    /** Full stroke width in the 1024 box (the font's strokes are about 70–110). */
    fun base(style: StrokeStyle): Float = when (style) {
        StrokeStyle.PEN -> 40f
        StrokeStyle.KAISHU -> 80f
        else -> 62f
    }

    private fun smooth(a: Float, b: Float, t: Float): Float {
        val x = ((t - a) / (b - a)).coerceIn(0f, 1f)
        return x * x * (3 - 2 * x)
    }

    /** Width (about 0–1.1, times [base]) at [t] (0–1 along the stroke) for a stroke [length] long. */
    fun width(t: Float, length: Float, style: StrokeStyle = StrokeStyle.BRUSH): Float = when (style) {
        StrokeStyle.PEN -> (0.85f + 0.15f * smooth(0f, 0.08f, t)) * (1f - 0.25f * smooth(0.85f, 1f, t))
        StrokeStyle.KAISHU ->
            if (length < DOT) (0.5f + 0.65f * smooth(0f, 0.7f, t)) * (1f - 0.3f * smooth(0.88f, 1f, t))
            // Lands with a firm press (a short swell), then the body, then lifts off sharply.
            else (0.62f + 0.38f * smooth(0f, 0.1f, t) + 0.16f * exp(-((t - 0.06f) / 0.06f).let { it * it })) * (1f - 0.72f * smooth(0.8f, 1f, t))
        else ->
            if (length < DOT) (0.55f + 0.55f * smooth(0f, 0.7f, t)) * (1f - 0.35f * smooth(0.85f, 1f, t))
            else {
                val press = 0.72f + 0.28f * smooth(0f, 0.1f, t) + 0.06f * sin((PI * (t / 0.14f).coerceIn(0f, 1f)).toFloat())
                press * (1f - 0.62f * smooth(0.78f, 1f, t))
            }
    }

    /**
     * The dabs along [median]: x, y, radius, one after another, every [step] units; their count is the array
     * size / 3. Drawing the first k of them draws the stroke up to that point. Kaishu also presses harder at
     * sharp turns of the stroke.
     */
    fun dabs(median: List<FloatArray>, style: StrokeStyle = StrokeStyle.BRUSH, step: Float = 4f): FloatArray {
        if (median.isEmpty()) return FloatArray(0)
        val base = base(style)
        val pts = median.map { floatArrayOf(it[0], 900f - it[1]) }
        val seg = pts.zipWithNext { a, b -> hypot(b[0] - a[0], b[1] - a[1]) }
        val length = seg.sum()
        if (length < 1f) return floatArrayOf(pts[0][0], pts[0][1], base * 0.55f)
        // Kaishu: where along the stroke it turns sharply (a 横折 corner, the start of a hook).
        val corners = if (style != StrokeStyle.KAISHU) emptyList() else buildList {
            var at = 0f
            for (k in 1 until pts.size - 1) {
                at += seg[k - 1]
                val a = atan2(pts[k][1] - pts[k - 1][1], pts[k][0] - pts[k - 1][0])
                val b = atan2(pts[k + 1][1] - pts[k][1], pts[k + 1][0] - pts[k][0])
                var turn = abs(b - a)
                if (turn > PI) turn = (2 * PI).toFloat() - turn
                if (turn > 0.9f) add(at)
            }
        }
        val out = ArrayList<Float>()
        var d = 0f
        var i = 0
        var walked = 0f
        while (d <= length) {
            while (i < seg.size - 1 && walked + seg[i] < d) { walked += seg[i]; i++ }
            val f = if (seg[i] > 0f) ((d - walked) / seg[i]).coerceIn(0f, 1f) else 0f
            val a = pts[i]; val b = pts[i + 1]
            val press = 1f + 0.3f * corners.sumOf { c -> exp(-((d - c) / 30f).let { it * it }).toDouble() }.toFloat()
            out += a[0] + (b[0] - a[0]) * f
            out += a[1] + (b[1] - a[1]) * f
            out += base / 2f * width(d / length, length, style) * press
            d += step
        }
        return out.toFloatArray()
    }

    /** The outline of one Kaishu dab: a flat ellipse tilted at [KAISHU_ANGLE], as [n] points (x, y, x, y…). */
    fun kaishuDab(x: Float, y: Float, r: Float, n: Int = 14): FloatArray {
        val ca = cos(KAISHU_ANGLE); val sa = sin(KAISHU_ANGLE)
        val out = FloatArray(2 * n)
        for (k in 0 until n) {
            val t = (2 * PI * k / n).toFloat()
            val ex = r * cos(t); val ey = r * KAISHU_FLAT * sin(t)
            out[2 * k] = x + ex * ca - ey * sa
            out[2 * k + 1] = y + ex * sa + ey * ca
        }
        return out
    }
}
