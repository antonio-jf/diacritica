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
        _state.update { it.copy(writing = it.writing + l.id, errors = it.errors - l.id) }
        scope.launch {
            val kept = _state.value.written[l.id]
            if (kept != null && (kept in lessons.full.value || runCatching { stillKept(kept) }.getOrDefault(false))) {
                lessons.reload()
                _state.update { it.copy(writing = it.writing - l.id) }
                return@launch
            }
            val zh = l.lang == app.diacritica.data.Lang.ZH
            val r = lessons.askNow(l.request(levelName), l.lang, hsk = l.level.coerceAtLeast(1).takeIf { zh }, level = Roadmaps.cefr(l).takeIf { !zh })
            r.onSuccess { key ->
                _state.update { it.copy(written = it.written + (l.id to key), writing = it.writing - l.id) }
                save()
            }.onFailure { e ->
                _state.update { it.copy(writing = it.writing - l.id, errors = it.errors + (l.id to (e.message ?: "Couldn't write the lesson. Try again."))) }
            }
        }
    }
}
