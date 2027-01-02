package app.diacritica.tests

import app.diacritica.data.Lang
import app.diacritica.rehearse.GeminiClient
import app.diacritica.rehearse.GrammarTopics
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** How long the sentences of a generated test are. */
enum class SentenceLength(val label: String, val words: String) {
    SHORT("Short", "4–8 words"),
    MEDIUM("Medium", "8–15 words"),
    LONG("Long", "15–25 words, with a subordinate clause"),
}

/** What to ask for: levels, length, how many sentences, and an optional grammar focus or topic. */
data class TestRequest(
    val level: String,
    val hsk: Int,
    val length: SentenceLength,
    val count: Int,
    /** A GrammarTopics key, or "mixed". */
    val focus: String = "mixed",
    val topic: String = "",
    /** A grammar point every sentence must practise, in words (from an Ask conversation); empty for none. */
    val practise: String = "",
)

/** Writes a new test with Gemini: English sentences with their Spanish version, to translate into your languages. */
object TestGenerator {
    val LEVELS = listOf("A2", "B1", "B2", "C1")
    val COUNTS = listOf(6, 8, 10, 12)

    fun prompt(r: TestRequest): String = buildString {
        appendLine("Write a translation test of ${r.count} sentences for a learner (native English and Spanish speaker).")
        appendLine("Level: ${r.level} (CEFR) for French, German and Italian; the sentences must also be translatable at HSK ${r.hsk} for Mandarin.")
        appendLine("Length: ${r.length.words} each.")
        if (r.focus != "mixed") appendLine("Every sentence must require: ${GrammarTopics.byKey(r.focus).instruction}.")
        else appendLine("Mix grammar points that learners at this level often get wrong (tenses, pronouns, agreement, prepositions, word order…).")
        if (r.practise.isNotBlank()) appendLine("Every sentence must practise this, so that translating it into the target language needs it: ${r.practise.trim()}.")
        if (r.topic.isNotBlank()) appendLine("Theme: ${r.topic.trim()}.")
        appendLine("Natural, everyday sentences with varied situations; no two alike.")
        appendLine("For each: \"en\" (English), \"es\" (the same sentence in natural Spanish), and \"hint\" (optional, a few words naming the trap, e.g. \"German: dative after mit\"; empty if none).")
        append("Also a short \"title\" (2–5 words) and a one-sentence \"description\".")
    }

    private fun schema() = buildJsonObject {
        put("type", "OBJECT")
        putJsonObject("properties") {
            putJsonObject("title") { put("type", "STRING") }
            putJsonObject("description") { put("type", "STRING") }
            putJsonObject("items") {
                put("type", "ARRAY")
                putJsonObject("items") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("en") { put("type", "STRING") }
                        putJsonObject("es") { put("type", "STRING") }
                        putJsonObject("hint") { put("type", "STRING") }
                    }
                    putJsonArray("required") { add("en"); add("es") }
                }
            }
        }
        putJsonArray("required") { add("title"); add("description"); add("items") }
    }

    private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull?.trim()?.ifEmpty { null }

    fun parse(out: JsonObject, r: TestRequest, now: Long): TestSet? {
        val items = (out["items"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }.mapNotNull { o ->
            val en = o.str("en") ?: return@mapNotNull null
            TestItem(en, o.str("es") ?: en, o.str("hint"))
        }.distinctBy { it.en.lowercase() }.take(r.count)
        if (items.size < 3) return null
        val focusLabel = if (r.focus == "mixed") "" else " · " + GrammarTopics.byKey(r.focus).label
        return TestSet(
            id = "gen-$now",
            title = out.str("title") ?: "${r.level} test$focusLabel",
            level = r.level, hsk = r.hsk, focus = r.focus,
            description = (out.str("description") ?: "") + " (${r.length.label.lowercase()} sentences$focusLabel)",
            items = items,
        )
    }

    suspend fun generate(gemini: GeminiClient, apiKey: String, model: String, r: TestRequest): TestSet {
        val out = gemini.generateJson(apiKey, model, prompt(r), schema(), "You write translation tests for language learners. Return only JSON.")
        return parse(out, r, System.currentTimeMillis()) ?: throw GeminiClient.GeminiException("Gemini didn't return a usable test. Try again.")
    }

    // ---------------------------------------------------------------- new sentences for a test you've taken

    /** Extra sentences asked for, in case some repeat old ones. */
    private const val SPARE = 2
    /** How many earlier sentences are sent along as "don't repeat these" (the newest). */
    private const val MAX_SEEN = 48

    /** Asks for new sentences for [test], on the same point: [lesson]'s, when the test practises a lesson. */
    fun againPrompt(test: TestSet, lesson: Lesson?, seen: List<String>, langs: List<Lang>): String = buildString {
        appendLine("The learner (native English and Spanish speaker) has taken this translation test and wants to practise the same point again with new sentences.")
        appendLine("Write ${test.items.size + SPARE} new sentences to translate into ${langs.joinToString(", ") { it.englishName }}.")
        val levels = listOfNotNull(
            "${test.level} (CEFR)".takeIf { langs.any { it != Lang.ZH } },
            "HSK ${test.hsk} for Mandarin".takeIf { Lang.ZH in langs },
        )
        appendLine("Level: ${levels.joinToString("; ")}.")
        appendLine("Test: “${test.title}”." + if (test.description.isNotBlank()) " ${test.description.trim()}" else "")
        if (lesson != null) {
            appendLine("It practises this lesson: “${lesson.title}”. Every sentence must need what the lesson teaches, and together they should cover its different uses:")
            if (lesson.explanation.isNotBlank()) appendLine(lesson.explanation.trim())
            if (lesson.pattern.isNotBlank()) appendLine("Form:\n${lesson.pattern.trim()}")
            lesson.sections.forEach { s -> appendLine("- ${s.heading}: ${s.text.trim()}") }
            lesson.pitfalls.forEach { p -> appendLine("- Typical mistake: ${p.wrong} → ${p.right}") }
        } else {
            val topic = GrammarTopics.all.firstOrNull { it.key == test.focus && it.key != "mixed" }
            if (topic != null) appendLine("Every sentence must require: ${topic.instruction}.")
            else appendLine("Keep the same grammar points, theme and mix as the earlier sentences.")
        }
        appendLine("Earlier sentences. Match their length and difficulty, but don't repeat or lightly reword any of them; use other situations, people and verbs:")
        (seen.ifEmpty { test.items.map { it.en } }).takeLast(MAX_SEEN).forEach { appendLine("- $it") }
        appendLine("Natural, everyday sentences, from easy to harder; no two alike.")
        appendLine("For each: \"en\" (English), \"es\" (the same sentence in natural Spanish), and \"hint\" (optional, a few words naming the trap; empty if none).")
        append("Also a short \"title\" and a one-sentence \"description\".")
    }

    private fun same(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /** [test] with the new sentences in [out]; anything in [seen] is dropped. Null if too few are left. */
    fun parseAgain(out: JsonObject, test: TestSet, seen: List<String>): TestSet? {
        val old = (seen + test.items.map { it.en }).map { same(it) }.toSet()
        val r = TestRequest(test.level, test.hsk, SentenceLength.MEDIUM, count = Int.MAX_VALUE)
        val items = parse(out, r, 0)?.items.orEmpty().filter { same(it.en) !in old }.take(test.items.size)
        // The id and title stay, so scores, history and the Roadmap still know which test it is.
        return if (items.size < minOf(3, test.items.size)) null else test.copy(items = items)
    }

    suspend fun again(gemini: GeminiClient, apiKey: String, model: String, test: TestSet, lesson: Lesson?, seen: List<String>, langs: List<Lang>): TestSet {
        val out = gemini.generateJson(apiKey, model, againPrompt(test, lesson, seen, langs), schema(), "You write translation tests for language learners. Return only JSON.")
        return parseAgain(out, test, seen) ?: throw GeminiClient.GeminiException("Gemini didn't return new sentences. Try again.")
    }
}
