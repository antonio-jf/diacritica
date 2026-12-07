package app.diacritica.data

import android.content.Context
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.util.zip.GZIPInputStream

/**
 * A character's strokes in writing order (Make Me a Hanzi). [strokes] are SVG path outlines; [medians] run
 * along each stroke from where the brush starts, as (x, y) pairs. Coordinates: a 1024 box, y pointing up,
 * so the screen y is 900 − y.
 */
class StrokeGlyph(val char: String, val strokes: List<String>, val medians: List<List<FloatArray>>)

/** Stroke order data, bundled in assets/strokes (see pipeline/build_strokes.py): one small shard per lookup. */
class StrokeData(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    /** Recently read shards: character → its raw line, parsed when asked for. */
    private val shards = LruCache<Int, Map<String, String>>(6)
    private val lock = Mutex()

    suspend fun get(char: String): StrokeGlyph? = withContext(Dispatchers.IO) {
        val cp = char.codePointAt(0)
        val shard = lock.withLock {
            shards.get(cp % SHARDS) ?: read(cp % SHARDS).also { shards.put(cp % SHARDS, it) }
        }
        shard[char]?.let { parse(it) }
    }

    /**
     * One shard. The build unpacks `.gz` assets and drops the extension, so the APK holds `NN.jsonl`; the
     * gzipped name is still tried in case a build keeps it.
     */
    private fun read(n: Int): Map<String, String> {
        val name = String.format(java.util.Locale.ROOT, "strokes/%02d.jsonl", n)
        val stream = runCatching { context.assets.open(name) }.getOrNull()
            ?: runCatching { GZIPInputStream(context.assets.open("$name.gz")) }.getOrNull()
            ?: return emptyMap()
        return runCatching {
            stream.bufferedReader().use { r ->
                r.lineSequence()
                    .filter { it.isNotBlank() }
                    // The line starts {"c":"X", so the character can be read without parsing the whole line.
                    .associateBy { line -> line.substringAfter("\"c\":\"").substringBefore('"') }
            }
        }.getOrDefault(emptyMap())
    }

    private fun parse(line: String): StrokeGlyph? = runCatching {
        val o = json.parseToJsonElement(line) as JsonObject
        StrokeGlyph(
            char = (o["c"] as JsonPrimitive).contentOrNull.orEmpty(),
            strokes = o["s"]!!.jsonArray.map { it.jsonPrimitive.content },
            medians = o["m"]!!.jsonArray.map { m -> m.jsonArray.map { p -> p.jsonArray.let { floatArrayOf(it[0].jsonPrimitive.float, it[1].jsonPrimitive.float) } } },
        )
    }.getOrNull()

    private companion object { const val SHARDS = 64 }
}
