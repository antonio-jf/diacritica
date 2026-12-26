package app.diacritica

import app.diacritica.mybooks.BookLength
import org.junit.Assert.assertEquals
import org.junit.Test

class BookLengthTest {
    // Front matter of 50 one-line paragraphs, then two chapters of 25 long ones: half the paragraphs, 5% of the text.
    private val front = List(50) { 20 }
    private val prose = List(25) { 380 }
    private val book = BookLength(mapOf(0 to 1000L, 1 to 9500L, 2 to 9500L))

    @Test fun shortParagraphsWeighLittle() {
        assertEquals(0f, book.progress(0, front, 0, 0f), 0.001f)
        assertEquals(0.05f, book.progress(1, prose, 0, 0f), 0.001f)
        assertEquals(0.525f, book.progress(2, prose, 0, 0f), 0.001f)
    }

    @Test fun movesInsideALongParagraph() {
        val one = BookLength(mapOf(0 to 10_000L))
        assertEquals(0.25f, one.progress(0, listOf(10_000), 0, 0.25f), 0.001f)
    }

    @Test fun theEndIsAHundredPercent() {
        assertEquals(1f, book.progress(2, prose, 22, 0.5f, end = true), 0f)
        assertEquals(0.525f, book.progress(1, prose, 22, 0.5f, end = true), 0.001f)
    }

    @Test fun emptyBookOrStalePosition() {
        assertEquals(0f, BookLength(emptyMap()).progress(0, emptyList(), 3, 1f), 0f)
        assertEquals(0.525f, book.progress(1, prose, 99, 1f), 0.001f)
    }
}
