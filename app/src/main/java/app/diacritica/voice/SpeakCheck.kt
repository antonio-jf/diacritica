package app.diacritica.voice

import app.diacritica.rehearse.WordDiff

/** How a spoken sentence came across: what the phone heard and which of the sentence's words it recognised. */
data class SpeakResult(
    val heard: String,
    /** The sentence's words: SAME = recognised, ADDED = missed or misheard; REMOVED = heard but not in the sentence. */
    val diff: List<WordDiff.Segment>,
    val right: Int,
    val total: Int,
) {
    val perfect: Boolean get() = right == total && diff.none { it.op == WordDiff.Op.REMOVED }
}

/** Compares speech recognition with the sentence you meant to say. */
object SpeakCheck {
    /** Picks the recognizer's guess that matches [sentence] best (they're often close variants). */
    fun best(guesses: List<String>, sentence: String): SpeakResult? =
        guesses.filter { it.isNotBlank() }.map { score(it, sentence) }
            .maxWithOrNull(compareBy<SpeakResult> { it.right }.thenBy { -it.diff.count { s -> s.op == WordDiff.Op.REMOVED } })

    fun score(heard: String, sentence: String): SpeakResult {
        val diff = WordDiff.wordsOnly(heard, sentence)
        val (right, total) = WordDiff.count(diff)
        return SpeakResult(heard, diff, right, total)
    }
}
