package app.diacritica.data

import java.text.BreakIterator
import java.util.Locale

/**
 * The bit of a passage shown (and saved) with a looked-up word: its sentence, and when that sentence is long
 * (Saramago's run on for a page, joined by commas), a window of about [MAX] characters around the word, cut at
 * clause or word boundaries and marked with "…".
 */
object Passage {
    const val MAX = 220
    private const val ELLIPSIS = "…"
    private val clauseEnd = ",;:—–，、；：".toSet()

    /** The sentence of [text] around character [offset], trimmed to [max] around it. */
    fun around(text: String, offset: Int, locale: Locale, max: Int = MAX): String {
        if (text.isEmpty()) return ""
        val it = BreakIterator.getSentenceInstance(locale)
        it.setText(text)
        val o = offset.coerceIn(0, text.length - 1)
        val end = it.following(o).let { e -> if (e == BreakIterator.DONE) text.length else e }
        val start = it.previous().let { s -> if (s == BreakIterator.DONE) 0 else s }.coerceAtMost(end)
        val raw = text.substring(start, end)
        val lead = raw.length - raw.trimStart().length
        val sentence = raw.trim().replace('\n', ' ')
        return snippet(sentence, (o - start - lead).coerceIn(0, maxOf(sentence.length - 1, 0)), max)
    }

    /** [text] trimmed to about [max] characters around the first occurrence of [word] (or its start). */
    fun snippet(text: String, word: String?, max: Int = MAX): String {
        if (text.length <= max) return text
        val at = word?.takeIf { it.isNotBlank() }?.let { text.indexOf(it, ignoreCase = true) }?.takeIf { it >= 0 } ?: 0
        return snippet(text, at, max)
    }

    /** [text] trimmed to about [max] characters around character [center]. */
    fun snippet(text: String, center: Int, max: Int = MAX): String {
        if (text.length <= max) return text
        val c = center.coerceIn(0, text.length - 1)
        // A bit more context before the word than after it.
        var a = (c - max * 2 / 5).coerceAtLeast(0)
        var b = (a + max).coerceAtMost(text.length)
        a = (b - max).coerceAtLeast(0)
        val margin = 12
        // Start: the first clause start after a (before the word); else the next word start.
        if (a > 0) {
            val clause = (a until (c - margin).coerceAtLeast(a)).firstOrNull { text[it] in clauseEnd }
            a = when {
                clause != null -> clause + 1
                else -> (a until c).firstOrNull { text[it].isWhitespace() }?.plus(1) ?: a
            }
            while (a < c && text[a].isWhitespace()) a++
        }
        // End: the last clause end before b (after the word); else the last word end.
        if (b < text.length) {
            val clause = ((c + margin).coerceAtMost(b) until b).lastOrNull { text[it] in clauseEnd }
            b = when {
                clause != null -> clause + 1
                else -> (c until b).lastOrNull { text[it].isWhitespace() } ?: b
            }
        }
        var s = text.substring(a, b).trim().trimEnd(*clauseEnd.toCharArray()).trimEnd()
        if (a > 0) s = ELLIPSIS + s
        if (b < text.length) s += ELLIPSIS
        return s
    }
}
