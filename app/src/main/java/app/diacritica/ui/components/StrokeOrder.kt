package app.diacritica.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.diacritica.DiacriticaApp
import app.diacritica.data.StrokeGlyph
import app.diacritica.ui.theme.Diacritica
import app.diacritica.ui.theme.Han
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.map
import androidx.compose.runtime.collectAsState

/**
 * Stroke order for the Chinese characters of [word]: one tab per character (when there are several), each
 * drawn stroke by stroke in a practice grid, with play and step controls.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StrokeOrderSection(word: String, modifier: Modifier = Modifier, label: Boolean = true) {
    val chars = remember(word) {
        buildList { var i = 0; while (i < word.length) { val cp = word.codePointAt(i); if (Han.isHan(cp) && cp !in 0x3000..0x303F && cp !in 0xFF01..0xFF65) add(String(Character.toChars(cp))); i += Character.charCount(cp) } }.distinct()
    }
    if (chars.isEmpty()) return
    var tab by remember(word) { mutableIntStateOf(0) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label) SectionLabel("Stroke order")
        if (chars.size > 1) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            chars.forEachIndexed { i, ch -> PolyChip(ch, tab == i, { tab = i }) }
        }
        androidx.compose.runtime.key(chars[tab]) { StrokeOrder(chars[tab]) }
    }
}

/** "Stroke order ▸": opens the stroke order of [word]'s characters in place (Dictionary results). */
@Composable
fun StrokeOrderToggle(word: String, modifier: Modifier = Modifier) {
    if (word.none { Han.isHan(it.code) }) return
    val c = Diacritica.colors
    var open by androidx.compose.runtime.saveable.rememberSaveable(word) { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(top = 4.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
                .clickable(role = androidx.compose.ui.semantics.Role.Button) { open = !open }.padding(vertical = 6.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.material3.Icon(PolyIcons.Pencil, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
            androidx.compose.foundation.layout.Spacer(Modifier.width(6.dp))
            Text(if (open) "Hide stroke order" else "Stroke order ▸", style = captionStyle(c.accent))
        }
        if (open) StrokeOrderSection(word, label = false)
    }
}

/** One character drawn stroke by stroke: it plays once when shown; Play, ‹ and › replay or step through it. */
@Composable
fun StrokeOrder(char: String, size: Dp = 220.dp) {
    val container = (LocalContext.current.applicationContext as DiacriticaApp).container
    var glyph by remember(char) { mutableStateOf<StrokeGlyph?>(null) }
    var loaded by remember(char) { mutableStateOf(false) }
    LaunchedEffect(char) { glyph = runCatching { container.strokes.get(char) }.getOrNull(); loaded = true }
    val c = Diacritica.colors
    val g = glyph
    if (g == null) {
        if (loaded) Text("No stroke data for $char.", style = captionStyle())
        return
    }
    val n = g.strokes.size
    // Strokes finished, and how far the next one is drawn (0–1).
    var done by remember(char) { mutableIntStateOf(0) }
    val progress = remember(char) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    var playing by remember(char) { mutableStateOf(false) }
    val lengths = remember(g) { g.medians.map { m -> m.zipWithNext { a, b -> kotlin.math.hypot(b[0] - a[0], b[1] - a[1]) }.sum() } }

    fun play(from: Int = 0) {
        job?.cancel()
        job = scope.launch {
            playing = true
            done = from
            for (i in from until n) {
                progress.snapTo(0f)
                // Long strokes take longer, like a brush: 0.35–0.9 s.
                progress.animateTo(1f, tween((350 + lengths[i] * 0.6f).toInt().coerceAtMost(900), easing = LinearEasing))
                done = i + 1
                delay(150)
            }
            progress.snapTo(0f)
            playing = false
        }
    }
    fun show(k: Int) { job?.cancel(); playing = false; scope.launch { progress.snapTo(0f) }; done = k.coerceIn(0, n) }
    LaunchedEffect(char) { play() }
    // Brush, Kaishu, Pen or Print: Settings › Appearance › Stroke order style.
    val styleFlow = remember { container.settings.settings.map { it.strokeStyle } }
    val style by styleFlow.collectAsState(initial = app.diacritica.settings.StrokeStyle.BRUSH)

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(size).semantics { contentDescription = "Stroke order of $char: $n strokes" }) {
            // A stroke is drawn only while it's being animated (below 1): at 1 it has just finished and is
            // about to count as done, so the next stroke never shows filled in before its turn.
            val p = progress.value
            StrokeCanvas(g, done, if (playing && done < n && p < 1f) p else 0f, Modifier.size(size), c.ink, c.accent, c.line, style)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            PolyIconButton(PolyIcons.ChevronLeft, "Previous stroke", { show(done - 1) }, tint = c.accent)
            PolyIconButton(if (playing) PolyIcons.Stop else PolyIcons.Play, if (playing) "Stop" else "Play the strokes", { if (playing) show(n) else play() }, tint = c.accent)
            PolyIconButton(PolyIcons.ChevronRight, "Next stroke", { show(done + 1) }, tint = c.accent)
            Text(
                if (playing) "Stroke ${(done + 1).coerceAtMost(n)} of $n" else if (done in 1 until n) "Stroke $done of $n" else if (n == 1) "1 stroke" else "$n strokes",
                style = captionStyle(), modifier = Modifier.padding(start = 6.dp),
            )
        }

    }
}

/** The grid, the character in light grey, the finished strokes in ink and the current one being drawn. */
@Composable
private fun StrokeCanvas(
    g: StrokeGlyph, done: Int, progress: Float, modifier: Modifier,
    ink: androidx.compose.ui.graphics.Color, accent: androidx.compose.ui.graphics.Color, line: androidx.compose.ui.graphics.Color,
    style: app.diacritica.settings.StrokeStyle = app.diacritica.settings.StrokeStyle.BRUSH,
) {
    // Hand-drawn styles: each stroke as dabs along its middle (see BrushStroke), one path per stroke.
    val brush = style != app.diacritica.settings.StrokeStyle.PRINT
    val dabs = remember(g, style) { if (brush) g.medians.map { app.diacritica.data.BrushStroke.dabs(it, style) } else emptyList() }
    val brushPaths = remember(g, style) { dabs.map { d -> dabPath(d, d.size / 3, style) } }
    // Parsed once per character, in Make Me a Hanzi's 1024 units; scaled when drawn.
    val outlines = remember(g) {
        g.strokes.map { d ->
            val p = PathParser().parsePathString(d).toPath().asAndroidPath()
            p.transform(android.graphics.Matrix().apply { setScale(1f, -1f); postTranslate(0f, 900f) })
            p.asComposePath()
        }
    }
    val medians = remember(g) {
        g.medians.map { m ->
            android.graphics.Path().apply {
                m.forEachIndexed { i, pt -> if (i == 0) moveTo(pt[0], 900f - pt[1]) else lineTo(pt[0], 900f - pt[1]) }
            }
        }
    }
    Canvas(modifier) {
        val s = size.minDimension / 1024f
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
        val w = size.minDimension
        // 米字格: the practice grid.
        drawRect(line, style = Stroke(2f))
        drawLine(line, Offset(w / 2, 0f), Offset(w / 2, w), 1.5f, pathEffect = dash)
        drawLine(line, Offset(0f, w / 2), Offset(w, w / 2), 1.5f, pathEffect = dash)
        drawLine(line, Offset(0f, 0f), Offset(w, w), 1f, pathEffect = dash)
        drawLine(line, Offset(w, 0f), Offset(0f, w), 1f, pathEffect = dash)
        scale(s, s, pivot = Offset.Zero) {
        if (brush) {
            brushPaths.forEachIndexed { i, p -> drawPath(p, if (i < done) ink else line.copy(alpha = 0.55f)) }
            if (done < brushPaths.size && progress > 0f) {
                val d = dabs[done]
                drawPath(dabPath(d, ((d.size / 3) * progress).toInt().coerceAtLeast(1), style), accent)
            }
            return@scale
        }
        outlines.forEachIndexed { i, p ->
            when {
                i < done -> drawPath(p, ink)
                else -> drawPath(p, line.copy(alpha = 0.55f))
            }
        }
        // The stroke being drawn: a thick brush along its middle line, kept inside the stroke's outline.
        if (done < outlines.size && progress > 0f) {
            val measure = android.graphics.PathMeasure(medians[done], false)
            val part = android.graphics.Path()
            measure.getSegment(0f, measure.length * progress, part, true)
            clipPath(outlines[done]) {
                drawPath(part.asComposePath(), accent, style = Stroke(width = 150f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        }
    }
}


/** The first [count] dabs (x, y, radius) as one path: round dabs, or flat slanted ones for Kaishu. */
private fun dabPath(d: FloatArray, count: Int, style: app.diacritica.settings.StrokeStyle): androidx.compose.ui.graphics.Path {
    val p = android.graphics.Path()
    for (k in 0 until count.coerceAtMost(d.size / 3)) {
        val x = d[3 * k]; val y = d[3 * k + 1]; val r = d[3 * k + 2]
        if (style == app.diacritica.settings.StrokeStyle.KAISHU) {
            val o = app.diacritica.data.BrushStroke.kaishuDab(x, y, r)
            p.moveTo(o[0], o[1])
            for (j in 1 until o.size / 2) p.lineTo(o[2 * j], o[2 * j + 1])
            p.close()
        } else p.addCircle(x, y, r, android.graphics.Path.Direction.CW)
    }
    return p.asComposePath()
}
