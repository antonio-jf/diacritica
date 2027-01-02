package app.diacritica.grammar

import app.diacritica.data.Lang
import app.diacritica.tests.Lesson
import java.lang.Character.UnicodeScript

/**
 * Removes stray text Gemini sometimes leaks into a lesson: runs of a script that has nothing to do with the lesson
 * (Hangul or Thai in a Mandarin lesson, for example), often followed by a ":" and the real text again, as in
 * "èr líng hào숱로원데스파이트…출력: èr líng hào".
 */
object LessonCleaner {
    private val base = setOf(UnicodeScript.LATIN, UnicodeScript.COMMON, UnicodeScript.INHERITED)

    /** Scripts that can appear in a lesson about [lang]: Latin (the English explanations) plus the language's own. */
    fun scriptsFor(lang: Lang?): Set<UnicodeScript> = base + when (lang) {
        Lang.ZH -> setOf(UnicodeScript.HAN, UnicodeScript.BOPOMOFO)
        Lang.KO -> setOf(UnicodeScript.HANGUL, UnicodeScript.HAN)
        Lang.RU -> setOf(UnicodeScript.CYRILLIC)
        else -> emptySet()
    }

    private fun ok(cp: Int, scripts: Set<UnicodeScript>): Boolean =
        runCatching { UnicodeScript.of(cp) }.getOrDefault(UnicodeScript.COMMON) in scripts

    /** [s] split around runs of characters outside [scripts]; a single piece when everything belongs. */
    private fun pieces(s: String, scripts: Set<UnicodeScript>): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var i = 0
        while (i < s.length) {
            val cp = s.codePointAt(i)
            if (ok(cp, scripts)) cur.appendCodePoint(cp) else if (cur.isNotEmpty()) { out += cur.toString(); cur.clear() }
            i += Character.charCount(cp)
        }
        if (cur.isNotEmpty()) out += cur.toString()
        return out
    }

    private val loose = Regex("^[\\s:：,，;；.。-]+|[\\s:：,，;；-]+$")

    /** Ordinary text: stray runs removed, spacing tidied. */
    fun text(s: String, lang: Lang?): String {
        if (lang == null) return s // no language to check against
        val scripts = scriptsFor(lang)
        val parts = pieces(s, scripts)
        if (parts.size == 1 && parts[0].length == s.length) return s
        return parts.joinToString(" ").replace(Regex("[ \\t]{2,}"), " ").replace(Regex(" ([,.;:!?，。；：！？])"), "$1").trim()
    }

    /**
     * A reading (pinyin or a romanization): Latin letters only. When stray text splits it, the longest clean
     * piece is kept, so a reading repeated after the junk isn't shown twice.
     */
    fun reading(s: String): String {
        val parts = pieces(s, base)
        val one = if (parts.size == 1 && parts[0].length == s.length) s
        else parts.map { it.replace(loose, "").trim() }.filter { p -> p.any { it.isLetter() } }.maxByOrNull { it.length }.orEmpty()
        return once(one)
    }

    /** Letters only, lower case: "Tā zhèngzài kànshū ne." and "tā zhèngzài kàn shū ne ." are the same reading. */
    private fun key(s: String) = s.filter { it.isLetter() }.lowercase()

    private val inParens = Regex("""^(.*?)\s*[(（]\s*([^()（）]+?)\s*[)）]\s*[.。]?$""")

    /**
     * A reading given twice: word by word and then again as a sentence in brackets
     * ("tā zhèngzài kàn shū ne . (Tā zhèngzài kànshū ne.)"), or simply repeated. Keeps one copy, the bracketed
     * (properly written) one when there is one.
     */
    fun once(s: String): String {
        inParens.find(s)?.let { m ->
            val (a, b) = m.destructured
            if (key(a).isNotEmpty() && key(a) == key(b)) return b.trim()
        }
        val k = key(s)
        if (k.length >= 2 && k.length % 2 == 0 && k.substring(0, k.length / 2) == k.substring(k.length / 2)) {
            // Cut at the space where the letters before equal the letters after.
            s.indices.filter { s[it].isWhitespace() }.firstOrNull { key(s.substring(0, it)) == key(s.substring(it)) }
                ?.let { i -> return s.substring(i).trim().ifEmpty { s } }
        }
        return s
    }

    /**
     * The reading of [text]. In Mandarin its length is checked too: Gemini sometimes thinks aloud inside the pinyin
     * ("Tā gāoxìng … wait no, … Let us use: Tā gāoxìng de tiào le qǐlái."). A syllable has at most 6 letters, so a
     * reading too long for its sentence is junk: the part that fits and comes up most often is kept (the last one
     * if they tie), or nothing when none fits.
     */
    fun reading(s: String, text: String, lang: Lang?): String {
        val r = reading(s)
        if (lang != Lang.ZH) return r
        val han = text.codePoints().filter { UnicodeScript.of(it) == UnicodeScript.HAN }.count().toInt()
        if (han == 0) return r
        val digits = text.count { it.isDigit() }
        val latin = text.count { it.isLetter() && UnicodeScript.of(it.code) == UnicodeScript.LATIN }
        // "2026" and "50%" are read out: a syllable or two per digit, 百分之 for the sign.
        val most = 6 * (han + 2 * digits + 3 * text.count { it == '%' || it == '％' }) + latin
        if (key(r).length <= most) return r
        val fits = r.split(thinking).map { it.replace(loose, "").trim() }.filter { key(it).length in han..most }
        val times = fits.groupingBy { key(it) }.eachCount()
        val top = times.values.maxOrNull() ?: return ""
        return fits.last { times[key(it)] == top }
    }

    /** Where a reading with Gemini's thinking in it can be cut: colons, dots, and the end of a sentence. */
    private val thinking = Regex("[:：]|…|\\.{3}|(?<=[.!?。！？])\\s+")

    fun clean(l: Lesson): Lesson {
        val lang = l.lang
        val t = { s: String -> text(s, lang) }
        return l.copy(
            title = t(l.title),
            why = t(l.why),
            explanation = t(l.explanation),
            pattern = t(l.pattern),
            examples = l.examples.map { e -> e.copy(text = t(e.text), translation = t(e.translation), reading = reading(e.reading, e.text, lang), note = t(e.note)) },
            sections = l.sections.map { s ->
                s.copy(heading = t(s.heading), text = t(s.text), examples = s.examples.map { e ->
                    e.copy(text = t(e.text), translation = t(e.translation), reading = reading(e.reading, e.text, lang), note = t(e.note))
                })
            },
            pitfalls = l.pitfalls.map { p -> p.copy(wrong = t(p.wrong), right = t(p.right), note = t(p.note)) },
            contrast = t(l.contrast),
            tip = t(l.tip),
            practice = l.practice.map(t),
        )
    }
}
