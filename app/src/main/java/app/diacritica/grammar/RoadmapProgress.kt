package app.diacritica.grammar

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** What the Roadmap screens show. */
data class RoadmapState(
    /** Lessons marked as learned. */
    val done: Set<String> = emptySet(),
    /** Lesson id → full lesson key, for lessons already written. */
    val written: Map<String, String> = emptyMap(),
    /** Lessons Gemini is writing now. */
    val writing: Set<String> = emptySet(),
    /** Lesson id → why writing it failed. */
    val errors: Map<String, String> = emptyMap(),
    /** "Write all lessons" in progress or just finished, or null. */
    val batch: Batch? = null,
)

/** Writing many full lessons one after another. */
data class Batch(
    /** The level being written, e.g. "HSK 2". */
    val label: String,
    val total: Int,
    val written: Int = 0,
    val failed: Int = 0,
    /** Title of the lesson being written now (null when finished). */
    val current: String? = null,
    val running: Boolean = true,
    /** Why it stopped early, if it did. */
    val stopped: String? = null,
)

@Serializable
private data class RoadmapFile(val done: List<String> = emptyList(), val written: Map<String, String> = emptyMap())

/**
 * Progress through the grammar roadmaps, kept in `files/roadmap/progress.json` (part of backups). Full lessons
 * are written by Gemini at the lesson's own level, keep being written if you leave the screen, and are stored
 * with your other full lessons.
 */
class RoadmapProgress(
    private val dir: File,
    private val lessons: LessonLibrary,
    /** Whether a full lesson with this key is still stored (it can be deleted in Grammar › Full lessons). */
    private val stillKept: suspend (String) -> Boolean,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }
    private val file get() = File(dir, "progress.json")

    private val _state = MutableStateFlow(read())
    val state: StateFlow<RoadmapState> = _state.asStateFlow()

    private fun read(): RoadmapState = runCatching {
        val f = json.decodeFromString(RoadmapFile.serializer(), file.readText())
        RoadmapState(done = f.done.toSet(), written = f.written)
    }.getOrDefault(RoadmapState())

    private fun save() {
        val s = _state.value
        scope.launch {
            runCatching {
                dir.mkdirs()
                val tmp = File(dir, "progress.json.tmp")
                tmp.writeText(json.encodeToString(RoadmapFile.serializer(), RoadmapFile(s.done.sorted(), s.written)))
                tmp.renameTo(file)
            }
        }
    }

    fun setDone(id: String, done: Boolean) {
        _state.update { it.copy(done = if (done) it.done + id else it.done - id) }
        save()
    }

    /** Marks every lesson of a level learned (or not), e.g. to skip a level you already know. */
    fun setLevelDone(ids: List<String>, done: Boolean) {
        _state.update { it.copy(done = if (done) it.done + ids else it.done - ids.toSet()) }
        save()
    }

    /** The roadmap lesson whose full lesson has this key ([LessonWriter.key]), if any. */
    fun lessonForKey(key: String): String? = _state.value.written.entries.firstOrNull { it.value == key }?.key

    /** Writes a full lesson again, at its own level when it belongs to a roadmap. */
    fun regenerate(key: String, l: app.diacritica.tests.Lesson) {
        val r = lessonForKey(key)?.let { Roadmaps.lesson(it) }
        lessons.regenerate(key, l, hsk = r?.let { hsk(it) }, level = r?.let { cefr(it) })
    }

    /** The level a roadmap lesson is written at: HSK for Mandarin, CEFR for the others. */
    private fun hsk(l: RoadmapLesson): Int? = l.level.coerceAtLeast(1).takeIf { l.lang == app.diacritica.data.Lang.ZH }
    private fun cefr(l: RoadmapLesson): String? = Roadmaps.cefr(l).takeIf { l.lang != app.diacritica.data.Lang.ZH }

    /**
     * A reviewed practice test: a roadmap lesson's test scoring over [PASS_SCORE] marks the lesson learned.
     * Returns the roadmap lesson id when it did.
     */
    fun recordTest(testId: String, score: Int): String? {
        val id = lessonForTest(testId) ?: return null
        if (score <= PASS_SCORE) return null
        setDone(id, true)
        return id
    }

    companion object {
        /** Pause between lessons in "Write all lessons", and before trying a failed one again. */
        private const val GAP_MS = 4_000L
        private const val RETRY_MS = 20_000L
        /** A practice test has to score more than this (out of 100) to mark its lesson learned. */
        const val PASS_SCORE = 70
        private const val TEST_PREFIX = "roadmap-"
        fun testId(lessonId: String) = TEST_PREFIX + lessonId
        fun lessonForTest(testId: String): String? = testId.removePrefix(TEST_PREFIX).takeIf { testId.startsWith(TEST_PREFIX) && it.isNotEmpty() }
    }

    /** Writes the full lesson for [l] with Gemini (once; afterwards it's kept). */
    fun write(l: RoadmapLesson, levelName: String) {
        lessons.load()
        if (l.id in _state.value.writing) return
        scope.launch { writeOne(l, levelName) }
    }

    /** Writes one lesson now; null when it's written (or was already), else why it failed. */
    private suspend fun writeOne(l: RoadmapLesson, levelName: String): String? {
        _state.update { it.copy(writing = it.writing + l.id, errors = it.errors - l.id) }
        val kept = _state.value.written[l.id]
        if (kept != null && (kept in lessons.full.value || runCatching { stillKept(kept) }.getOrDefault(false))) {
            lessons.reload()
            _state.update { it.copy(writing = it.writing - l.id) }
            return null
        }
        val r = lessons.askNow(l.request(levelName), l.lang, hsk = hsk(l), level = cefr(l))
        return r.fold(
            onSuccess = { key ->
                _state.update { it.copy(written = it.written + (l.id to key), writing = it.writing - l.id) }
                save()
                null
            },
            onFailure = { e ->
                val msg = e.message ?: "Couldn't write the lesson. Try again."
                _state.update { it.copy(writing = it.writing - l.id, errors = it.errors + (l.id to msg)) }
                msg
            },
        )
    }

    private var batchJob: kotlinx.coroutines.Job? = null

    /** The lessons of [list] whose full lesson isn't written yet. */
    fun unwritten(list: List<RoadmapLesson>): List<RoadmapLesson> = list.filter { it.id !in _state.value.written }

    /**
     * "Write all lessons": writes the full lessons of [list] that aren't written yet, one after another, a few
     * seconds apart (Gemini's free tier limits requests per minute). A failed lesson is tried once more after a
     * pause; two failures in a row (no key, no connection, daily limit) stop the batch.
     */
    fun writeAll(map: Roadmap, list: List<RoadmapLesson>, label: String) {
        if (batchJob?.isActive == true) return
        val todo = unwritten(list)
        if (todo.isEmpty()) return
        lessons.load()
        _state.update { it.copy(batch = Batch(label, todo.size)) }
        batchJob = scope.launch {
            var inARow = 0
            for ((i, l) in todo.withIndex()) {
                _state.update { s -> s.copy(batch = s.batch?.copy(current = l.title)) }
                var err = writeOne(l, map.levelName(l.level))
                if (err != null) {
                    kotlinx.coroutines.delay(RETRY_MS)
                    err = writeOne(l, map.levelName(l.level))
                }
                if (err == null) {
                    inARow = 0
                    _state.update { s -> s.copy(batch = s.batch?.copy(written = s.batch.written + 1)) }
                } else {
                    inARow++
                    _state.update { s -> s.copy(batch = s.batch?.copy(failed = s.batch.failed + 1)) }
                    if (inARow >= 2) {
                        _state.update { s -> s.copy(batch = s.batch?.copy(running = false, current = null, stopped = err)) }
                        return@launch
                    }
                }
                if (i < todo.lastIndex) kotlinx.coroutines.delay(GAP_MS)
            }
            _state.update { s -> s.copy(batch = s.batch?.copy(running = false, current = null)) }
        }
    }

    /** Stops "Write all lessons" after the lesson being written now (that one is kept if it finishes). */
    fun stopBatch() {
        batchJob?.cancel()
        _state.update { s -> s.copy(batch = s.batch?.copy(running = false, current = null, stopped = "Stopped."), writing = emptySet()) }
    }

    /** Hides the finished batch's summary. */
    fun dismissBatch() { if (batchJob?.isActive != true) _state.update { it.copy(batch = null) } }
}
