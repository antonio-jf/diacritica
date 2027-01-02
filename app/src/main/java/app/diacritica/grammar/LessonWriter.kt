package app.diacritica.grammar

import app.diacritica.data.Lang
import app.diacritica.rehearse.GeminiClient
import app.diacritica.tests.Lesson
import app.diacritica.tests.LessonExample
import app.diacritica.tests.LessonPitfall
import app.diacritica.tests.LessonSection
import app.diacritica.tests.promptText
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Writes the full version of a Grammar lesson: an overview, how it's formed, a section per use or form with
 * annotated examples, typical mistakes, how English and Spanish compare, a rule of thumb and graded practice.
 * The short lesson (from a test review or a passage breakdown) is the starting point; its title, language and
 * origin are kept.
 */
object LessonWriter {
    /** Same title in the same language = same lesson (as Grammar › Lessons groups them). */
    fun key(l: Lesson): String = (l.lang?.code ?: "") + ":" + l.title.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    private val SYSTEM = """
        You are an expert, patient language teacher writing a complete grammar lesson for one learner.
        The learner is a native speaker of English and Spanish, at B1–B2 in French, German and Italian, and about HSK 2 in Mandarin.
        Write explanations in English; examples in the language being taught. Be accurate and concrete; never invent rules.
        Prefer natural, everyday examples. Formatting inside strings: plain sentences; you may mark key words with **bold**;
        no headings, lists or tables inside strings. Every string holds only its finished text: no second thoughts,
        corrections, alternatives or remarks to yourself ("wait", "let us use"). Return only JSON matching the schema.
    """.trimIndent()

    fun prompt(l: Lesson, level: String, hsk: Int): String = buildString {
        val lang = l.lang
        appendLine("Lesson: “${l.title}”" + (lang?.let { " (${it.englishName})" } ?: "") + ".")
        appendLine("Learner level: " + if (lang == Lang.ZH) "about HSK $hsk." else "$level (CEFR).")
        if (l.why.isNotBlank()) appendLine("Where it came from: ${l.why}")
        appendLine("The short version they already have:")
        appendLine(l.explanation)
        l.examples.forEach { appendLine("- ${it.text} — ${it.translation}") }
        appendLine()
        appendLine("Write the full lesson:")
        body(lang)
    }

    /** A lesson the learner asked for in their own words: a word, a character, a structure, a doubt. */
    fun requestPrompt(request: String, lang: Lang, level: String, hsk: Int): String = buildString {
        appendLine("The learner asks for a lesson on this (${lang.englishName}):")
        appendLine("“${request.trim()}”")
        appendLine("Learner level: " + if (lang == Lang.ZH) "about HSK $hsk." else "$level (CEFR).")
        appendLine("Teach exactly what they asked. If it's a word or expression: its meanings, how it's used, collocations, " +
            "register, and near-synonyms it gets confused with. If it's a Chinese character: its components and radical, " +
            "readings, meanings, and common words built with it. If it's a structure or a doubt: the rule and its uses.")
        appendLine()
        appendLine("Write the full lesson:")
        appendLine("- title: 2–6 words naming the topic (e.g. \"把 sentences\", \"Subjunctive after 'bien que'\", \"The character 起\").")
        body(lang)
    }

    private fun StringBuilder.body(lang: Lang?) {
        val name = lang?.englishName ?: "the language"
        appendLine("- overview: 4–6 sentences: what this is, what it expresses, and when you use it.")
        appendLine("- pattern: how it's built in $name, one compact formula per line (e.g. \"subject + 把 + object + verb + result\").")
        appendLine("- sections: 3–5 sections, each one use, form or exception (regular cases first, then irregular forms, " +
            "special cases, register). Each: heading (a few words); text (3–6 sentences explaining it); examples: 2–3 new " +
            "sentences in $name, each with translation (English), " +
            (if (lang == Lang.ZH) "reading (the sentence's pinyin with tone marks, written once as a normal sentence, e.g. \"Tā zhèngzài kànshū ne.\"; not word by word, no brackets), " else "reading (empty), ") +
            "and note (one sentence pointing at what the example shows).")
        appendLine("- pitfalls: 3–4 mistakes English or Spanish speakers typically make with this: wrong, right, note (why).")
        appendLine("- contrast: 3–5 sentences on how English and Spanish express the same idea, and where Spanish helps or misleads.")
        appendLine("- tip: one short rule of thumb to remember it by.")
        append("- practice: 6 English sentences to translate into $name that use the point, from easy to harder.")
    }

    fun schema(withTitle: Boolean = false): JsonObject = buildJsonObject {
        put("type", "OBJECT")
        putJsonObject("properties") {
            if (withTitle) putJsonObject("title") { put("type", "STRING") }
            putJsonObject("overview") { put("type", "STRING") }
            putJsonObject("pattern") { put("type", "STRING") }
            putJsonObject("sections") {
                put("type", "ARRAY")
                putJsonObject("items") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("heading") { put("type", "STRING") }
                        putJsonObject("text") { put("type", "STRING") }
                        putJsonObject("examples") { example() }
                    }
                    putJsonArray("required") { add("heading"); add("text"); add("examples") }
                }
            }
            putJsonObject("pitfalls") {
                put("type", "ARRAY")
                putJsonObject("items") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        listOf("wrong", "right", "note").forEach { k -> putJsonObject(k) { put("type", "STRING") } }
                    }
                    putJsonArray("required") { add("wrong"); add("right"); add("note") }
                }
            }
            putJsonObject("contrast") { put("type", "STRING") }
            putJsonObject("tip") { put("type", "STRING") }
            putJsonObject("practice") { put("type", "ARRAY"); putJsonObject("items") { put("type", "STRING") } }
        }
        putJsonArray("required") { if (withTitle) add("title"); add("overview"); add("pattern"); add("sections"); add("pitfalls"); add("contrast"); add("tip"); add("practice") }
    }

    private fun kotlinx.serialization.json.JsonObjectBuilder.example() {
        put("type", "ARRAY")
        putJsonObject("items") {
            put("type", "OBJECT")
            putJsonObject("properties") {
                listOf("text", "translation", "reading", "note").forEach { k -> putJsonObject(k) { put("type", "STRING") } }
            }
            putJsonArray("required") { add("text"); add("translation") }
        }
    }

    private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull?.trim()?.ifEmpty { null }
    private fun JsonObject.list(k: String) = (this[k] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }

    /** The short lesson with the full content added. Null if Gemini's answer has no usable sections. */
    fun parse(o: JsonObject, base: Lesson): Lesson? {
        val sections = o.list("sections").mapNotNull { s ->
            LessonSection(
                heading = s.str("heading") ?: return@mapNotNull null,
                text = s.str("text") ?: return@mapNotNull null,
                examples = s.list("examples").mapNotNull { e ->
                    LessonExample(e.str("text") ?: return@mapNotNull null, e.str("translation").orEmpty(), e.str("reading").orEmpty(), e.str("note").orEmpty())
                },
            )
        }
        if (sections.isEmpty()) return null
        val practice = (o["practice"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.ifEmpty { null } }
        return LessonCleaner.clean(base.copy(
            title = o.str("title") ?: base.title,
            explanation = o.str("overview") ?: base.explanation,
            pattern = o.str("pattern").orEmpty(),
            sections = sections,
            pitfalls = o.list("pitfalls").mapNotNull { p ->
                LessonPitfall(p.str("wrong") ?: return@mapNotNull null, p.str("right") ?: return@mapNotNull null, p.str("note").orEmpty())
            },
            contrast = o.str("contrast").orEmpty(),
            tip = o.str("tip").orEmpty(),
            practice = practice.ifEmpty { base.practice },
            full = true,
        ))
    }

    suspend fun write(gemini: GeminiClient, apiKey: String, model: String, l: Lesson, level: String, hsk: Int): Lesson {
        val out = gemini.generateJson(apiKey, model, prompt(l, level, hsk), schema(), SYSTEM)
        return parse(out, l) ?: throw GeminiClient.GeminiException("Gemini didn't return a usable lesson. Try again.")
    }

    /** [l], a full lesson, written again from the same request (or the same short lesson), under the same title. */
    suspend fun rewrite(gemini: GeminiClient, apiKey: String, model: String, l: Lesson, level: String, hsk: Int): Lesson {
        val lang = l.lang
        val request = l.promptText
        val new = if (lang != null && request.isNotBlank()) ask(gemini, apiKey, model, request, lang, level, hsk)
        else write(gemini, apiKey, model, LessonCleaner.clean(l), level, hsk)
        return sameLesson(new, l)
    }

    /** [new] as a new version of [old]: same title and origin. */
    internal fun sameLesson(new: Lesson, old: Lesson): Lesson = new.copy(title = old.title, why = old.why, prompt = old.prompt)

    suspend fun ask(gemini: GeminiClient, apiKey: String, model: String, request: String, lang: Lang, level: String, hsk: Int): Lesson {
        val out = gemini.generateJson(apiKey, model, requestPrompt(request, lang, level, hsk), schema(withTitle = true), SYSTEM)
        val base = Lesson(title = request.trim().take(60), lang = lang, explanation = "", prompt = request.trim())
        return parse(out, base) ?: throw GeminiClient.GeminiException("Gemini didn't return a usable lesson. Try again.")
    }
}
