package app.diacritica.ui.components

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import app.diacritica.R
import app.diacritica.data.Lang
import app.diacritica.progress.ErrorCount
import app.diacritica.progress.LangAccuracy
import app.diacritica.progress.ReviewSummary
import app.diacritica.tests.TestAttempt
import app.diacritica.tests.TestScoring
import app.diacritica.tests.TestSet
import app.diacritica.ui.theme.PolyColors
import java.io.File
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date

/**
 * Small dashboard images for sharing a test result or Progress: drawn with the app's current theme colors on a
 * Canvas, saved as a JPEG in the cache and sent with the text summary.
 */
object ShareCards {
    /** The theme colors a card is drawn with (ARGB). */
    data class Palette(val ground: Int, val surface: Int, val ink: Int, val muted: Int, val line: Int, val accent: Int) {
        companion object {
            fun from(c: PolyColors) = Palette(c.ground.toArgb(), c.surface.toArgb(), c.ink.toArgb(), c.inkMuted.toArgb(), c.line.toArgb(), c.accent.toArgb())
        }
    }

    /** What the Progress card shows. */
    data class ProgressData(
        val period: String,
        val rounds: Int, val tests: Int,
        val accuracy: List<LangAccuracy>, val errors: List<ErrorCount>,
        val review: ReviewSummary, val matureCards: Int,
        val lookups: Int, val savedWords: Int,
        val wordsRead: Map<Lang, Int>, val bookWords: Map<Lang, Int>, val booksFinished: Int,
    )

    private const val W = 1080
    private const val P = 72f

    private class Fonts(private val context: Context) {
        private fun f(id: Int, fallback: Typeface) = runCatching { ResourcesCompat.getFont(context, id) }.getOrNull() ?: fallback
        val serif = f(R.font.source_serif_600, Typeface.SERIF)
        val body = f(R.font.inter_400, Typeface.SANS_SERIF)
        val bold = f(R.font.inter_600, Typeface.DEFAULT_BOLD)
    }

    /**
     * Draws with [c] (null = only measure) and returns the height used. Every draw call goes through the
     * nullable canvas, so measuring and drawing share one layout.
     */
    private class Pen(val c: Canvas?, val pal: Palette, val fonts: Fonts) {
        var y = P
        val nf: NumberFormat = NumberFormat.getIntegerInstance()

        fun paint(size: Float, color: Int, face: Typeface) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color; typeface = face }
        fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }
        fun alpha(color: Int, a: Float) = (color and 0x00FFFFFF) or ((a * 255).toInt() shl 24)

        /** One line of text with its top at [y]; returns its height. */
        fun text(s: String, x: Float, top: Float, p: TextPaint, alignRight: Boolean = false): Float {
            val fm = p.fontMetrics
            val drawX = if (alignRight) x - p.measureText(s) else x
            c?.drawText(s, drawX, top - fm.ascent, p)
            return fm.descent - fm.ascent
        }

        /** Wrapped text, at most [maxLines], at the current y; moves y down. */
        fun para(s: String, p: TextPaint, maxLines: Int, width: Float = W - 2 * P, spacing: Float = 1.2f) {
            val l = StaticLayout.Builder.obtain(s, 0, s.length, p, width.toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, spacing)
                .setMaxLines(maxLines).setEllipsize(TextUtils.TruncateAt.END).build()
            c?.let { it.save(); it.translate(P, y); l.draw(it); it.restore() }
            y += l.height
        }

        fun header(kicker: String, title: String, sub: String) {
            val k = paint(28f, pal.accent, fonts.bold).apply { letterSpacing = 0.18f }
            y += text("DIACRITICA  ·  $kicker".uppercase(), P, y, k) + 18
            para(title, paint(72f, pal.ink, fonts.serif), 2, spacing = 1.05f)
            y += 10
            y += text(sub, P, y, paint(32f, pal.muted, fonts.body)) + 44
        }

        fun section(label: String) {
            y += text(label.uppercase(), P, y, paint(26f, pal.muted, fonts.bold).apply { letterSpacing = 0.14f }) + 20
        }

        /** Big-number tiles in one row. */
        fun tiles(items: List<Pair<String, String>>) {
            val gap = 20f
            val w = (W - 2 * P - gap * (items.size - 1)) / items.size
            val h = 188f
            items.forEachIndexed { i, (num, label) ->
                val x = P + i * (w + gap)
                c?.drawRoundRect(RectF(x, y, x + w, y + h), 28f, 28f, fill(pal.surface))
                text(num, x + 28, y + 30, paint(if (num.length > 5) 48f else 60f, pal.ink, fonts.serif))
                val lp = paint(26f, pal.muted, fonts.body)
                val l = StaticLayout.Builder.obtain(label, 0, label.length, lp, (w - 56).toInt()).setMaxLines(2)
                    .setEllipsize(TextUtils.TruncateAt.END).build()
                c?.let { it.save(); it.translate(x + 28, y + 110); l.draw(it); it.restore() }
            }
            y += h + 48
        }

        /** A labelled bar: [fraction] of the track filled, [value] on the right. */
        fun bar(label: String, fraction: Float, value: String, color: Int = pal.accent) {
            val lp = paint(34f, pal.ink, fonts.body)
            val vp = paint(34f, pal.ink, fonts.bold)
            val labelW = 260f
            val valueW = 150f
            val shown = TextUtils.ellipsize(label, lp, labelW - 16, TextUtils.TruncateAt.END).toString()
            val lh = text(shown, P, y, lp)
            text(value, W - P, y, vp, alignRight = true)
            val trackL = P + labelW
            val trackR = W - P - valueW
            val cy = y + lh / 2
            c?.drawRoundRect(RectF(trackL, cy - 11, trackR, cy + 11), 11f, 11f, fill(pal.line))
            val f = fraction.coerceIn(0f, 1f)
            if (f > 0f) c?.drawRoundRect(RectF(trackL, cy - 11, trackL + maxOf(22f, (trackR - trackL) * f), cy + 11), 11f, 11f, fill(color))
            y += lh + 26
        }

        fun note(s: String) { para(s, paint(32f, pal.muted, fonts.body), 3); y += 8 }

        fun footer() {
            y += 24
            c?.drawRect(P, y, W - P, y + 2, fill(pal.line))
            y += 26
            val d = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date())
            val p = paint(26f, pal.muted, fonts.body)
            text("Shared from Diacritica", P, y, p)
            y += text(d, W - P, y, p, alignRight = true)
            y += P - 16
        }
    }

    private fun langName(l: Lang) = l.nativeName

    private fun render(context: Context, pal: Palette, draw: Pen.() -> Unit): Bitmap {
        val fonts = Fonts(context)
        val height = Pen(null, pal, fonts).apply(draw).y.toInt()
        val bmp = Bitmap.createBitmap(W, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(pal.ground)
        Pen(canvas, pal, fonts).draw()
        return bmp
    }

    fun progress(context: Context, pal: Palette, d: ProgressData): Bitmap = render(context, pal) {
        val sub = if (d.period.equals("All time", true)) "All time" else "Last ${d.period}"
        header("Progress", "My progress", sub)
        tiles(listOf(
            nf.format(d.rounds) to (if (d.rounds == 1) "Rehearse round" else "Rehearse rounds"),
            nf.format(d.tests) to (if (d.tests == 1) "test" else "tests"),
            nf.format(d.review.reviews) to "cards reviewed",
            nf.format(d.lookups) to "words looked up",
        ))

        section("Accuracy")
        val acc = d.accuracy.filter { it.percent != null }.sortedByDescending { it.checked }.take(6)
        if (acc.isEmpty()) note("No checked answers in this period yet.")
        acc.forEach { a -> bar(langName(a.lang), (a.percent ?: 0) / 100f, "${a.percent}%") }
        y += 20

        val top = d.errors.filter { it.count > 0 }.sortedByDescending { it.count }.take(3)
        if (top.isNotEmpty()) {
            section("Most common mistakes")
            val max = top.first().count.toFloat()
            top.forEach { e -> bar(e.type.replaceFirstChar { it.uppercase() }, e.count / max, nf.format(e.count), alpha(pal.accent, 0.55f)) }
            y += 20
        }

        val read = (d.wordsRead.keys + d.bookWords.keys).associateWith { (d.wordsRead[it] ?: 0) + (d.bookWords[it] ?: 0) }.filterValues { it > 0 }
        val extra = mutableListOf<Pair<String, String>>()
        d.review.recallPercent?.let { extra += "$it%" to "remembered in Review" }
        extra += nf.format(d.matureCards) to "mature cards"
        extra += nf.format(d.savedWords) to "saved words"
        if (read.isNotEmpty()) extra += nf.format(read.values.sum()) to "words read" else if (d.booksFinished > 0) extra += nf.format(d.booksFinished) to "books finished"
        section("Review and reading")
        tiles(extra.take(4))
        if (read.size > 1 || read.keys.any { it == Lang.ZH }) {
            note(read.entries.joinToString("  ·  ") { (l, v) -> "${langName(l)} ${nf.format(v)}${if (l == Lang.ZH) " characters" else ""}" })
        }
        footer()
    }

    fun test(context: Context, pal: Palette, a: TestAttempt, t: TestSet): Bitmap = render(context, pal) {
        val r = a.review
        header("Test result", t.title, "${a.langs.size * t.items.size} answers · ${a.langs.joinToString(", ") { langName(it) }}")
        if (r != null) {
            // Score ring and its label.
            val d = 280f
            val stroke = 26f
            val ring = RectF(P + stroke / 2, y + stroke / 2, P + d - stroke / 2, y + d - stroke / 2)
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND }
            c?.drawArc(ring, 0f, 360f, false, ringPaint.apply { color = pal.line })
            c?.drawArc(ring, -90f, 360f * r.score / 100f, false, ringPaint.apply { color = pal.accent })
            val sp = paint(96f, pal.ink, fonts.serif)
            val sw = sp.measureText("${r.score}")
            val fm = sp.fontMetrics
            c?.drawText("${r.score}", P + d / 2 - sw / 2, y + d / 2 - (fm.ascent + fm.descent) / 2, sp)
            val rx = P + d + 48
            val lh = text(TestScoring.label(r.score), rx, y + 70, paint(60f, pal.ink, fonts.serif))
            text("${r.score} / 100", rx, y + 70 + lh + 6, paint(34f, pal.muted, fonts.body))
            y += d + 48

            if (a.langs.size > 1) {
                section("By language")
                a.langs.forEach { l -> val s = r.scoreFor(l); bar(langName(l), s / 100f, "$s") }
                y += 20
            }
            if (r.summary.isNotBlank()) {
                section("Review")
                para(r.summary.trim(), paint(32f, pal.ink, fonts.body), 5, spacing = 1.25f)
                y += 36
            }
            if (r.lessons.isNotEmpty()) {
                section("Lessons written for me")
                r.lessons.take(3).forEach { l -> para("•  ${l.title}", paint(34f, pal.ink, fonts.body), 1); y += 10 }
                y += 20
            }
        }
        footer()
    }

    /** Saves [bmp] as a JPEG in the cache and opens the share sheet with it and [text]. */
    fun share(context: Context, bmp: Bitmap, text: String, name: String) {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "$name.jpg")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        bmp.recycle()
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND).setType("image/jpeg")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, text)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newUri(context.contentResolver, name, uri)
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
}
