package app.diacritica.ui.chat

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LookupSizeTest {
    @Test fun wordsAndShortExpressions() {
        assertTrue(isLookupSized("Verhältnis"))
        assertTrue(isLookupSized(" sich freuen auf "))
        assertTrue(isLookupSized("看守"))
        assertFalse(isLookupSized("This is a whole sentence about grammar."))
        assertFalse(isLookupSized("明天一个由远方电脑控制的全新自动化系统"))
        assertFalse(isLookupSized("  "))
    }
}
