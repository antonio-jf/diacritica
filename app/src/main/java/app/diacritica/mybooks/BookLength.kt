package app.diacritica.mybooks

/**
 * How long each chapter of a book is, in characters, for the percentage read. Counting paragraphs instead would
 * give a contents list or a preface full of one-line paragraphs as much weight as pages of prose.
 */
class BookLength(private val chapters: Map<Int, Long>) {
    private val total = chapters.values.sum()

    /**
     * 0–1: the text above a place in the book. [lengths] are the paragraph lengths of [chapter]; the place is
     * [within] (0–1) into [paragraph]. [end]: the last line of [chapter] is on the screen, so all of it counts.
     */
    fun progress(chapter: Int, lengths: List<Int>, paragraph: Int, within: Float, end: Boolean = false): Float {
        if (total <= 0) return 0f
        val here = chapters[chapter] ?: 0L
        val before = chapters.entries.sumOf { if (it.key < chapter) it.value else 0L }
        val read = if (end) here.toDouble() else
            lengths.take(paragraph).sumOf { it.toLong() } + (lengths.getOrNull(paragraph) ?: 0) * within.coerceIn(0f, 1f).toDouble()
        return ((before + read.coerceAtMost(here.toDouble())) / total).toFloat().coerceIn(0f, 1f)
    }
}
