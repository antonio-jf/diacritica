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
            assertTrue(l.id, l.id.matches(Regex("zh-h${l.level}-\\d{2}")))
            assertEquals(Lang.ZH, l.lang)
        }
    }

    @Test fun mandarinCoversHsk1To6InOrder() {
        assertEquals((1..6).toList(), zh.levels)
        assertEquals("HSK 3", zh.levelName(3))
        zh.levels.forEach { assertTrue("HSK $it is empty", zh.inLevel(it).size >= 10) }
        // Lessons are listed level by level, so "next" walks the levels in order.
        assertEquals(zh.lessons.map { it.level }.sorted(), zh.lessons.map { it.level })
        // Numbered 01, 02… within each level, with no gaps.
        zh.levels.forEach { lv -> assertEquals((1..zh.inLevel(lv).size).map { "zh-h$lv-%02d".format(it) }, zh.inLevel(lv).map { it.id }) }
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
        assertEquals("zh-h1-01", zh.next(emptySet())?.id)
        val hsk1 = zh.inLevel(1).map { it.id }.toSet()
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
        assertEquals(listOf("A1", "A2", "B1", "B2"), ru.levelNames)
        ru.levels.forEach { lv ->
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
}
