package app.diacritica.roleplay

import app.diacritica.data.Lang
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RolePlayTest {
    private val scene = RolePlay.scenarios.first()

    @Test fun turnsStartWithTheOpeningCue() {
        val t = RolePlay.turns(listOf(Line(false, "Bonsoir !"), Line(true, "Bonsoir, une table pour deux.")))
        assertEquals(listOf("user", "model", "user"), t.map { it.role })
        assertEquals(RolePlay.OPENING, t.first().text)
    }

    @Test fun replyIsParsed() {
        val (line, done) = RolePlay.parseReply("""{"reply":"Bonsoir !","translation":"Good evening!","pinyin":"","suggestion":"Une table pour deux.","suggestionTranslation":"A table for two.","done":false}""")!!
        assertEquals("Bonsoir !", line.text)
        assertEquals("Une table pour deux.", line.suggestion)
        assertFalse(line.mine)
        assertFalse(done)
        assertTrue(RolePlay.parseReply("""{"reply":"Au revoir !","done":true}""")!!.second)
        assertEquals(null, RolePlay.parseReply("not json"))
        assertEquals(null, RolePlay.parseReply("""{"reply":""}"""))
    }

    @Test fun feedbackDropsEmptyAndUnchangedCorrections() {
        val o = Json.parseToJsonElement(
            """{"summary":"Good.","corrections":[{"said":"je suis faim","better":"j'ai faim","why":"avoir faim"},{"said":"oui","better":"oui","why":""}],"phrases":[{"text":"L'addition, s'il vous plaît.","translation":"The bill, please."},{"text":"","translation":"x"}]}""",
        ) as JsonObject
        val f = RolePlay.parseFeedback(o)
        assertEquals(1, f.corrections.size)
        assertEquals("j'ai faim", f.corrections.single().better)
        assertEquals(1, f.phrases.size)
    }

    @Test fun systemPromptHasTheSceneAndLevel() {
        val s = RolePlay.system(Lang.ZH, scene, "HSK 3")
        assertTrue(s.contains("the waiter") && s.contains("HSK 3") && s.contains("Mandarin"))
        assertTrue(s.contains("pinyin with tone marks"))
        assertTrue(RolePlay.feedbackPrompt(Lang.FR, scene, listOf(Line(true, "je suis faim"))).contains("Learner: je suis faim"))
    }
}
