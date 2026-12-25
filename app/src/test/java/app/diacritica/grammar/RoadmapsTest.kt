package app.diacritica.grammar

import app.diacritica.data.Lang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoadmapsTest {
    private val zh = Roadmaps.mandarin

    @Test fun idsAreUniqueAndMatchTheirLevel() {
        val ids = Roadmaps.all.values.flatMap { r -> r.lessons.map { it.id } }
        assertEquals(ids.size, ids.toSet().size)
        zh.lessons.forEach { l ->
            assertTrue(l.id, l.id.matches(Regex(if (l.level == 0) "zh-py-\\d{2}" else "zh-h${l.level}-\\d{2}")))
            assertEquals(Lang.ZH, l.lang)
        }
    }

    @Test fun mandarinCoversHsk1To6InOrder() {
        assertEquals((0..6).toList(), zh.levels)
        assertEquals("Pinyin", zh.levelName(0))
        assertEquals("HSK 3", zh.levelName(3))
        assertTrue(zh.inLevel(0).size >= 5)
        (1..6).forEach { assertTrue("HSK $it is empty", zh.inLevel(it).size >= 10) }
        // Lessons are listed level by level, so "next" walks the levels in order.
        assertEquals(zh.lessons.map { it.level }.sorted(), zh.lessons.map { it.level })
        // Numbered 01, 02… within each level, with no gaps.
        (1..6).forEach { lv -> assertEquals((1..zh.inLevel(lv).size).map { "zh-h$lv-%02d".format(it) }, zh.inLevel(lv).map { it.id }) }
    }

    @Test fun everyLessonHasAnOfflineSummary() {
        val han = Regex("\\p{IsHan}")
        zh.lessons.forEach { l ->
            assertTrue(l.id, l.title.isNotBlank() && l.pattern.isNotBlank() && l.blurb.isNotBlank() && l.translation.isNotBlank())
            assertTrue(l.id, han.containsMatchIn(l.example))
            assertTrue("${l.id} has no pinyin", l.reading.isNotBlank() && !han.containsMatchIn(l.reading))
        }
    }

    @Test fun nextAndAfterFollowTheRoadmap() {
        // The pinyin level comes first.
        assertEquals("zh-py-01", zh.next(emptySet())?.id)
        assertEquals("zh-h1-01", zh.after(zh.inLevel(0).last().id)?.id)
        val hsk1 = (zh.inLevel(0) + zh.inLevel(1)).map { it.id }.toSet()
        assertEquals("zh-h2-01", zh.next(hsk1)?.id)
        // A skipped lesson in an earlier level comes back first.
        assertEquals("zh-h1-03", zh.next(hsk1 - "zh-h1-03")?.id)
        assertNull(zh.next(zh.lessons.map { it.id }.toSet()))
        assertEquals("zh-h2-01", zh.after(zh.inLevel(1).last().id)?.id)
        assertNull(zh.after(zh.lessons.last().id))
        assertEquals(3, zh.numberInLevel(Roadmaps.lesson("zh-h4-03")!!))
    }

    @Test fun requestNamesTheLevel() {
        val l = Roadmaps.lesson("zh-h3-01")!!
        val r = l.request(zh.levelName(l.level))
        assertTrue(r.contains("把") && r.contains("HSK 3"))
    }

    private val ru = Roadmaps.russian

    @Test fun russianCoversA1ToB2() {
        assertEquals(listOf("Alphabet", "A1", "A2", "B1", "B2"), ru.levelNames)
        assertEquals("ru-ab-01", ru.next(emptySet())?.id)
        (1..4).forEach { lv ->
            val code = ru.levelName(lv).lowercase()
            assertEquals((1..ru.inLevel(lv).size).map { "ru-$code-%02d".format(it) }, ru.inLevel(lv).map { it.id })
            assertTrue(ru.inLevel(lv).size >= 10)
        }
        assertEquals(Lang.RU, ru.lessons.first().lang)
        assertEquals(ru, Roadmaps.of(Lang.RU))
    }

    @Test fun russianReadingHasStressMarksAndExampleIsPlain() {
        val cyr = Regex("\\p{IsCyrillic}")
        ru.lessons.forEach { l ->
            assertTrue(l.id, cyr.containsMatchIn(l.example) && l.translation.isNotBlank() && l.pattern.isNotBlank())
            assertTrue("${l.id}: no ' left", !l.reading.contains("'") && !l.example.contains('\u0301'))
            assertEquals(l.id, l.example, l.reading.replace("\u0301", ""))
        }
        assertEquals("Я студе\u0301нт.", Roadmaps.lesson("ru-a1-01")!!.reading)
        assertTrue(ru.lessons.count { '\u0301' in it.reading } > 50)
    }

    @Test fun russianRequestNamesTheCefrLevel() {
        val l = Roadmaps.lesson("ru-b1-03")!!
        assertTrue(l.request(ru.levelName(l.level)).contains("B1 (CEFR) Russian"))
    }

    @Test fun onlyTestsOverSeventyPercentMarkALessonLearned() {
        assertEquals("zh-h2-07", RoadmapProgress.lessonForTest(RoadmapProgress.testId("zh-h2-07")))
        assertNull(RoadmapProgress.lessonForTest("lesson-ba-sentences"))
        assertNull(RoadmapProgress.lessonForTest("roadmap-"))
        assertEquals(70, RoadmapProgress.PASS_SCORE)
    }

    private val ko = Roadmaps.korean

    @Test fun koreanHasHangulThenTopik1To4() {
        assertEquals(listOf("Hangul", "TOPIK 1", "TOPIK 2", "TOPIK 3", "TOPIK 4"), ko.levelNames)
        assertEquals(ko, Roadmaps.of(Lang.KO))
        assertEquals((1..ko.inLevel(0).size).map { "ko-hg-%02d".format(it) }, ko.inLevel(0).map { it.id })
        (1..4).forEach { lv ->
            assertEquals((1..ko.inLevel(lv).size).map { "ko-t$lv-%02d".format(it) }, ko.inLevel(lv).map { it.id })
            assertTrue(ko.inLevel(lv).size >= 10)
        }
        val hangul = Regex("[\\uAC00-\\uD7A3\\u3131-\\u318E]")
        ko.lessons.forEach { l ->
            assertTrue(l.id, hangul.containsMatchIn(l.example) && l.reading.isNotBlank() && !hangul.containsMatchIn(l.reading))
        }
        assertTrue(Roadmaps.lesson("ko-t2-03")!!.request("TOPIK 2").contains("TOPIK 2 Korean"))
    }

    @Test fun everyRoadmapStartsWithItsScriptLevel() {
        Roadmaps.all.values.forEach { r ->
            assertEquals(0, r.levels.first())
            assertTrue(r.lang.code, r.inLevel(0).isNotEmpty() && r.inLevel(0).all { it.intro })
            assertEquals(0, r.lessons.first().level)
            assertTrue(r.inLevel(0).first().request(r.levelName(0)).contains("pronunciation"))
        }
        // Lessons are written at a CEFR level: the script level counts as A1, TOPIK 3 as B1.
        assertEquals("A1", Roadmaps.cefr(Roadmaps.lesson("ko-hg-01")!!))
        assertEquals("B1", Roadmaps.cefr(Roadmaps.lesson("ko-t3-01")!!))
        assertEquals("B2", Roadmaps.cefr(Roadmaps.lesson("ru-b2-01")!!))
    }

    private val italian = Roadmaps.italian

    @Test fun italianHasPronunciationThenA1ToC1() {
        assertEquals(listOf("Pronunciation", "A1", "A2", "B1", "B2", "C1"), italian.levelNames)
        assertEquals(italian, Roadmaps.of(Lang.IT))
        assertEquals((1..italian.inLevel(0).size).map { "it-pr-%02d".format(it) }, italian.inLevel(0).map { it.id })
        (1..5).forEach { lv ->
            val code = italian.levelName(lv).lowercase()
            assertEquals((1..italian.inLevel(lv).size).map { "it-$code-%02d".format(it) }, italian.inLevel(lv).map { it.id })
            assertTrue(italian.inLevel(lv).size >= 10)
        }
        italian.lessons.forEach { l ->
            assertTrue(l.id, l.example.isNotBlank() && l.translation.isNotBlank() && l.reading.isEmpty())
            assertTrue(l.id, l.example.all { it.code < 0x0250 || it in "’—–“”…" })
        }
        assertEquals("C1", Roadmaps.cefr(Roadmaps.lesson("it-c1-01")!!))
        assertTrue(Roadmaps.lesson("it-b1-05")!!.request("B1").contains("B1 (CEFR) Italian"))
    }
}
