package app.diacritica.ui.tests

import app.diacritica.tests.TestRequest
import app.diacritica.tests.shownWhy
import app.diacritica.tests.TestGenerator
import app.diacritica.undo.deleteTestAttempt
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.diacritica.AppContainer
import app.diacritica.data.Lang
import app.diacritica.rehearse.GeminiClient
import app.diacritica.tests.AttemptStatus
import app.diacritica.tests.Lesson
import app.diacritica.tests.TestAttempt
import app.diacritica.tests.TestBank
import app.diacritica.tests.TestReviewer
import app.diacritica.tests.TestSet
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface TestsPage {
    data object List : TestsPage
    data class Take(val attemptId: Long) : TestsPage
    data class Result(val attemptId: Long) : TestsPage
    /** Gemini is writing new sentences for [test], which you've taken before ([lesson]: the one it practises). */
    data class Writing(val test: TestSet, val source: Lang, val langs: kotlin.collections.List<Lang>, val lesson: Lesson?) : TestsPage
}

data class TestsUiState(
    val page: TestsPage = TestsPage.List,
    /** Sentence shown while taking a test. */
    val position: Int = 0,
    val reviewing: Boolean = false,
    val message: String? = null,
    /** Gemini is writing a new test. */
    val generating: Boolean = false,
    val generateError: String? = null,
    /** Why new sentences couldn't be written ([TestsPage.Writing]). */
    val writeError: String? = null,
)

class TestsViewModel(private val c: AppContainer) : ViewModel() {
    /** Full lessons, shared with the other screens. */
    val lessons = c.lessons.also { it.load() }
    private val _state = MutableStateFlow(TestsUiState())
    val state: StateFlow<TestsUiState> = _state.asStateFlow()
    val attempts: StateFlow<List<TestAttempt>> = c.tests.attempts
    val tests: List<TestSet> get() = c.tests.tests
    /** Tests written on demand, newest first. */
    val generated: StateFlow<List<TestSet>> = c.tests.generated

    /** Asks Gemini for a new test with these settings; it appears under "Your tests". */
    fun generate(r: TestRequest) {
        if (_state.value.generating) return
        _state.update { it.copy(generating = true, generateError = null) }
        viewModelScope.launch {
            val s = c.settings.settings.first()
            val result = when {
                s.geminiKey.isBlank() -> Result.failure(GeminiClient.GeminiException("New tests are written by Gemini: add your API key in Settings."))
                !c.online.isOnline() -> Result.failure(GeminiClient.GeminiException("You're offline. Connect to write a new test."))
                else -> runCatching { TestGenerator.generate(c.gemini, s.geminiKey, s.geminiModel, r) }
            }
            result.onSuccess { t -> c.tests.addGenerated(t) }
            _state.update {
                it.copy(generating = false, generateError = result.exceptionOrNull()?.let { e -> (e as? GeminiClient.GeminiException)?.message ?: "Couldn't write the test. Try again." })
            }
        }
    }

    fun deleteGenerated(t: TestSet) {
        viewModelScope.launch {
            c.tests.deleteGenerated(t.id)
            c.undo.offer("“${t.title}” deleted") { c.tests.addGenerated(t) }
        }
    }
    private var saveJob: Job? = null
    private var writeJob: Job? = null

    init { viewModelScope.launch { c.tests.load() } }

    fun testFor(a: TestAttempt): TestSet? = a.custom ?: c.tests.test(a.testId)

    /** Your languages minus the one the sentences are shown in; by default the ones you're learning (not EN/ES). */
    fun defaultTargets(active: List<Lang>, source: Lang): List<Lang> =
        active.filter { it != source && it != Lang.EN && it != Lang.ES }.ifEmpty { active.filter { it != source } }

    /** Starts a test, or resumes its unfinished draft with the same languages. */
    fun start(test: TestSet, source: Lang, langs: List<Lang>) {
        if (langs.isEmpty()) return
        viewModelScope.launch {
            c.tests.load()
            // A draft with other sentences (from taking it again) is a different one.
            val draft = attempts.value.firstOrNull { it.isDraftOf(test, source, langs) && testFor(it)?.items == test.items }
            if (draft != null) resume(draft) else begin(test, source, langs)
        }
    }

    private fun TestAttempt.isDraftOf(test: TestSet, source: Lang, langs: List<Lang>) =
        testId == test.id && title == test.title && status == AttemptStatus.DRAFT && this.source == source && this.langs == langs

    /** Opens a draft at its first empty answer. */
    private fun resume(a: TestAttempt) {
        val n = testFor(a)?.items?.size ?: 0
        val firstEmpty = (0 until n).firstOrNull { i -> a.langs.any { a.answer(i, it).isBlank() } } ?: 0
        _state.update { TestsUiState(page = TestsPage.Take(a.id), position = firstEmpty) }
    }

    /** A new attempt at [test]. */
    private suspend fun begin(test: TestSet, source: Lang, langs: List<Lang>) {
        val now = System.currentTimeMillis()
        val a = TestAttempt(
            id = now, testId = test.id, title = test.title, source = source, langs = langs,
            // A bundled test is found by its id, unless these are new sentences for it.
            startedAt = now, custom = test.takeIf { it !in c.tests.tests },
        )
        c.tests.save(a)
        _state.update { TestsUiState(page = TestsPage.Take(a.id)) }
    }

    /** A lesson's practice: its unfinished draft, its own sentences the first time, and new ones after that. */
    private fun startLesson(test: TestSet, source: Lang, langs: List<Lang>, lesson: Lesson) {
        if (langs.isEmpty()) return
        viewModelScope.launch {
            c.tests.load()
            val draft = attempts.value.firstOrNull { it.isDraftOf(test, source, langs) }
            val seen = seen(test)
            when {
                draft != null -> resume(draft)
                test.items.all { it.en in seen } -> writeNew(TestsPage.Writing(test, source, langs, lesson))
                else -> begin(test, source, langs)
            }
        }
    }

    /** Every sentence you've had in [test] so far, oldest first. */
    private fun seen(test: TestSet): List<String> = attempts.value
        .filter { it.testId == test.id && it.title == test.title }.sortedBy { it.startedAt }
        .flatMap { testFor(it)?.items.orEmpty() }.map { it.en }.distinct()

    /** Has Gemini write new sentences for the test, then starts it. */
    private fun writeNew(w: TestsPage.Writing) {
        writeJob?.cancel()
        _state.update { TestsUiState(page = w) }
        writeJob = viewModelScope.launch {
            val s = c.settings.settings.first()
            val result = when {
                s.geminiKey.isBlank() -> Result.failure(GeminiClient.GeminiException("New sentences are written by Gemini: add your API key in Settings."))
                !c.online.isOnline() -> Result.failure(GeminiClient.GeminiException("You're offline. Connect to get new sentences."))
                else -> runCatching { TestGenerator.again(c.gemini, s.geminiKey, s.geminiModel, w.test, w.lesson, seen(w.test), w.langs) }
            }
            // Left the page meanwhile: don't pull you into a test.
            if (_state.value.page != w) return@launch
            result.onSuccess { begin(it, w.source, w.langs) }.onFailure { e ->
                _state.update { it.copy(writeError = (e as? GeminiClient.GeminiException)?.message ?: "Couldn't write new sentences. Try again.") }
            }
        }
    }

    fun retryNew() { (_state.value.page as? TestsPage.Writing)?.let { writeNew(it) } }

    /** Takes the test with the sentences it had, when new ones can't be written. */
    fun useSameSentences() {
        val w = _state.value.page as? TestsPage.Writing ?: return
        writeJob?.cancel()
        viewModelScope.launch { begin(w.test, w.source, w.langs) }
    }

    /** The lesson a practice test was made from (its full version if there is one), or null for other tests. */
    private fun lessonOf(test: TestSet, langs: List<Lang>): Lesson? {
        fun fits(l: Lesson) = l.title == test.focus && (l.lang == null || l.lang in langs)
        return lessons.full.value.values.firstOrNull { fits(it) }
            ?: attempts.value.firstNotNullOfOrNull { a -> a.review?.lessons?.firstOrNull { fits(it) } }
    }

    /** A follow-up test from a lesson's practice sentences, in the same languages as [from]. */
    fun practise(lesson: Lesson, from: TestAttempt) {
        val base = testFor(from) ?: return
        if (lesson.practice.isEmpty()) return
        val langs = lesson.lang?.takeIf { it in from.langs }?.let { listOf(it) } ?: from.langs
        startLesson(TestBank.fromLesson(lesson, base), Lang.EN, langs, lesson)
    }

    /** [practise] for a lesson shown on the Grammar page, which knows only the attempt's id. */
    fun practiseFrom(lesson: Lesson, attemptId: Long) {
        if (attemptId < 0) return practiseBookLesson(lesson)
        c.tests.get(attemptId)?.let { practise(lesson, it) }
    }

    /** A lesson made from a book passage (Books › Break down): its practice sentences, into the book's language. */
    private fun practiseBookLesson(lesson: Lesson) {
        if (lesson.practice.isEmpty()) return
        viewModelScope.launch {
            val s = c.settings.settings.first()
            val base = app.diacritica.tests.TestSet(
                id = "book", title = lesson.title,
                level = app.diacritica.rehearse.Difficulty.band(s.rehearseLevel).cefrLabel.take(2),
                hsk = app.diacritica.rehearse.Difficulty.band(s.rehearseZhLevel).hsk,
                focus = "mixed", description = lesson.shownWhy, items = emptyList(),
            )
            // A Roadmap lesson's practice gets its own test id, so a good score can tick the lesson (see submit).
            val roadmapId = c.roadmap.lessonForKey(app.diacritica.grammar.LessonWriter.key(lesson))
            val test = TestBank.fromLesson(lesson, base).let { t -> roadmapId?.let { t.copy(id = app.diacritica.grammar.RoadmapProgress.testId(it)) } ?: t }
            startLesson(test, Lang.EN, listOfNotNull(lesson.lang ?: s.activeLanguages.firstOrNull { it != Lang.EN }), lesson)
        }
    }

    fun open(a: TestAttempt) {
        _state.update {
            when (a.status) {
                AttemptStatus.DRAFT -> TestsUiState(page = TestsPage.Take(a.id))
                else -> TestsUiState(page = TestsPage.Result(a.id))
            }
        }
    }

    fun backToList() {
        saveJob?.cancel()
        writeJob?.cancel()
        viewModelScope.launch { c.tests.persist() }
        _state.update { TestsUiState() }
    }

    fun goTo(i: Int) = _state.update { it.copy(position = i.coerceAtLeast(0)) }

    fun setAnswer(id: Long, item: Int, lang: Lang, text: String) {
        // Memory first, so the field never lags; the file is written once typing pauses.
        c.tests.edit(id) { it.withAnswer(item, lang, text) } ?: return
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(600)
            c.tests.persist()
        }
    }

    override fun onCleared() {
        // Not in viewModelScope: it is being cancelled.
        kotlinx.coroutines.runBlocking { c.tests.persist() }
    }

    fun delete(id: Long) {
        viewModelScope.launch { c.deleteTestAttempt(id) }
        _state.update { TestsUiState() }
    }

    fun clearMessage() = _state.update { it.copy(message = null) }

    /** Sends the attempt to Gemini. Without a key or internet it stays saved as "waiting for review". */
    fun submit(id: Long) {
        saveJob?.cancel()
        val a0 = c.tests.get(id) ?: return
        val test = testFor(a0) ?: return
        _state.update { it.copy(page = TestsPage.Result(id), reviewing = true, message = null) }
        viewModelScope.launch {
            val pending = a0.copy(status = AttemptStatus.PENDING, submittedAt = a0.submittedAt ?: System.currentTimeMillis(), error = null)
            c.tests.save(pending)
            val s = c.settings.settings.first()
            if (s.geminiKey.isBlank()) {
                c.tests.save(pending.copy(error = "Reviews are written by Gemini. Add your Gemini API key in Settings, then send it again; your answers are saved."))
                _state.update { it.copy(reviewing = false) }
                return@launch
            }
            if (!c.online.isOnline()) {
                c.tests.save(pending.copy(error = "You're offline. Your answers are saved; send them for review when you're connected."))
                _state.update { it.copy(reviewing = false) }
                return@launch
            }
            val result = runCatching { TestReviewer.review(c.gemini, s.geminiKey, s.geminiModel, test, pending) }
            result.onSuccess { review ->
                c.tests.save(pending.copy(status = AttemptStatus.REVIEWED, review = review, error = null))
                // Over 70% on a Roadmap lesson's practice marks the lesson learned.
                c.roadmap.recordTest(test.id, review.score)
            }.onFailure { e ->
                val msg = (e as? GeminiClient.GeminiException)?.message ?: "The review failed (${e.message ?: e.javaClass.simpleName}). Try again."
                c.tests.save(pending.copy(error = msg))
            }
            _state.update { it.copy(reviewing = false) }
        }
    }

    /** Takes the test again in the same languages, with new sentences on the same point. */
    fun retake(a: TestAttempt) {
        val test = testFor(a) ?: return
        writeNew(TestsPage.Writing(test, a.source, a.langs, lessonOf(test, a.langs)))
    }

    fun speak(lang: Lang, text: String) {
        viewModelScope.launch { c.speaker.speak(text, lang, c.settings.settings.first().speechRate) }
    }
}
