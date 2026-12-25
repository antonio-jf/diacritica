package app.diacritica.progress

import app.diacritica.data.Lang
import app.diacritica.tests.TestAttempt
import app.diacritica.tests.TestScoring
import app.diacritica.tests.TestSet
import java.text.NumberFormat

/** Plain-text summaries for the Share buttons on a test result and on Progress (no Android, so unit-tested). */
object ShareSummaries {
    private fun n(v: Int) = NumberFormat.getIntegerInstance().format(v)
    private fun name(l: Lang) = if (l == Lang.ZH) "Mandarin" else l.englishName

    /** A reviewed test: title, score, per-language scores, the reviewer's summary and the lessons it wrote. */
    fun test(a: TestAttempt, t: TestSet): String {
        val r = a.review ?: return "Diacritica test: ${t.title} (not reviewed yet)"
        return buildString {
        appendLine("Diacritica test: ${t.title}")
        appendLine("Score: ${r.score}/100 (${TestScoring.label(r.score)}) · ${a.langs.size * t.items.size} answers")
        if (a.langs.size > 1) appendLine(a.langs.joinToString(" · ") { "${name(it)} ${r.scoreFor(it)}" })
        if (r.summary.isNotBlank()) { appendLine(); appendLine(r.summary.trim()) }
        if (r.lessons.isNotEmpty()) { appendLine(); appendLine("Lessons: " + r.lessons.joinToString(", ") { it.title }) }
        }.trimEnd()
    }

    /** The Progress page for the chosen period. */
    fun progress(
        period: String,
        rounds: Int, tests: Int, accuracy: List<LangAccuracy>, errors: List<ErrorCount>,
        review: ReviewSummary, matureCards: Int, lookups: Int, savedWords: Int,
        wordsRead: Map<Lang, Int>, bookWords: Map<Lang, Int>, bookDays: Int, booksFinished: Int,
    ): String = buildString {
        appendLine("My Diacritica progress · ${period.lowercase().let { if (it == "all time") it else "last $it" }}")
        appendLine()
        appendLine("Practice: ${n(rounds)} Rehearse ${if (rounds == 1) "round" else "rounds"}, ${n(tests)} ${if (tests == 1) "test" else "tests"}")
        val acc = accuracy.filter { it.percent != null }
        if (acc.isNotEmpty()) appendLine("Accuracy: " + acc.joinToString(" · ") { "${name(it.lang)} ${it.percent}% (${n(it.right)}/${n(it.checked)})" })
        val top = errors.filter { it.count > 0 }.sortedByDescending { it.count }.take(3)
        if (top.isNotEmpty()) appendLine("Most common mistakes: " + top.joinToString(", ") { "${it.type} (${n(it.count)})" })
        if (review.reviews > 0 || matureCards > 0) {
            appendLine("Review: ${n(review.reviews)} ${if (review.reviews == 1) "card" else "cards"}" +
                (review.recallPercent?.let { ", $it% remembered" } ?: "") + ", ${n(matureCards)} mature")
        }
        appendLine("Dictionary: ${n(lookups)} words looked up, ${n(savedWords)} saved")
        val read = wordsRead.filterValues { it > 0 }
        if (read.isNotEmpty()) appendLine("Reader: " + read.entries.joinToString(" · ") { (l, v) -> "${n(v)} ${if (l == Lang.ZH) "characters" else "words"} in ${name(l)}" })
        val books = bookWords.filterValues { it > 0 }
        if (books.isNotEmpty() || booksFinished > 0) {
            append("Books: ")
            append(books.entries.joinToString(" · ") { (l, v) -> "${n(v)} ${if (l == Lang.ZH) "characters" else "words"} in ${name(l)}" })
            if (books.isNotEmpty()) append(", ")
            appendLine("${n(bookDays)} ${if (bookDays == 1) "day" else "days"} reading, ${n(booksFinished)} finished")
        }
    }.trimEnd()
}
