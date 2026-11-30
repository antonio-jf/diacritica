package app.diacritica.roleplay

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.diacritica.AppContainer
import app.diacritica.data.Lang
import app.diacritica.rehearse.Difficulty
import app.diacritica.rehearse.GeminiClient
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RolePhase { SETUP, TALKING, FEEDBACK }

data class RoleUi(
    val phase: RolePhase = RolePhase.SETUP,
    val langs: List<Lang> = emptyList(),
    val lang: Lang = Lang.FR,
    val scenarioId: String = RolePlay.scenarios.first().id,
    /** Your own scene, when [scenarioId] is [RolePlay.CUSTOM]. */
    val custom: String = "",
    /** Gemini's lines are read aloud. */
    val speak: Boolean = true,
    val lines: List<Line> = emptyList(),
    val input: String = "",
    val busy: Boolean = false,
    val ended: Boolean = false,
    val error: String? = null,
    val feedback: Feedback? = null,
    val feedbackBusy: Boolean = false,
    /** Corrections and phrases already sent to Review (by their text). */
    val saved: Set<String> = emptySet(),
    val hasKey: Boolean = true,
) {
    val scenario: Scenario get() = RolePlay.scenarios.firstOrNull { it.id == scenarioId }
        ?: Scenario(RolePlay.CUSTOM, "Your scene", custom.ifBlank { "an everyday conversation" }, "yourself", "the other person in this scene")
}

/** Role-play: a spoken or typed conversation with Gemini in a scene, then feedback on your mistakes. */
class RolePlayViewModel(private val c: AppContainer) : ViewModel() {
    private val prefs = c.drafts
    private val _state = MutableStateFlow(RoleUi())
    val state: StateFlow<RoleUi> = _state.asStateFlow()
    private var job: Job? = null

    init {
        viewModelScope.launch {
            val s = c.settings.settings.first()
            val langs = s.activeLanguages.filter { it != Lang.EN }.ifEmpty { s.activeLanguages }
            val saved = prefs.getString(K_LANG, null)?.let { Lang.fromCode(it) }?.takeIf { it in langs }
            _state.update {
                it.copy(
                    langs = langs, lang = saved ?: langs.firstOrNull { l -> l != Lang.ES } ?: langs.first(),
                    scenarioId = prefs.getString(K_SCENE, null) ?: it.scenarioId,
                    custom = prefs.getString(K_CUSTOM, "").orEmpty(),
                    speak = prefs.getBoolean(K_SPEAK, true), hasKey = s.geminiKey.isNotBlank(),
                )
            }
        }
    }

    fun setLang(l: Lang) { prefs.edit().putString(K_LANG, l.code).apply(); _state.update { it.copy(lang = l) } }
    fun setScenario(id: String) { prefs.edit().putString(K_SCENE, id).apply(); _state.update { it.copy(scenarioId = id) } }
    fun setCustom(t: String) { prefs.edit().putString(K_CUSTOM, t).apply(); _state.update { it.copy(custom = t) } }
    fun setSpeak(on: Boolean) { prefs.edit().putBoolean(K_SPEAK, on).apply(); _state.update { it.copy(speak = on) }; if (!on) c.speaker.stop() }
    fun setInput(t: String) = _state.update { it.copy(input = t) }

    fun start() {
        _state.update { it.copy(phase = RolePhase.TALKING, lines = emptyList(), input = "", ended = false, error = null, feedback = null, saved = emptySet()) }
        reply()
    }

    fun send() {
        val st = _state.value
        val text = st.input.trim()
        if (text.isEmpty() || st.busy) return
        _state.update { it.copy(lines = it.lines + Line(mine = true, text = text), input = "", error = null) }
        reply()
    }

    /** Asks for Gemini's line again (after an error). */
    fun retry() { if (!_state.value.busy) reply() }

    fun play(line: Line) {
        viewModelScope.launch { c.speaker.speak(line.text, _state.value.lang, c.settings.settings.first().speechRate) }
    }

    fun stopSpeaking() = c.speaker.stop()

    private fun reply() {
        job?.cancel()
        job = viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            try {
                val s = c.settings.settings.first()
                if (s.geminiKey.isBlank()) throw GeminiClient.GeminiException("Role-play needs your Gemini API key: add it in Settings.")
                val st = _state.value
                val raw = c.gemini.chat(s.geminiKey, s.geminiModel, RolePlay.system(st.lang, st.scenario, level(st.lang, s.rehearseLevel, s.rehearseZhLevel)), RolePlay.turns(st.lines), RolePlay.replySchema())
                val (line, done) = RolePlay.parseReply(raw) ?: throw GeminiClient.GeminiException("Gemini's answer didn't come through. Try again.")
                _state.update { it.copy(lines = it.lines + line, busy = false, ended = done) }
                if (_state.value.speak) c.speaker.speak(line.text, st.lang, s.speechRate)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = (e as? GeminiClient.GeminiException)?.message ?: if (e is java.io.IOException) "No connection. Role-play needs internet." else "Something went wrong."
                _state.update { it.copy(busy = false, error = msg) }
            }
        }
    }

    /** Ends the scene and asks for feedback on what you said. */
    fun finish() {
        val st = _state.value
        job?.cancel(); c.speaker.stop()
        if (st.lines.none { it.mine }) { _state.update { it.copy(phase = RolePhase.SETUP, busy = false) }; return }
        _state.update { it.copy(phase = RolePhase.FEEDBACK, feedbackBusy = true, busy = false, error = null) }
        job = viewModelScope.launch {
            try {
                val s = c.settings.settings.first()
                val o = c.gemini.generateJson(
                    s.geminiKey, s.geminiModel, RolePlay.feedbackPrompt(st.lang, st.scenario, st.lines), RolePlay.feedbackSchema(),
                    "You are a precise, encouraging language teacher.",
                )
                _state.update { it.copy(feedback = RolePlay.parseFeedback(o), feedbackBusy = false) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = (e as? GeminiClient.GeminiException)?.message ?: if (e is java.io.IOException) "No connection." else "Couldn't get feedback."
                _state.update { it.copy(feedbackBusy = false, error = msg) }
            }
        }
    }

    fun retryFeedback() { _state.update { it.copy(phase = RolePhase.TALKING) }; finish() }

    /** Saves a correction (your version → the better one) or a phrase (English → phrase) as a Review card. */
    fun saveCorrection(k: Correction) = saveCard("Say it better: “${k.said}”", k.better)
    fun savePhrase(p: Phrase) = saveCard(p.translation.ifBlank { p.text }, p.text)

    private fun saveCard(prompt: String, answer: String) {
        if (answer in _state.value.saved) return
        _state.update { it.copy(saved = it.saved + answer) }
        viewModelScope.launch { runCatching { c.review.addSentenceCard(_state.value.lang, prompt, answer) } }
    }

    fun backToSetup() { job?.cancel(); c.speaker.stop(); _state.update { it.copy(phase = RolePhase.SETUP, busy = false) } }

    override fun onCleared() { c.speaker.stop() }

    private fun level(l: Lang, eu: Int, zh: Int): String =
        if (l == Lang.ZH) "HSK ${Difficulty.band(zh).hsk}" else "CEFR " + Difficulty.band(eu).cefrLabel

    private companion object {
        const val K_LANG = "roleplay_lang"
        const val K_SCENE = "roleplay_scene"
        const val K_CUSTOM = "roleplay_custom"
        const val K_SPEAK = "roleplay_speak"
    }
}
