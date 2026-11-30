package app.diacritica.drills

import app.diacritica.data.FormRow
import app.diacritica.data.Lang
import app.diacritica.rehearse.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DrillLogicTest {
    private fun q(answers: List<String>, lang: Lang = Lang.FR, person: Int = 1, plural: Boolean = true) =
        FormQuestion(lang, "venir", "Subjunctive · Present", person, plural, answers)

    @Test fun pronounsAndQueAreOptional() {
        val question = q(listOf("venions"))
        assertEquals(FormVerdict.RIGHT, VerbDrill.check(question, "venions"))
        assertEquals(FormVerdict.RIGHT, VerbDrill.check(question, "nous venions"))
        assertEquals(FormVerdict.RIGHT, VerbDrill.check(question, "que nous venions"))
        assertEquals(FormVerdict.WRONG, VerbDrill.check(question, "venons"))
    }

    @Test fun elisionIsHandled() {
        assertEquals(FormVerdict.RIGHT, VerbDrill.check(q(listOf("aime"), person = 1, plural = false), "j’aime"))
    }

    @Test fun accentsCountUnlessLenient() {
        val question = q(listOf("hablé"), Lang.ES, 1, false)
        assertEquals(FormVerdict.ACCENTS, VerbDrill.check(question, "hable"))
        assertEquals(FormVerdict.RIGHT, VerbDrill.check(question, "hable", strictAccents = false))
    }

    @Test fun aFormThatLooksLikeAPronounIsKept() {
        assertEquals(FormVerdict.RIGHT, VerbDrill.check(q(listOf("es"), Lang.ES, 3, false), "él es"))
        assertEquals(FormVerdict.RIGHT, VerbDrill.check(q(listOf("es"), Lang.ES, 3, false), "es"))
    }

    @Test fun questionsComeFromTheTables() {
        val forms = listOf(
            FormRow("viens", "first-person, singular, present, indicative"),
            FormRow("venons", "first-person, plural, present, indicative"),
            FormRow("vienne", "first-person, singular, present, subjunctive"),
            FormRow("venu", "participle, past"),
        )
        val all = VerbDrill.questions(Lang.FR, "venir", forms)
        assertEquals(3, all.size)
        val onlySubj = VerbDrill.questions(Lang.FR, "venir", forms, setOf("Subjunctive · Present"))
        assertEquals(listOf("vienne"), onlySubj.single().answers)
        assertEquals("je", onlySubj.single().pronoun)
    }

    @Test fun pickSpreadsAndDoesNotRepeat() {
        val pool = (1..5).associate { v -> "v$v" to (1..3).flatMap { p -> listOf(false, true).map { pl -> FormQuestion(Lang.IT, "v$v", "Indicative · Present", p, pl, listOf("x")) } } }
        val picked = VerbDrill.pick(pool, 10, Random(1))
        assertEquals(10, picked.size)
        assertEquals(10, picked.map { it.key }.toSet().size)
        assertEquals(5, picked.map { it.verb }.toSet().size)
    }

    @Test fun dictationGrades() {
        assertEquals(Verdict.CORRECT, Dictation.grade(Lang.FR, "Je suis fatigué.", "Je suis fatigué !").verdict)
        val acc = Dictation.grade(Lang.FR, "je suis fatigue", "Je suis fatigué.")
        assertEquals(Verdict.INCORRECT, acc.verdict)
        assertEquals(Verdict.ACCEPTABLE, Dictation.grade(Lang.FR, "je suis fatigue", "Je suis fatigué.", strictAccents = false).verdict)
        val wrong = Dictation.grade(Lang.DE, "Ich habe Hunger", "Ich habe großen Hunger.")
        assertEquals(Verdict.INCORRECT, wrong.verdict)
        assertEquals(3, wrong.rightWords)
        assertEquals(4, wrong.totalWords)
    }

    @Test fun dictationAcceptsPinyin() {
        val r = Dictation.grade(Lang.ZH, "wǒ hěn hǎo", "我很好。", pinyin = "wǒ hěn hǎo")
        assertEquals(Verdict.CORRECT, r.verdict)
        assertTrue(Dictation.grade(Lang.ZH, "我很好", "我很好。").verdict == Verdict.CORRECT)
    }
}
