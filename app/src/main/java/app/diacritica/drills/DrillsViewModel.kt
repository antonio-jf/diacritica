package app.diacritica.drills

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.diacritica.AppContainer
import app.diacritica.data.Lang
import app.diacritica.rehearse.Difficulty
import app.diacritica.rehearse.SentenceGroup
import app.diacritica.rehearse.Verdict
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DrillMode(val label: String) { DICTATION("Dictation"), FORMS("Verb forms") }
enum class DrillPhase { SETUP, LOADING, QUESTION, ANSWERED, DONE }

data class DictationItem(
    val group: SentenceGroup,
    val lang: Lang,
    val sentence: String,
    /** Mandarin: the sentence's pinyin, so answers in pinyin can be checked. */
    val pinyin: String?,
    /** The sentence in another of your languages, shown after you answer. */
    val translation: Pair<Lang, String>?,
)

/** One line of the end-of-session summary. */
data class DrillLine(val prompt: String, val answer: String, val correct: String, val right: Boolean)

data class DrillsUi(
    val mode: DrillMode = DrillMode.DICTATION,
    val phase: DrillPhase = DrillPhase.SETUP,
    val active: List<Lang> = emptyList(),
    val length: Int = 10,
    // Dictation setup
    val dLang: Lang = Lang.FR,
    val dLevel: Int = 5,
    val sentencesReady: Boolean = true,
    // Verb forms setup
    val fLang: Lang = Lang.FR,
    /** How many of the most common verbs to draw from. */
    val fTop: Int = 100,
    /** Tables to practise ("Indicative · Present"…); empty = all. */
    val fTables: Set<String> = emptySet(),
    /** Tables the language's verbs have, for the setup chips. */
    val fAvailable: List<String> = emptyList(),
    /** Your own verbs, comma-separated; when set, they're used instead of the most common ones. */
    val fVerbs: String = "",
    val verbsReady: Boolean = true,
    // Session
    val index: Int = 0,
    val total: Int = 0,
    val answer: String = "",
    val dictation: DictationItem? = null,
    val dResult: DictationResult? = null,
    val form: FormQuestion? = null,
    val fVerdict: FormVerdict? = null,
    val right: Int = 0,
    val lines: List<DrillLine> = emptyList(),
    /** Forms you got wrong this session (Practise these again). */
    val missed: List<FormQuestion> = emptyList(),
    val message: String? = null,
)

/** Dictation (hear a sentence, type it) and Verb forms (conjugation drills), both offline. */
class DrillsViewModel(private val c: AppContainer) : ViewModel() {
    private val prefs = c.drafts
    private val _state = MutableStateFlow(DrillsUi())
    val state: StateFlow<DrillsUi> = _state.asStateFlow()
    private var forms: List<FormQuestion> = emptyList()
    private var job: Job? = null

    init {
        viewModelScope.launch {
            val s = c.settings.settings.first()
            val active = s.activeLanguages
            val dLang = prefs.getString(K_DLANG, null)?.let { Lang.fromCode(it) }?.takeIf { it in active }
                ?: active.firstOrNull { it != Lang.EN && it != Lang.ES } ?: active.first()
            val formLangs = VerbDrill.langs.filter { it in active }
            val fLang = prefs.getString(K_FLANG, null)?.let { Lang.fromCode(it) }?.takeIf { it in formLangs }
                ?: formLangs.firstOrNull { it != Lang.ES } ?: formLangs.firstOrNull() ?: Lang.FR
            _state.update {
                it.copy(
                    mode = runCatching { DrillMode.valueOf(prefs.getString(K_MODE, null) ?: "") }.getOrDefault(DrillMode.DICTATION),
                    active = active, dLang = dLang,
                    dLevel = prefs.getInt(K_DLEVEL + dLang.code, if (dLang == Lang.ZH) s.rehearseZhLevel else s.rehearseLevel),
                    fLang = fLang, fTop = prefs.getInt(K_FTOP, 100), fVerbs = prefs.getString(K_FVERBS + fLang.code, "").orEmpty(),
                    length = prefs.getInt(K_LENGTH, 10),
                    sentencesReady = c.sentences.available(),
                )
            }
            loadTables(fLang)
        }
    }

    // ------------------------------------------------------------------------------------------- setup

    fun setMode(m: DrillMode) { prefs.edit().putString(K_MODE, m.name).apply(); _state.update { it.copy(mode = m, message = null) } }
    fun setLength(n: Int) { prefs.edit().putInt(K_LENGTH, n).apply(); _state.update { it.copy(length = n) } }

    fun setDictationLang(l: Lang) {
        viewModelScope.launch {
            val s = c.settings.settings.first()
            prefs.edit().putString(K_DLANG, l.code).apply()
            _state.update { it.copy(dLang = l, dLevel = prefs.getInt(K_DLEVEL + l.code, if (l == Lang.ZH) s.rehearseZhLevel else s.rehearseLevel)) }
        }
    }

    fun setDictationLevel(step: Int) {
        val v = step.coerceIn(Difficulty.MIN, Difficulty.MAX)
        prefs.edit().putInt(K_DLEVEL + _state.value.dLang.code, v).apply()
        _state.update { it.copy(dLevel = v) }
    }

    fun setFormLang(l: Lang) {
        prefs.edit().putString(K_FLANG, l.code).apply()
        _state.update { it.copy(fLang = l, fVerbs = prefs.getString(K_FVERBS + l.code, "").orEmpty()) }
        viewModelScope.launch { loadTables(l) }
    }

    fun setTop(n: Int) { prefs.edit().putInt(K_FTOP, n).apply(); _state.update { it.copy(fTop = n) } }

    fun setVerbs(text: String) {
        prefs.edit().putString(K_FVERBS + _state.value.fLang.code, text).apply()
        _state.update { it.copy(fVerbs = text) }
    }

    fun toggleTable(t: String) {
        val st = _state.value
        val now = (if (st.fTables.isEmpty()) st.fAvailable.toSet() else st.fTables).let { if (t in it) it - t else it + t }
        if (now.isEmpty()) return
        val saved = if (now.size == st.fAvailable.size) emptySet() else now
        prefs.edit().putStringSet(K_FTABLES + st.fLang.code, saved).apply()
        _state.update { it.copy(fTables = saved) }
    }

    /** The tables of the language's most common verb (they're the same for every regular verb). */
    private suspend fun loadTables(l: Lang) {
        val verbs = runCatching { c.dictionary.commonVerbs(l, 5) }.getOrDefault(emptyList())
        val tables = verbs.map { VerbDrill.tables(c.dictionary.verbForms(l, it)) }.maxByOrNull { it.size }.orEmpty()
        val saved = prefs.getStringSet(K_FTABLES + l.code, null)?.filter { it in tables }?.toSet()
        val default = DEFAULT_TABLES.filter { it in tables }.toSet()
        _state.update {
            it.copy(
                fAvailable = tables, verbsReady = verbs.size >= 5,
                fTables = when {
                    !saved.isNullOrEmpty() -> saved
                    default.isNotEmpty() && default.size < tables.size -> default
                    else -> emptySet()
                },
            )
        }
    }

    // ----------------------------------------------------------------------------------------- session

    fun start() {
        job?.cancel()
        val st = _state.value
        _state.update { it.copy(phase = DrillPhase.LOADING, index = 0, right = 0, lines = emptyList(), missed = emptyList(), message = null, answer = "") }
        job = viewModelScope.launch {
            when (st.mode) {
                DrillMode.DICTATION -> { _state.update { it.copy(total = st.length) }; nextDictation() }
                DrillMode.FORMS -> startForms(st, retry = null)
            }
        }
    }

    /** Asks only the forms you missed. */
    fun retryMissed() {
        val missed = _state.value.missed
        if (missed.isEmpty()) return
        job?.cancel()
        _state.update { it.copy(phase = DrillPhase.LOADING, index = 0, right = 0, lines = emptyList(), missed = emptyList(), message = null, answer = "") }
        job = viewModelScope.launch { startForms(_state.value, retry = missed.shuffled()) }
    }

    fun setAnswer(a: String) = _state.update { it.copy(answer = a) }

    fun check() {
        val st = _state.value
        if (st.phase != DrillPhase.QUESTION) return
        viewModelScope.launch {
            val s = c.settings.settings.first()
            when (st.mode) {
                DrillMode.DICTATION -> {
                    val d = st.dictation ?: return@launch
                    val r = Dictation.grade(d.lang, st.answer, d.sentence, d.pinyin, s.strictAccents, s.strictTones)
                    val ok = r.verdict != Verdict.INCORRECT
                    _state.update {
                        it.copy(
                            phase = DrillPhase.ANSWERED, dResult = r, right = it.right + if (ok) 1 else 0,
                            lines = it.lines + DrillLine(d.sentence, st.answer, d.sentence, ok),
                        )
                    }
                }
                DrillMode.FORMS -> {
                    val q = st.form ?: return@launch
                    val v = VerbDrill.check(q, st.answer, s.strictAccents)
                    val ok = v != FormVerdict.WRONG
                    _state.update {
                        it.copy(
                            phase = DrillPhase.ANSWERED, fVerdict = v, right = it.right + if (v == FormVerdict.RIGHT) 1 else 0,
                            lines = it.lines + DrillLine("${q.verb} · ${q.table} · ${q.pronoun}", st.answer, q.answers.joinToString(" / "), v == FormVerdict.RIGHT),
                            missed = if (ok && v == FormVerdict.RIGHT) it.missed else it.missed + q,
                        )
                    }
                }
            }
        }
    }

    /** Skips the question: it counts as missed. */
    fun skip() {
        val st = _state.value
        if (st.phase != DrillPhase.QUESTION) return
        _state.update { it.copy(answer = "") }
        check()
    }

    fun next() {
        val st = _state.value
        if (st.index + 1 >= st.total) { _state.update { it.copy(phase = DrillPhase.DONE) }; return }
        _state.update { it.copy(index = it.index + 1, answer = "", dResult = null, fVerdict = null) }
        job = viewModelScope.launch {
            when (st.mode) {
                DrillMode.DICTATION -> nextDictation()
                DrillMode.FORMS -> _state.update { it.copy(phase = DrillPhase.QUESTION, form = forms[it.index]) }
            }
        }
    }

    fun finish() { job?.cancel(); c.speaker.stop(); _state.update { it.copy(phase = if (it.lines.isEmpty()) DrillPhase.SETUP else DrillPhase.DONE) } }
    fun backToSetup() { job?.cancel(); c.speaker.stop(); _state.update { it.copy(phase = DrillPhase.SETUP, message = null) } }

    // --------------------------------------------------------------------------------------- dictation

    fun play(slow: Boolean = false) {
        val d = _state.value.dictation ?: return
        viewModelScope.launch {
            val rate = c.settings.settings.first().speechRate
            c.speaker.speak(d.sentence, d.lang, rate, slow, id = "dictation-${d.group.id}")
        }
    }

    private suspend fun nextDictation() {
        val st = _state.value
        val g = runCatching { c.sentences.nextIn(Difficulty.band(st.dLevel), st.dLang) }.getOrNull()
        val text = g?.texts?.get(st.dLang)?.firstOrNull()
        if (g == null || text == null) {
            _state.update { it.copy(phase = DrillPhase.SETUP, message = "No sentences in ${st.dLang.englishName} at this level. Try another level, or install the Sentences pack in Settings › Data packs.") }
            return
        }
        val pinyin = if (st.dLang == Lang.ZH) runCatching { c.dictionary.pinyinOf(text) }.getOrNull() else null
        val other = (listOf(Lang.EN, Lang.ES) + st.active).distinct().firstOrNull { it != st.dLang && g.texts[it]?.isNotEmpty() == true }
        val item = DictationItem(g, st.dLang, text, pinyin, other?.let { it to g.texts.getValue(it).first() })
        _state.update { it.copy(phase = DrillPhase.QUESTION, dictation = item, dResult = null) }
        play()
    }

    // ------------------------------------------------------------------------------------- verb forms

    private suspend fun startForms(st: DrillsUi, retry: List<FormQuestion>?) {
        val qs = retry ?: run {
            val own = st.fVerbs.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val verbs = own.ifEmpty { runCatching { c.dictionary.commonVerbs(st.fLang, st.fTop) }.getOrDefault(emptyList()) }
            // Load a sample of verbs (enough to vary the questions without reading hundreds of tables).
            val sample = verbs.shuffled().take((st.length * 2).coerceAtMost(40))
            val pool = sample.associateWith { v -> VerbDrill.questions(st.fLang, v, c.dictionary.verbForms(st.fLang, v), st.fTables) }
            val missing = own.filter { pool[it].isNullOrEmpty() }
            if (missing.isNotEmpty() && own.isNotEmpty()) _state.update { it.copy(message = "No tables for: " + missing.joinToString() + ".") }
            VerbDrill.pick(pool, st.length)
        }
        if (qs.isEmpty()) {
            _state.update {
                it.copy(
                    phase = DrillPhase.SETUP,
                    message = it.message ?: "No conjugation tables found. The full dictionary (Settings › Data packs) has them for thousands of verbs.",
                )
            }
            return
        }
        forms = qs
        _state.update { it.copy(phase = DrillPhase.QUESTION, total = qs.size, index = 0, form = qs.first(), fVerdict = null) }
    }

    private companion object {
        const val K_MODE = "drills_mode"
        const val K_LENGTH = "drills_length"
        const val K_DLANG = "drills_dictation_lang"
        const val K_DLEVEL = "drills_dictation_level_"
        const val K_FLANG = "drills_forms_lang"
        const val K_FTOP = "drills_forms_top"
        const val K_FVERBS = "drills_forms_verbs_"
        const val K_FTABLES = "drills_forms_tables_"
        /** Tables picked by default: the everyday ones. */
        val DEFAULT_TABLES = listOf(
            "Indicative · Present", "Indicative · Imperfect", "Indicative · Preterite", "Indicative · Past",
            "Indicative · Future", "Subjunctive · Present", "Subjunctive I · Present", "Subjunctive II · Preterite", "Conditional",
            "Conditional · Present",
        )
    }
}
