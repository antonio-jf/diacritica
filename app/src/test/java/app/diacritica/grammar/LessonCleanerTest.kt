package app.diacritica.grammar

import app.diacritica.data.Lang
import app.diacritica.tests.Lesson
import app.diacritica.tests.LessonExample
import app.diacritica.tests.LessonSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class LessonCleanerTest {
    // What Gemini wrote in a real HSK 1 lesson (Dates and clock time).
    private val leaked = "èr líng èr sān nián wǔ yuè liù hào숱로원데스파이트오브차이니즈데이타임요청온리일부단어만적용됨아님정상출력: èr líng èr sān nián wǔ yuè liù hào"

    @Test fun readingKeepsOneCleanCopy() {
        assertEquals("èr líng èr sān nián wǔ yuè liù hào", LessonCleaner.reading(leaked))
        assertEquals("jīn tiān shì", LessonCleaner.reading("jīn tiān shìสวัสดี: jīn tiān shì"))
        assertEquals("Wǒ shì xuésheng.", LessonCleaner.reading("Wǒ shì xuésheng."))
        assertEquals("", LessonCleaner.reading("출력"))
    }

    @Test fun textDropsScriptsForeignToTheLesson() {
        assertEquals("今天是2026年1月1日", LessonCleaner.text("今天是2026年1月1日", Lang.ZH))
        assertEquals("Use 号 when speaking.", LessonCleaner.text("Use 号 when ภาษาไทย speaking.", Lang.ZH))
        assertEquals("저는 학생이에요.", LessonCleaner.text("저는 학생이에요.", Lang.KO))
        assertEquals("Я студент.", LessonCleaner.text("Я студент.", Lang.RU))
        assertEquals("Я студент.", LessonCleaner.text("Я 학생 студент.", Lang.RU))
        // Unchanged text keeps its identity (no needless copies).
        val s = "The month uses the number plus 月."
        assertSame(s, LessonCleaner.text(s, Lang.ZH))
    }

    @Test fun cleansWholeLessons() {
        val l = Lesson(
            title = "Dates", lang = Lang.ZH, explanation = "Big to small.",
            sections = listOf(LessonSection("Years", "Each digit is read.", listOf(LessonExample("2023年5月6号", "May 6, 2023", leaked, "")))),
        )
        val e = LessonCleaner.clean(l).sections[0].examples[0]
        assertEquals("èr líng èr sān nián wǔ yuè liù hào", e.reading)
        assertEquals("2023年5月6号", e.text)
    }

    @Test fun readingGivenTwiceIsShownOnce() {
        // From the user's screenshot (HSK 2 · 正在……呢).
        assertEquals("Tā zhèngzài kànshū ne.", LessonCleaner.reading("tā zhèngzài kàn shū ne . (Tā zhèngzài kànshū ne.)"))
        assertEquals("Dìdi zhèngzài tīng yīnyuè.", LessonCleaner.reading("dìdi zhèngzài tīng yīnyuè . (Dìdi zhèngzài tīng yīnyuè.)"))
        assertEquals("Tāmen zài mǎi dōngxi ne.", LessonCleaner.reading("tāmen zài mǎi dōngxi ne . (Tāmen zài mǎi dōngxi ne.)"))
        assertEquals("Wǒ hěn hǎo.", LessonCleaner.reading("Wǒ hěn hǎo. Wǒ hěn hǎo."))
        // A real bracket stays.
        assertEquals("Nǐ hǎo! (said ní hǎo)", LessonCleaner.reading("Nǐ hǎo! (said ní hǎo)"))
        assertEquals("Māma mà mǎ ma?", LessonCleaner.reading("Māma mà mǎ ma?"))
    }

    @Test
    fun dropsGeminiThinkingAloudInThePinyin() {
        val text = "她高兴得跳了起来。"
        val good = "Tā gāoxìng de tiào le qǐlái."
        val slop = "Tā gāoxìng de tiào le qǐlái shapuòsuyuànqiánniánleyaoqiúyàosuǒsuìbùshìbiékuànghuàjiànniánjiùzhèshì de yàngzi, wait no, " +
            "Tā gāoxìng de tiào le qǐlái shūshì. Just Tā gāoxìng de tiào le qǐlái shìbùbì... Wait, Tā gāoxìng de tiào le qǐlái is correct pinyin: " +
            "Tā gāoxìng de tiào le qǐlái. Let us use: Tā gāoxìng de tiào le qǐlái."
        assertEquals(good, LessonCleaner.reading(slop, text, Lang.ZH))
        assertEquals(good, LessonCleaner.reading(good, text, Lang.ZH))
        // Nothing usable: no reading rather than junk.
        assertEquals("", LessonCleaner.reading("shapuòsuyuànqiánniánleyaoqiúyàosuǒsuì", "你好", Lang.ZH))
        // Numbers and Latin names are longer read out than written.
        val year = "Èr líng èr liù nián Anna zhǎngle bǎi fēn zhī wǔshí."
        assertEquals(year, LessonCleaner.reading(year, "2026年Anna涨了50%。", Lang.ZH))
    }
}
