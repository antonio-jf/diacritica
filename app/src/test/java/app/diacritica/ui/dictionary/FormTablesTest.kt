package app.diacritica.ui.dictionary

import app.diacritica.data.FormRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormTablesTest {
    private fun forms(vararg f: Pair<String, String>) = f.map { (form, tags) -> FormRow(form, tags) }

    @Test
    fun russianNounHasAllCasesInTheTable() {
        val t = buildFormTables(
            forms(
                "уда́ча" to "canonical,feminine,inanimate",
                "уда́ча" to "nominative,singular", "уда́чи" to "nominative,plural",
                "уда́чи" to "genitive,singular", "уда́ч" to "genitive,plural",
                "уда́че" to "dative,singular", "уда́чам" to "dative,plural",
                "уда́чу" to "accusative,singular", "уда́чи" to "accusative,plural",
                "уда́чей" to "instrumental,singular", "уда́чею" to "instrumental,singular", "уда́чами" to "instrumental,plural",
                "уда́че" to "prepositional,singular", "уда́чах" to "plural,prepositional",
                "уда́ча" to "dated,nominative,singular",
                "уда́чи" to "dated,genitive,singular", "уда́чъ" to "dated,genitive,plural",
                "уда́чей" to "dated,instrumental,singular", "уда́чами" to "dated,instrumental,plural",
                "уда́чѣ" to "dated,prepositional,singular", "уда́чахъ" to "dated,plural,prepositional",
            ),
        )
        assertEquals(
            listOf(
                Triple("Nominative", "уда́ча", "уда́чи"),
                Triple("Accusative", "уда́чу", "уда́чи"),
                Triple("Dative", "уда́че", "уда́чам"),
                Triple("Genitive", "уда́чи", "уда́ч"),
                Triple("Instrumental", "уда́чей / уда́чею", "уда́чами"),
                Triple("Prepositional", "уда́че", "уда́чах"),
            ),
            t.declension?.rows,
        )
        assertEquals(
            listOf(Triple("Genitive", "уда́чи", "уда́чъ"), Triple("Prepositional", "уда́чѣ", "уда́чахъ")),
            t.olderDeclension?.rows,
        )
        assertEquals(emptyList<Pair<String, String>>(), t.other)
    }

    @Test
    fun aFormSharedByTwoCasesFillsBoth() {
        val t = buildFormTables(forms("Häuser" to "accusative,nominative,plural"))
        assertEquals(listOf(Triple("Nominative", null, "Häuser"), Triple("Accusative", null, "Häuser")), t.declension?.rows)
        assertNull(t.olderDeclension)
    }

    @Test
    fun canonicalFormStaysWithoutADeclension() {
        val t = buildFormTables(forms("вчера́" to "canonical"))
        assertNull(t.declension)
        assertEquals(listOf("вчера́" to "canonical"), t.other)
    }
}
