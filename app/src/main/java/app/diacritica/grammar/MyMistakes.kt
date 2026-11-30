package app.diacritica.grammar

import app.diacritica.AppContainer
import app.diacritica.rehearse.LangFeedback
import app.diacritica.tests.AttemptStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Your mistakes from Rehearse rounds and reviewed tests, for Weak points (Grammar) and Ask. */
object MyMistakes {
    private val json = Json { ignoreUnknownKeys = true }

    /** Mistakes of the last 60 days (the trend compares two 30-day windows). Expects `c.tests.load()` done. */
    suspend fun recent(c: AppContainer, now: Long): List<Mistake> = withContext(Dispatchers.IO) {
        val mistakes = ArrayList<Mistake>()
        for (r in c.userDb.rehearseRounds().since(now - 2L * GrammarStats.WINDOW_DAYS * 24 * 3600 * 1000)) {
            val fb = runCatching { json.decodeFromString(ListSerializer(LangFeedback.serializer()), r.feedbackJson) }.getOrDefault(emptyList())
            fb.forEach { f -> f.errors.forEach { e -> mistakes += Mistake(f.lang, e.type, r.at, e.wrong, e.right, e.explanation) } }
        }
        val attempts = c.tests.attempts.value.filter { it.status == AttemptStatus.REVIEWED && it.review != null }
        for (a in attempts) a.review!!.answers.forEach { ar ->
            ar.errors.forEach { e -> mistakes += Mistake(ar.lang, e.type, a.submittedAt ?: a.startedAt, e.wrong, e.right, e.explanation) }
        }
        mistakes
    }

    /** Your current weak points (see [GrammarStats.weakPoints]). */
    suspend fun weakPoints(c: AppContainer, max: Int = 8): List<WeakPoint> {
        c.tests.load()
        val now = System.currentTimeMillis()
        return GrammarStats.weakPoints(recent(c, now), now, max)
    }
}
