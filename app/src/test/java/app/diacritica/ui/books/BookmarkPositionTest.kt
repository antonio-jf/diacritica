package app.diacritica.ui.books

import app.diacritica.mybooks.BookMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkPositionTest {
    private fun mark(paragraph: Int, within: Float, chapter: Int = 0) =
        BookMark(bookId = 1, chapter = chapter, paragraph = paragraph, label = "", within = within)

    @Test fun shortParagraphMatchesAnywhere() {
        // The whole paragraph fits on the screen (page > 1): any mark in it is "here".
        assertTrue(mark(3, 0f).isAt(0, ReadPos(3, 0.4f, page = 2.5f)))
    }

    @Test fun longParagraphMatchesOnlyNearby() {
        // One screen shows a tenth of the paragraph.
        val here = ReadPos(0, 0.50f, page = 0.1f)
        assertTrue(mark(0, 0.52f).isAt(0, here))
        assertFalse(mark(0, 0.10f).isAt(0, here))
        assertFalse(mark(0, 0.50f, chapter = 1).isAt(0, here))
        assertFalse(mark(1, 0.50f).isAt(0, here))
    }

    @Test fun labelStartsAtAWordInsideTheParagraph() {
        val text = "Il disco giallo si illuminò. Due delle automobili in testa accelerarono prima che si accendesse il rosso."
        assertEquals(text, markLabel(text, 0f, zh = false))
        val l = markLabel(text, 0.5f, zh = false)
        assertTrue(l.startsWith("…"))
        assertTrue(text.contains(l.removePrefix("…")))
        assertTrue(text[text.indexOf(l.removePrefix("…")) - 1] == ' ')
    }

    @Test fun longLabelIsCut() {
        val l = markLabel("parola ".repeat(40), 0f, zh = false)
        assertTrue(l.length <= 90)
        assertTrue(l.endsWith("…"))
    }
}
