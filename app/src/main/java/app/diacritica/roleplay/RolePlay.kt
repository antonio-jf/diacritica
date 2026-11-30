package app.diacritica.roleplay

import app.diacritica.data.Lang
import app.diacritica.rehearse.GeminiClient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/** A scene to act out: where it happens, who you are and who Gemini plays. */
data class Scenario(val id: String, val title: String, val setting: String, val you: String, val them: String)

/** One line of the conversation. Gemini's lines carry a translation, pinyin (Mandarin) and a suggested reply. */
data class Line(
    val mine: Boolean,
    val text: String,
    val translation: String = "",
    val pinyin: String = "",
    /** Something you could say next, in the language, with its translation (Gemini's lines only). */
    val suggestion: String = "",
    val suggestionTranslation: String = "",
)

data class Correction(val said: String, val better: String, val why: String)
data class Phrase(val text: String, val translation: String)
data class Feedback(val summary: String, val corrections: List<Correction>, val phrases: List<Phrase>)

/** Role-play: prompts, schemas and parsing (no Android). */
object RolePlay {
    val scenarios = listOf(
        Scenario("restaurant", "Ordering at a restaurant", "a busy local restaurant at dinner time", "a customer", "the waiter"),
        Scenario("flat", "Renting a flat", "a flat viewing", "someone looking for a flat to rent", "the landlord"),
        Scenario("doctor", "At the doctor's", "a doctor's surgery", "a patient who has had a bad cold for a week", "the doctor"),
        Scenario("hotel", "Hotel check-in", "a hotel reception desk, where something is wrong with the booking", "a guest arriving", "the receptionist"),
        Scenario("directions", "Asking the way", "a street in the city centre", "a tourist who is lost", "a friendly local"),
        Scenario("market", "At the market", "an open-air market", "a shopper", "a stallholder selling fruit and vegetables"),
        Scenario("train", "At the station", "a train station ticket office; your train has just been cancelled", "a traveller", "the ticket clerk"),
        Scenario("party", "Small talk at a party", "a friend's birthday party", "a guest who knows only the host", "another guest"),
        Scenario("interview", "Job interview", "a job interview for an office job", "the candidate", "the interviewer"),
        Scenario("shop", "Returning something", "a clothes shop", "a customer returning a jacket that's too small", "the shop assistant"),
    )
    /** Id of the scene you describe yourself. */
    const val CUSTOM = "custom"

    /** What the AI is told: the scene, the level and the rules of the game. */
    fun system(lang: Lang, s: Scenario, level: String): String = buildString {
        appendLine("You are role-playing with a language learner who is practising ${lang.englishName}.")
        appendLine("Scene: ${s.setting}. You are ${s.them}; the learner is ${s.you}.")
        appendLine("Set it in a place where ${lang.englishName} is spoken, with local names, prices in the local money and local customs.")
        appendLine()
        appendLine("Rules:")
        appendLine("- \"reply\" is only what your character says, in ${lang.englishName}, at $level level: 1–3 short sentences, natural everyday speech. No narration, no stage directions.")
        appendLine("- Stay in character. React to what the learner says, ask questions to keep it going, and bring in one small complication along the way.")
        appendLine("- Don't correct the learner: answer as a patient native would. If you can't understand them, ask them in character to say it again or differently.")
        appendLine("- If they write in English or Spanish, or ask for help, stay in character and answer simply in ${lang.englishName}.")
        if (lang == Lang.ZH) appendLine("- Mandarin: simplified characters; \"pinyin\" is the reply in pinyin with tone marks.") else appendLine("- \"pinyin\" is empty.")
        appendLine("- \"translation\": the reply in English.")
        appendLine("- \"suggestion\": one natural thing the learner could say next, in ${lang.englishName}, at their level; \"suggestionTranslation\" in English.")
        append("- \"done\": true once the scene has come to a natural end (you say goodbye); otherwise false.")
    }

    /** The first message: asks the character to open the scene. */
    const val OPENING = "(Start the scene: say your first line to the learner.)"

    /** The turns sent to Gemini: the opening cue, then the conversation. */
    fun turns(lines: List<Line>): List<GeminiClient.Turn> =
        listOf(GeminiClient.Turn("user", OPENING)) + lines.map { GeminiClient.Turn(if (it.mine) "user" else "model", it.text) }

    fun replySchema() = obj(
        "reply" to str(), "translation" to str(), "pinyin" to str(),
        "suggestion" to str(), "suggestionTranslation" to str(), "done" to buildJsonObject { put("type", "BOOLEAN") },
        required = listOf("reply", "translation", "suggestion", "suggestionTranslation", "done"),
    )

    /** Gemini's line and whether the scene is over; null if the reply isn't usable. */
    fun parseReply(raw: String): Pair<Line, Boolean>? {
        val o = runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull() ?: return null
        val reply = o.s("reply").ifEmpty { return null }
        return Line(
            mine = false, text = reply, translation = o.s("translation"), pinyin = o.s("pinyin"),
            suggestion = o.s("suggestion"), suggestionTranslation = o.s("suggestionTranslation"),
        ) to (o.s("done") == "true")
    }

    fun feedbackPrompt(lang: Lang, s: Scenario, lines: List<Line>): String = buildString {
        appendLine("A learner of ${lang.englishName} just acted out this scene: ${s.setting}. They were ${s.you}; the other person was ${s.them}.")
        appendLine("Transcript (Learner = the learner):")
        lines.forEach { appendLine((if (it.mine) "Learner: " else "Other: ") + it.text) }
        appendLine()
        appendLine("Give feedback in English:")
        appendLine("- \"summary\": 2–3 sentences: how they did, honestly and kindly, and the one thing to work on.")
        appendLine("- \"corrections\": real mistakes in the learner's lines only (grammar, wrong words, unnatural phrasing), at most 8, most important first: \"said\" (their words, exactly), \"better\" (the corrected or more natural version), \"why\" (one short sentence). Empty if there were none. Lines in English or Spanish aren't mistakes; skip them.")
        append("- \"phrases\": up to 5 useful phrases for this situation, in ${lang.englishName}, ideally ones they could have used, each with an English \"translation\".")
    }

    fun feedbackSchema() = obj(
        "summary" to str(),
        "corrections" to arr(obj("said" to str(), "better" to str(), "why" to str(), required = listOf("said", "better", "why"))),
        "phrases" to arr(obj("text" to str(), "translation" to str(), required = listOf("text", "translation"))),
        required = listOf("summary", "corrections", "phrases"),
    )

    fun parseFeedback(o: JsonObject): Feedback = Feedback(
        summary = o.s("summary"),
        corrections = (o["corrections"] as? JsonArray).orEmpty().mapNotNull { e ->
            val x = e as? JsonObject ?: return@mapNotNull null
            Correction(x.s("said"), x.s("better"), x.s("why")).takeIf { it.said.isNotEmpty() && it.better.isNotEmpty() && it.said != it.better }
        },
        phrases = (o["phrases"] as? JsonArray).orEmpty().mapNotNull { e ->
            val x = e as? JsonObject ?: return@mapNotNull null
            Phrase(x.s("text"), x.s("translation")).takeIf { it.text.isNotEmpty() }
        },
    )

    private val json = Json { ignoreUnknownKeys = true }
    private fun JsonObject.s(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
    private fun str() = buildJsonObject { put("type", "STRING") }
    private fun arr(items: JsonObject) = buildJsonObject { put("type", "ARRAY"); put("items", items) }
    private fun obj(vararg props: Pair<String, JsonObject>, required: List<String>) = buildJsonObject {
        put("type", "OBJECT")
        put("properties", buildJsonObject { props.forEach { (k, v) -> put(k, v) } })
        put("required", buildJsonArray { required.forEach { add(JsonPrimitive(it)) } })
    }
}
