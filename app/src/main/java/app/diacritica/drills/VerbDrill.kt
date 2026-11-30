package app.diacritica.drills

import app.diacritica.data.FormRow
import app.diacritica.data.Lang
import app.diacritica.rehearse.RuleChecker
import app.diacritica.ui.dictionary.buildFormTables
import java.text.Normalizer
import kotlin.random.Random

/** One question: give [verb] in [table] ("Indicative · Present") for a person. [answers] are the accepted forms. */
data class FormQuestion(
    val lang: Lang,
    val verb: String,
    val table: String,
    /** 1–3. */
    val person: Int,
    val plural: Boolean,
    val answers: List<String>,
) {
    val pronoun: String get() = VerbDrill.pronoun(lang, person, plural)
    val imperative: Boolean get() = table.startsWith("Imperative")
    /** A stable key, to collect the forms you missed. */
    val key: String get() = "${lang.code}|$verb|$table|$person|$plural"
}

enum class FormVerdict { RIGHT, ACCENTS, WRONG }

/** The Verb forms drill: questions from the dictionary's conjugation tables, checked offline. */
object VerbDrill {
    private val pronouns = mapOf(
        Lang.FR to listOf("je", "tu", "il / elle", "nous", "vous", "ils / elles"),
        Lang.ES to listOf("yo", "tú", "él / ella / usted", "nosotros", "vosotros", "ellos / ellas / ustedes"),
        Lang.IT to listOf("io", "tu", "lui / lei", "noi", "voi", "loro"),
        Lang.DE to listOf("ich", "du", "er / sie / es", "wir", "ihr", "sie / Sie"),
        Lang.EN to listOf("I", "you", "he / she / it", "we", "you (pl.)", "they"),
    )
    /** Words that may come before the form in an answer (or in the dictionary's form) and are ignored. */
    private val leading = setOf(
        "je", "j'", "tu", "il", "elle", "on", "nous", "vous", "ils", "elles", "que", "qu'",
        "yo", "tú", "tu", "él", "ella", "usted", "nosotros", "nosotras", "vosotros", "vosotras", "ellos", "ellas", "ustedes",
        "io", "lui", "lei", "noi", "voi", "loro", "che",
        "ich", "du", "er", "sie", "es", "wir", "ihr", "dass",
    )

    /** Languages with conjugation tables (Mandarin verbs don't conjugate). */
    val langs = listOf(Lang.FR, Lang.ES, Lang.IT, Lang.DE)

    fun pronoun(lang: Lang, person: Int, plural: Boolean): String =
        pronouns[lang]?.getOrNull((person - 1) + if (plural) 3 else 0) ?: ""

    /** A verb's conjugation tables as questions (one per person cell), keeping only [tables] if not empty. */
    fun questions(lang: Lang, verb: String, forms: List<FormRow>, tables: Set<String> = emptySet()): List<FormQuestion> =
        buildFormTables(forms).conjugations
            .filter { tables.isEmpty() || it.title in tables }
            .flatMap { t ->
                t.cells.map { (cell, form) ->
                    FormQuestion(lang, verb, t.title, cell.first, cell.second, form.split(" / ").map { it.trim() }.filter { it.isNotEmpty() })
                }
            }
            .filter { it.answers.isNotEmpty() }

    /** The table names a verb has, in the dictionary's order. */
    fun tables(forms: List<FormRow>): List<String> = buildFormTables(forms).conjugations.map { it.title }

    /** Strips pronouns, "que" and the like from the front, and punctuation; keeps accents. */
    fun core(s: String): String {
        val words = RuleChecker.loose(s.replace("’", "'").replace(Regex("(?i)\\b(j|qu)'"), "$1' ")).split(' ').filter { it.isNotEmpty() }
        var i = 0
        // Keep at least one word: "es" is a German pronoun but also a Spanish form.
        while (i < words.size - 1 && words[i] in leading) i++
        return words.drop(i).joinToString(" ")
    }

    private val marks = Regex("\\p{Mn}+")
    private fun noAccents(s: String) = marks.replace(Normalizer.normalize(s, Normalizer.Form.NFD), "").replace("ß", "ss")

    fun check(q: FormQuestion, answer: String, strictAccents: Boolean = true): FormVerdict {
        val a = core(answer)
        if (a.isEmpty()) return FormVerdict.WRONG
        val refs = q.answers.map { core(it) }
        if (refs.any { it == a }) return FormVerdict.RIGHT
        if (refs.any { noAccents(it) == noAccents(a) }) return if (strictAccents) FormVerdict.ACCENTS else FormVerdict.RIGHT
        return FormVerdict.WRONG
    }

    /**
     * Picks [count] questions from [pool] (each verb's questions), spreading them over verbs and tables and
     * never asking the same cell twice.
     */
    fun pick(pool: Map<String, List<FormQuestion>>, count: Int, random: Random = Random.Default): List<FormQuestion> {
        val verbs = pool.filterValues { it.isNotEmpty() }.keys.shuffled(random)
        if (verbs.isEmpty()) return emptyList()
        val used = HashSet<String>()
        val out = ArrayList<FormQuestion>()
        var round = 0
        while (out.size < count && round < count * 4) {
            val qs = pool.getValue(verbs[round % verbs.size])
            // Prefer a table this verb hasn't been asked in yet.
            val byTable = qs.filter { it.key !in used }.groupBy { it.table }
            if (byTable.isNotEmpty()) {
                val asked = out.filter { it.verb == qs.first().verb }.map { it.table }.toSet()
                val table = (byTable.keys - asked).ifEmpty { byTable.keys }.random(random)
                val q = byTable.getValue(table).random(random)
                used += q.key; out += q
            }
            round++
        }
        return out
    }
}
