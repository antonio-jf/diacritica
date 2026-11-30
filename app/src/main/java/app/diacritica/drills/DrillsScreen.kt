package app.diacritica.drills

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.diacritica.DiacriticaApp
import app.diacritica.data.Lang
import app.diacritica.rehearse.Difficulty
import app.diacritica.rehearse.Verdict
import app.diacritica.rehearse.WordDiff
import app.diacritica.ui.components.Gap
import app.diacritica.ui.components.PolyButton
import app.diacritica.ui.components.PolyChip
import app.diacritica.ui.components.PolyIconButton
import app.diacritica.ui.components.PolyIcons
import app.diacritica.ui.components.ScreenHeader
import app.diacritica.ui.components.SectionLabel
import app.diacritica.ui.components.Text
import app.diacritica.ui.components.bodyStyle
import app.diacritica.ui.components.captionStyle
import app.diacritica.ui.components.headwordStyle
import app.diacritica.ui.components.keyboardFor
import app.diacritica.ui.theme.Diacritica
import kotlinx.coroutines.launch

/** Drills: Dictation (hear a sentence, type it) and Verb forms (conjugation), checked offline. */
@Composable
fun DrillsScreen(vm: DrillsViewModel, onBack: () -> Unit) {
    val st by vm.state.collectAsStateWithLifecycle()
    val inSession = st.phase == DrillPhase.QUESTION || st.phase == DrillPhase.ANSWERED || st.phase == DrillPhase.LOADING
    androidx.activity.compose.BackHandler(enabled = st.phase != DrillPhase.SETUP) { if (inSession) vm.finish() else vm.backToSetup() }
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PolyIconButton(
                PolyIcons.Back, "Back",
                { when { inSession -> vm.finish(); st.phase == DrillPhase.DONE -> vm.backToSetup(); else -> onBack() } },
                tint = Diacritica.colors.ink, modifier = Modifier.padding(start = 4.dp, top = 10.dp),
            )
            ScreenHeader(if (st.phase == DrillPhase.SETUP) "Drills" else st.mode.label, Modifier.weight(1f))
        }
        when (st.phase) {
            DrillPhase.SETUP -> Setup(st, vm)
            DrillPhase.LOADING -> Text("Getting ready…", style = captionStyle(Diacritica.colors.accent), modifier = Modifier.padding(horizontal = Diacritica.spacing.screen))
            DrillPhase.DONE -> Summary(st, vm)
            else -> when (st.mode) {
                DrillMode.DICTATION -> DictationRound(st, vm)
                DrillMode.FORMS -> FormRound(st, vm)
            }
        }
    }
}

// ----------------------------------------------------------------------------------------------- setup

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Setup(st: DrillsUi, vm: DrillsViewModel) {
    val c = Diacritica.colors
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Diacritica.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DrillMode.entries.forEach { m -> PolyChip(m.label, st.mode == m, { vm.setMode(m) }) }
        }
        when (st.mode) {
            DrillMode.DICTATION -> {
                Text("You hear a sentence and type it. Play it again or slowly as often as you like. Checked on the phone: spelling, accents, and tones if you type pinyin.", style = captionStyle())
                Gap(4.dp); SectionLabel("Language")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    st.active.forEach { l -> PolyChip(l.short, st.dLang == l, { vm.setDictationLang(l) }) }
                }
                Gap(4.dp); SectionLabel("Difficulty")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PolyIconButton(PolyIcons.Minus, "Easier", { vm.setDictationLevel(st.dLevel - 1) }, tint = c.accent)
                    Text("${st.dLevel}", style = bodyStyle(size = 18.sp), modifier = Modifier.padding(horizontal = 8.dp))
                    PolyIconButton(PolyIcons.Plus, "Harder", { vm.setDictationLevel(st.dLevel + 1) }, tint = c.accent)
                    Text(Difficulty.band(st.dLevel).description, style = captionStyle(), modifier = Modifier.padding(start = 8.dp))
                }
                if (!st.sentencesReady) Text("The sentence bank isn't installed: add the Sentences pack in Settings › Data packs.", style = captionStyle(c.warning))
            }
            DrillMode.FORMS -> {
                val langs = VerbDrill.langs.filter { it in st.active }
                if (langs.isEmpty()) {
                    Text("Verb forms needs French, German, Italian or Spanish among your languages.", style = bodyStyle(c.inkMuted))
                    return@Column
                }
                Text("Conjugate a verb for a tense and person, like venir · Subjunctive · Present · nous. Typing the pronoun is optional. From the dictionary's tables, checked on the phone.", style = captionStyle())
                Gap(4.dp); SectionLabel("Language")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { langs.forEach { l -> PolyChip(l.short, st.fLang == l, { vm.setFormLang(l) }) } }
                Gap(4.dp); SectionLabel("Verbs")
                if (st.fVerbs.isBlank()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30, 100, 300).forEach { n -> PolyChip("Top $n", st.fTop == n, { vm.setTop(n) }) }
                }
                Field(st.fVerbs, vm::setVerbs, st.fLang, "Or your own verbs, separated by commas", singleLine = false)
                if (st.fAvailable.isNotEmpty()) {
                    Gap(4.dp); SectionLabel("Tenses")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        st.fAvailable.forEach { t -> PolyChip(t, st.fTables.isEmpty() || t in st.fTables, { vm.toggleTable(t) }) }
                    }
                }
                if (!st.verbsReady) Text("Only a few verbs have tables. Install the full dictionary in Settings › Data packs for thousands more.", style = captionStyle(c.warning))
            }
        }
        Gap(4.dp); SectionLabel("Questions")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(5, 10, 20).forEach { n -> PolyChip("$n", st.length == n, { vm.setLength(n) }) } }
        st.message?.let { Text(it, style = captionStyle(c.error)) }
        Gap(8.dp)
        PolyButton("Start", vm::start, Modifier.fillMaxWidth())
        Gap(16.dp)
    }
}

// ------------------------------------------------------------------------------------------- dictation

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DictationRound(st: DrillsUi, vm: DrillsViewModel) {
    val c = Diacritica.colors
    val d = st.dictation ?: return
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var added by remember(d.group.id) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Diacritica.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Sentence ${st.index + 1} of ${st.total} · ${d.lang.englishName}", style = captionStyle())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PolyButton("Play", { vm.play() })
            PolyButton("Slowly", { vm.play(slow = true) }, primary = false)
        }
        if (st.phase == DrillPhase.QUESTION) {
            Field(st.answer, vm::setAnswer, d.lang, if (d.lang == Lang.ZH) "Type what you hear (characters or pinyin)" else "Type what you hear", onDone = vm::check, autoFocus = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PolyButton("Check", vm::check, enabled = st.answer.isNotBlank())
                PolyButton("Show me", vm::skip, primary = false)
            }
        } else st.dResult?.let { r ->
            VerdictLine(r.verdict)
            if (st.answer.isNotBlank() && r.verdict != Verdict.CORRECT) Text(diffText(r.diff), style = bodyStyle(size = 17.sp))
            Text(d.sentence, style = TextStyle(fontFamily = Diacritica.fonts.reading, fontSize = 19.sp, lineHeight = 27.sp, color = c.ink))
            if (r.target != d.sentence) Text(r.target, style = captionStyle(c.inkMuted))
            r.note?.let { Text(it, style = captionStyle()) }
            d.translation?.let { (l, t) -> Text("${l.short}: $t", style = captionStyle(c.inkMuted)) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PolyButton(if (st.index + 1 >= st.total) "See results" else "Next", vm::next)
                app.diacritica.voice.LocalSayIt.current?.let { say -> PolyButton("Say it", { say(d.lang, d.sentence) }, primary = false) }
                d.translation?.let { (_, t) ->
                    if (!added) PolyButton("Add to Review", {
                        added = true
                        scope.launch { (context.applicationContext as DiacriticaApp).container.review.addSentenceCard(d.lang, t, d.sentence) }
                    }, primary = false)
                    else Text("Added to Review", style = captionStyle(c.success))
                }
            }
        }
        Gap(16.dp)
    }
}

/** Your answer against the sentence: missing words in the accent color, wrong or extra ones struck through. */
@Composable
private fun diffText(diff: List<WordDiff.Segment>): AnnotatedString {
    val c = Diacritica.colors
    return buildAnnotatedString {
        diff.forEachIndexed { i, seg ->
            if (i > 0) append(' ')
            when (seg.op) {
                WordDiff.Op.SAME -> withStyle(SpanStyle(color = c.ink)) { append(seg.text) }
                WordDiff.Op.ADDED -> withStyle(SpanStyle(color = c.success, textDecoration = TextDecoration.Underline)) { append(seg.text) }
                WordDiff.Op.REMOVED -> withStyle(SpanStyle(color = c.error, textDecoration = TextDecoration.LineThrough)) { append(seg.text) }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------ verb forms

@Composable
private fun FormRound(st: DrillsUi, vm: DrillsViewModel) {
    val c = Diacritica.colors
    val q = st.form ?: return
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Diacritica.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Form ${st.index + 1} of ${st.total} · ${q.lang.englishName}", style = captionStyle())
        Text(q.verb, style = headwordStyle())
        Text(q.table, style = bodyStyle(c.accent))
        Text(if (q.imperative) "(${q.pronoun})" else q.pronoun + " …", style = bodyStyle(size = 18.sp))
        if (st.phase == DrillPhase.QUESTION) {
            androidx.compose.runtime.key(st.index) {
                Field(st.answer, vm::setAnswer, q.lang, "The form", onDone = vm::check, autoFocus = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PolyButton("Check", vm::check, enabled = st.answer.isNotBlank())
                PolyButton("Show me", vm::skip, primary = false)
            }
        } else {
            val v = st.fVerdict
            VerdictLine(
                when (v) { FormVerdict.RIGHT -> Verdict.CORRECT; FormVerdict.ACCENTS -> Verdict.ACCEPTABLE; else -> Verdict.INCORRECT },
                acceptable = "Check the accents",
            )
            if (v != FormVerdict.RIGHT && st.answer.isNotBlank()) {
                Text(st.answer, style = bodyStyle(c.error, 17.sp).copy(textDecoration = TextDecoration.LineThrough))
            }
            Text(
                (if (q.imperative) "" else q.pronoun.substringBefore(" /") + " ") + q.answers.joinToString(" / "),
                style = TextStyle(fontFamily = Diacritica.fonts.reading, fontSize = 20.sp, color = c.ink),
            )
            PolyButton(if (st.index + 1 >= st.total) "See results" else "Next", vm::next)
        }
        Gap(16.dp)
    }
}

// --------------------------------------------------------------------------------------------- shared

@Composable
private fun VerdictLine(v: Verdict, acceptable: String = "Almost: check the accents or tones") {
    val c = Diacritica.colors
    val (text, color) = when (v) {
        Verdict.CORRECT -> "Correct" to c.success
        Verdict.ACCEPTABLE -> acceptable to c.warning
        else -> "Not quite" to c.error
    }
    Text(text, style = bodyStyle(color, 18.sp))
}

@Composable
private fun Field(
    value: String, onChange: (String) -> Unit, lang: Lang, hint: String,
    onDone: (() -> Unit)? = null, autoFocus: Boolean = false, singleLine: Boolean = onDone != null,
) {
    val c = Diacritica.colors
    val shape = RoundedCornerShape(12.dp)
    val focus = remember { FocusRequester() }
    if (autoFocus) LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Box(
        Modifier.fillMaxWidth().clip(shape).background(c.surface)
            .border(BorderStroke(if (Diacritica.tokens.heavyRules) 2.dp else 1.dp, if (Diacritica.tokens.heavyRules) c.rule else c.line), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        if (value.isEmpty()) Text(hint, style = bodyStyle(c.inkMuted, 16.sp))
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = singleLine, maxLines = if (singleLine) 1 else 4,
            textStyle = TextStyle(fontFamily = Diacritica.fonts.reading, fontSize = 18.sp, lineHeight = 25.sp, color = c.ink),
            cursorBrush = SolidColor(c.accent),
            keyboardOptions = keyboardFor(
                lang,
                KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = if (onDone != null) ImeAction.Done else ImeAction.Default),
            ),
            keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
            modifier = Modifier.fillMaxWidth().heightIn(min = 25.dp).focusRequester(focus).semantics { contentDescription = hint },
        )
    }
}

@Composable
private fun Summary(st: DrillsUi, vm: DrillsViewModel) {
    val c = Diacritica.colors
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Diacritica.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("${st.right} of ${st.lines.size} right", style = headwordStyle())
        st.lines.forEach { l ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(c.surface).padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (st.mode == DrillMode.FORMS) Text(l.prompt, style = captionStyle())
                Text(l.correct, style = bodyStyle(if (l.right) c.success else c.ink, 16.sp))
                if (!l.right) Text(if (l.answer.isBlank()) "(no answer)" else l.answer, style = captionStyle(c.error).copy(textDecoration = TextDecoration.LineThrough))
            }
        }
        Gap(4.dp)
        if (st.mode == DrillMode.FORMS && st.missed.isNotEmpty()) PolyButton("Practise the ${st.missed.size} I missed", vm::retryMissed, Modifier.fillMaxWidth())
        PolyButton("Another round", vm::start, Modifier.fillMaxWidth(), primary = st.mode != DrillMode.FORMS || st.missed.isEmpty())
        PolyButton("Change settings", vm::backToSetup, Modifier.fillMaxWidth(), primary = false)
        Gap(16.dp)
    }
}
