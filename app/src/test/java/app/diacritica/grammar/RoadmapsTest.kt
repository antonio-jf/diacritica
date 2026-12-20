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
}
