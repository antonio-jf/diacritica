package app.diacritica.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakCheckTest {
    @Test fun everyWordRecognised() {
        val r = SpeakCheck.score("je voudrais un café", "Je voudrais un café !")
        assertTrue(r.perfect)
        assertEquals(4, r.right)
        assertEquals(4, r.total)
    }

    @Test fun bestGuessIsPicked() {
        val r = SpeakCheck.best(listOf("je voudrai un caffè", "je voudrais un café"), "Je voudrais un café.")!!
        assertEquals("je voudrais un café", r.heard)
    }

    @Test fun missedWordsCount() {
        val r = SpeakCheck.score("ich habe Hunger", "Ich habe großen Hunger.")
        assertEquals(3, r.right)
        assertEquals(4, r.total)
        assertFalse(r.perfect)
    }

    @Test fun chineseByCharacterIgnoringPunctuation() {
        val r = SpeakCheck.score("我很好", "我很好。")
        assertTrue(r.perfect)
        assertEquals(3, r.total)
        assertEquals(1, SpeakCheck.score("我很", "我好").right)
    }

    @Test fun nothingHeard() {
        assertEquals(null, SpeakCheck.best(listOf(" "), "Hola."))
    }
}
