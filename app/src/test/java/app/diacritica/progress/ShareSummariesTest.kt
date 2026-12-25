package app.diacritica.progress

import app.diacritica.data.Lang
import app.diacritica.rehearse.Verdict
import app.diacritica.tests.AnswerReview
import app.diacritica.tests.Lesson
import app.diacritica.tests.TestAttempt
import app.diacritica.tests.TestReview
import app.diacritica.tests.TestSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareSummariesTest {
    private val set = TestSet("t1", "Passato prossimo", "B1", 3, "mixed", "", items = emptyList())

    @Test fun testResult() {
        val a = TestAttempt(
            id = 1, testId = "t1", title = "Passato prossimo", source = Lang.EN, langs = listOf(Lang.IT, Lang.ZH), startedAt = 0,
            review = TestReview(
                answers = listOf(
                    AnswerReview(0, Lang.IT, "Sono andato", 90, Verdict.CORRECT),
                    AnswerReview(0, Lang.ZH, "我去了", 70, Verdict.ACCEPTABLE),
                ),
                summary = "Good work with essere.",
                lessons = listOf(Lesson(title = "Essere or avere", explanation = "")),
            ),
        )
        val s = ShareSummaries.test(a, set)
        assertTrue(s, s.startsWith("Diacritica test: Passato prossimo"))
        assertTrue(s, s.contains("Score: 80/100 (Good)"))
        assertTrue(s, s.contains("Italian 90 · Mandarin 70"))
        assertTrue(s, s.contains("Good work with essere.") && s.contains("Lessons: Essere or avere"))
    }

    @Test fun progress() {
        val s = ShareSummaries.progress(
            "30 days", rounds = 12, tests = 1,
            accuracy = listOf(LangAccuracy(Lang.FR, 41, 50, 52), LangAccuracy(Lang.DE, 0, 0, 3)),
            errors = listOf(ErrorCount("gender", 7, emptyMap()), ErrorCount("tones", 9, emptyMap())),
            review = ReviewSummary(100, 88, emptyMap()), matureCards = 40, lookups = 230, savedWords = 31,
            wordsRead = mapOf(Lang.ZH to 1200), bookWords = emptyMap(), bookDays = 0, booksFinished = 0,
        )
        assertTrue(s, s.startsWith("My Diacritica progress · last 30 days"))
        assertTrue(s, s.contains("12 Rehearse rounds, 1 test"))
        assertTrue(s, s.contains("French 82% (41/50)"))
        assertFalse(s, s.contains("German")) // nothing checked
        assertTrue(s, s.contains("Most common mistakes: tones (9), gender (7)"))
        assertTrue(s, s.contains("Review: 100 cards, 88% remembered, 40 mature"))
        assertTrue(s, s.contains("characters in Mandarin"))
        assertFalse(s, s.contains("Books:"))
        assertEquals(s, s.trimEnd())
    }
}
