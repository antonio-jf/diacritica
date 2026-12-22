package app.diacritica.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class PassageTest {
    // From the user's screenshot (Saramago, Cecità): one "sentence" that runs for a page.
    private val longItalian = "Detto ciò, richiamiamo l’attenzione di tutti alle istruzioni che seguono, primo, le luci si manterranno sempre " +
        "accese, sarà inutile qualsiasi tentativo di manovrare gli interruttori, non funzionano, secondo, chi abbandonerà l’edificio " +
        "senza autorizzazione verrà immediatamente passato per le armi, ripeto, immediatamente passato per le armi, terzo, in ogni " +
        "camerata esiste un telefono che potrà essere usato solo per richiedere all’esterno prodotti per l’igiene e la pulizia, quarto, " +
        "gli internati laveranno manualmente i propri indumenti, quinto, si raccomanda l’elezione di responsabili di camerata, si tratta " +
        "di una raccomandazione, non di un ordine, gli internati si organizzeranno come meglio credono, purché rispettino le suddette " +
        "regole e quelle che verranno enunciate qui di seguito."

    @Test fun shortTextIsUnchanged() {
        assertEquals("Ho ammesso tutto.", Passage.snippet("Ho ammesso tutto.", "ammesso"))
    }

    @Test fun longSentenceIsCutAroundTheWord() {
        val at = longItalian.indexOf("internati")
        val s = Passage.around(longItalian, at, Locale.ITALIAN)
        assertTrue(s, s.length <= Passage.MAX + 2)
        assertTrue(s, s.contains("internati"))
        assertTrue(s, s.startsWith("…") && s.endsWith("…"))
        // Cut between words, not inside one.
        val inner = s.trim('…')
        assertTrue(s, longItalian.contains(inner))
        val start = longItalian.indexOf(inner)
        assertTrue(s, start == 0 || !longItalian[start - 1].isLetter())
        val end = start + inner.length
        assertTrue(s, end == longItalian.length || !longItalian[end].isLetter())
    }

    @Test fun onlyTheWordsSentence() {
        val text = "Primo giorno. Gli internati laveranno i propri indumenti. Fine."
        assertEquals("Gli internati laveranno i propri indumenti.", Passage.around(text, text.indexOf("laveranno"), Locale.ITALIAN))
    }

    @Test fun wordNearTheStartKeepsTheStart() {
        val s = Passage.snippet(longItalian, "Detto")
        assertTrue(s, s.startsWith("Detto ciò") && s.endsWith("…"))
    }

    @Test fun chineseWithoutSpacesIsCutToo() {
        val zh = "今天天气很好，".repeat(60) + "我们去公园散步。"
        val s = Passage.snippet(zh, zh.indexOf("公园"))
        assertTrue(s, s.contains("公园") && s.length <= Passage.MAX + 2 && s.startsWith("…"))
    }
}
