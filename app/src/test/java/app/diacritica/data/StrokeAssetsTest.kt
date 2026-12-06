package app.diacritica.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

/** The bundled stroke data: 永 is the classic 8-principles character with 5 strokes in this data set. */
class StrokeAssetsTest {
    private fun line(ch: String): String? {
        val dir = listOf(File("src/main/assets/strokes"), File("app/src/main/assets/strokes")).first { it.isDirectory }
        val f = File(dir, "%02d.jsonl.gz".format(ch.codePointAt(0) % 64))
        return GZIPInputStream(f.inputStream()).bufferedReader().lineSequence().firstOrNull { it.startsWith("{\"c\":\"$ch\"") }
    }

    @Test fun strokesAndMediansMatch() {
        for (ch in listOf("永", "我", "學", "学")) {
            val o = Json.parseToJsonElement(line(ch) ?: error("no $ch")).jsonObject
            val strokes = o["s"]!!.jsonArray.size
            assertTrue(strokes > 0)
            assertEquals(strokes, o["m"]!!.jsonArray.size)
        }
        assertEquals(5, Json.parseToJsonElement(line("永")!!).jsonObject["s"]!!.jsonArray.size)
    }
}
