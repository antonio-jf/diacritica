package app.diacritica.tests

import org.junit.Assert.assertEquals
import org.junit.Test

class LessonPromptTest {
    @Test fun requestIsNeverTheVisibleWhy() {
        // Stored before the prompt field existed.
        val old = Lesson(title = "把", why = "You asked: 把 sentences (subject + 把 + object). Keep it at HSK 3.", explanation = "")
        assertEquals("", old.shownWhy)
        assertEquals("把 sentences (subject + 把 + object). Keep it at HSK 3.", old.promptText)
        // Written now.
        val now = Lesson(title = "把", explanation = "", prompt = "把 sentences")
        assertEquals("", now.shownWhy)
        assertEquals("把 sentences", now.promptText)
        // A lesson from a test keeps its real reason, and has no prompt.
        val fromTest = Lesson(title = "Gender", why = "Sentences 2 and 5 (French)", explanation = "")
        assertEquals("Sentences 2 and 5 (French)", fromTest.shownWhy)
        assertEquals("", fromTest.promptText)
    }
}
