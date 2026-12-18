package app.diacritica.review

import app.diacritica.data.DictionaryRepository
import app.diacritica.data.Lang
import app.diacritica.data.ScriptPreference
import app.diacritica.data.WordInfo
import app.diacritica.data.user.Card
import app.diacritica.data.user.CardKind
import app.diacritica.data.user.ReviewLog
import app.diacritica.data.user.UserDatabase
import java.util.Calendar

/** Everything a review screen needs for one card. */
data class ReviewItem(
    val card: Card,
    val kind: CardKind,
    val lang: Lang,
    /** The word itself, with article / pinyin etc. (null for SENTENCE cards) */
    val word: WordInfo?,
    /** The same meaning in the other active languages. */
    val translations: List<WordInfo>,
    /** English meaning label of the selected sense, e.g. "device used to open a lock". */
    val meaning: String?,
)

class ReviewRepository(
    private val db: UserDatabase,
    private val dictionary: DictionaryRepository,
) {
    private val cards = db.cards()

    /** Creates the cards that fit a saved word (missing ones only). */
    suspend fun ensureCards(lang: Lang, word: String, active: List<Lang>, script: ScriptPreference) {
        val info = runCatching { dictionary.lookup(word, lang, active, script) }.getOrNull()
        val article = info?.headword?.article
        val kinds = buildList {
            add(CardKind.RECOGNITION)
            if (lang != Lang.EN) add(CardKind.RECALL)
            if (lang != Lang.EN) add(CardKind.LISTENING)
            if (lang == Lang.ZH) add(CardKind.PINYIN)
            if (article != null && lang in setOf(Lang.DE, Lang.FR, Lang.IT, Lang.ES) && !article.endsWith("'")) add(CardKind.GENDER)
        }
        val existing = cards.kindsFor(lang.code, word).toSet()
        val now = System.currentTimeMillis()
        kinds.filter { it.name !in existing }.forEachIndexed { i, k ->
            cards.insert(Card(lang = lang.code, word = word, kind = k.name, createdAt = now + i))
        }
    }

    suspend fun removeWordCards(lang: Lang, word: String) = cards.deleteWordCards(lang.code, word)

    /**
     * Sentence cards for saved words: adds the [enabled] kinds (TRANSLATE, USE) where missing and removes the
     * kinds that were turned off. Words in English get none (like Recall). New cards follow the daily limit.
     */
    suspend fun syncSentenceKinds(enabled: Set<CardKind>) {
        for (k in listOf(CardKind.TRANSLATE, CardKind.USE)) if (k !in enabled && cards.hasKind(k.name)) cards.deleteKind(k.name)
        if (enabled.isEmpty()) return
        val now = System.currentTimeMillis()
        var n = 0
        val missing = enabled.flatMap { k ->
            cards.savedMissingKind(k.name, Lang.EN.code).map { s -> Card(lang = s.lang, word = s.word, kind = k.name, createdAt = now + n++) }
        }
        if (missing.isNotEmpty()) cards.insertAll(missing)
    }

    /** Creates cards for saved words that have none yet (words saved before Review existed). */
    suspend fun syncSavedWords(active: List<Lang>, script: ScriptPreference) {
        for (s in cards.savedWithoutCards()) {
            val lang = Lang.fromCode(s.lang) ?: continue
            ensureCards(lang, s.word, active, script)
        }
    }

    /**
     * Creates cards for words looked up in the Dictionary since [since]. The search text is resolved to
     * the dictionary headword first ("schlussel" → Schlüssel, "chiavi" → chiave), so cards use real words.
     * Returns the timestamp of the newest history item processed.
     */
    suspend fun syncHistory(since: Long, active: List<Lang>, script: ScriptPreference): Long {
        val items = db.history().since(since)
        val newest = items.maxOfOrNull { it.at }?.let { maxOf(it, since) } ?: since
        // The same search repeated (or retyped) needs only one dictionary lookup.
        for (h in items.distinctBy { it.lang to it.query.trim().lowercase() }) {
            val lang = Lang.fromCode(h.lang) ?: continue
            val r = runCatching { dictionary.lookup(h.query, lang, active, script) }.getOrNull() ?: continue
            if (r.concepts.isEmpty()) continue
            val word = r.headword?.word ?: continue
            if (cards.kindsFor(r.source.code, word).isEmpty()) ensureCards(r.source, word, active, script)
        }
        return newest
    }

    /** A SENTENCE card from Rehearse: prompt → corrected answer. */
    suspend fun addSentenceCard(lang: Lang, prompt: String, answer: String) {
        cards.insert(Card(lang = lang.code, word = "sentence:" + answer.hashCode() + ":" + prompt.hashCode(), kind = CardKind.SENTENCE.name, front = prompt, back = answer))
    }

    fun startOfToday(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    /**
     * Today's session: due cards, then new ones up to today's remaining allowance, with **one card per word
     * a day**. Learning cards always come back; a due review card waits until tomorrow if another card of
     * its word was already reviewed today (or is in this session). New cards take turns between words
     * you haven't met yet (their first card, usually Meaning) and the next card type of words whose cards
     * have all left learning, so the allowance spreads across many words instead of one word's 5–7 cards.
     */
    suspend fun queue(newPerDay: Int): List<Card> {
        val today = startOfToday()
        val allowance = (newPerDay - cards.newIntroducedSince(today)).coerceAtLeast(0)
        val status = cards.wordStatus(today).associateBy { it.lang to it.word }
        val picked = mutableSetOf<Pair<String, String>>()
        val due = mutableListOf<Card>()
        for (c in cards.dueStarted(System.currentTimeMillis())) {
            val key = c.lang to c.word
            val learning = c.state == 1 || c.state == 3
            if (!learning && (key in picked || status[key]?.touchedToday == 1)) continue
            picked += key
            due += c
        }
        if (allowance == 0) return spreadWords(due)
        val unseen = mutableListOf<Card>()
        val next = mutableListOf<Card>()
        val considered = mutableSetOf<Pair<String, String>>()
        for (c in cards.newCards()) {
            val key = c.lang to c.word
            if (key in picked || !considered.add(key)) continue
            val st = status[key]
            when {
                st == null || st.started == 0 -> unseen += c
                st.learning == 0 && st.touchedToday == 0 -> next += c
            }
            if (unseen.size >= allowance && next.size >= allowance) break
        }
        val fresh = mutableListOf<Card>()
        var i = 0
        while (fresh.size < allowance && (i < unseen.size || i < next.size)) {
            unseen.getOrNull(i)?.let { if (fresh.size < allowance) fresh += it }
            next.getOrNull(i)?.let { if (fresh.size < allowance) fresh += it }
            i++
        }
        return spreadWords(due + fresh)
    }

    /** Moves a card that follows another card of the same word further down, where it can. */
    private fun spreadWords(list: List<Card>): List<Card> {
        val out = list.toMutableList()
        for (i in 1 until out.size) {
            if (out[i].lang == out[i - 1].lang && out[i].word == out[i - 1].word) {
                val j = (i + 1 until out.size).firstOrNull { out[it].lang != out[i - 1].lang || out[it].word != out[i - 1].word } ?: continue
                out.add(i, out.removeAt(j))
            }
        }
        return out
    }

    suspend fun load(card: Card, active: List<Lang>, script: ScriptPreference): ReviewItem {
        val lang = Lang.fromCode(card.lang) ?: Lang.EN
        val kind = runCatching { CardKind.valueOf(card.kind) }.getOrDefault(CardKind.RECOGNITION)
        if (kind == CardKind.SENTENCE) return ReviewItem(card, kind, lang, null, emptyList(), null)
        // TRANSLATE and USE load like word cards; their sentence is prepared by the screen.
        val r = runCatching { dictionary.lookup(card.word, lang, active, script) }.getOrNull()
        val word = r?.headword ?: WordInfo(lang, card.word)
        val translations = r?.results?.mapNotNull { it.words.firstOrNull() } ?: emptyList()
        val meaning = r?.concepts?.getOrNull(r.selected)?.label?.ifBlank { null }
        return ReviewItem(card, kind, lang, word, translations, meaning)
    }

    suspend fun rate(card: Card, rating: Fsrs.Rating): Card {
        val now = System.currentTimeMillis()
        val result = Fsrs.review(card, rating, now)
        cards.update(result.card)
        cards.log(ReviewLog(cardId = card.id, at = now, rating = rating.value, scheduledDays = result.scheduledDays))
        return result.card
    }

    /** Consecutive days (ending today, or yesterday if today has no review yet) with at least one review. */
}
