package app.diacritica.drills

import app.diacritica.data.Lang
import app.diacritica.data.TextNorm
import app.diacritica.rehearse.RuleChecker
import app.diacritica.rehearse.Verdict
import app.diacritica.rehearse.WordDiff

/** How one dictation answer went: the verdict, the word diff against the sentence and how many words were right. */
data class DictationResult(
    val verdict: Verdict,
    /** What the answer is compared with: the sentence, or its pinyin when you typed pinyin. */
    val target: String,
    val diff: List<WordDiff.Segment>,
    val rightWords: Int,
    val totalWords: Int,
    val note: String? = null,
)

/** Offline grading for Dictation: exact, accents/tones only, or a word-by-word diff. */
object Dictation {
    fun grade(
        lang: Lang, answer: String, sentence: String,
        /** The sentence's pinyin (Mandarin), for answers typed in pinyin. */
        pinyin: String? = null,
        strictAccents: Boolean = true, strictTones: Boolean = true,
    ): DictationResult {
        val typedPinyin = lang == Lang.ZH && answer.isNotBlank() && !TextNorm.containsHan(answer) && !pinyin.isNullOrBlank()
        val target = if (typedPinyin) pinyin!! else sentence
        val fb = RuleChecker.check(
            lang, answer, listOf(sentence), strictAccents, strictTones,
            referencePinyin = listOfNotNull(pinyin.takeIf { typedPinyin }),
        )
        val diff = WordDiff.diff(answer, target)
        val total = diff.count { it.op != WordDiff.Op.REMOVED }.coerceAtLeast(1)
        val right = diff.count { it.op == WordDiff.Op.SAME }
        val verdict = when (fb.verdict) {
            Verdict.CORRECT -> Verdict.CORRECT
            Verdict.ACCEPTABLE -> Verdict.ACCEPTABLE
            // Different from the sentence: in a dictation that's simply wrong.
            else -> Verdict.INCORRECT
        }
        val note = when {
            answer.isBlank() -> "No answer."
            fb.errors.any { it.type == "accents" } -> if (strictAccents) "Only accents or special letters are off." else "Right apart from accents."
            fb.errors.any { it.type == "tones" } -> if (strictTones) "The syllables are right; check the tones." else "Right apart from tones."
            verdict == Verdict.INCORRECT -> "$right of $total words right."
            else -> null
        }
        return DictationResult(verdict, target, diff, if (verdict == Verdict.INCORRECT) right else total, total, note)
    }
}
