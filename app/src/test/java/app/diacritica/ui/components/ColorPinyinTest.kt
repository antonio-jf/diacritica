package app.diacritica.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Test

class ColorPinyinTest {
    private val colors = listOf(Color.Red, Color.Green, Color.Blue, Color.Magenta, Color.Gray)

    @Test fun pinyinInEnglishIsColoredBySyllable() {
        val text = AnnotatedString("Use 吃过 (chīguò) for experiences, not the plain verb.")
        val out = colorPinyin(text, colors)
        assertEquals(text.text, out.text)
        val spans = out.spanStyles.map { out.text.substring(it.start, it.end) to it.item.color }
        assertEquals(listOf("chī" to Color.Red, "guò" to Color.Magenta), spans)
    }

    @Test fun wordsWithoutToneMarksAreLeftAlone() {
        val out = colorPinyin(AnnotatedString("Mandarin uses le and guo."), colors)
        assertEquals(0, out.spanStyles.size)
    }
}
