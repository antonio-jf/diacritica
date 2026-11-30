package app.diacritica.roleplay

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.diacritica.data.Lang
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
import app.diacritica.voice.VoiceListener
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Role-play: act out a scene with Gemini, by voice or typing, then get feedback on what you said. */
@Composable
fun RolePlayScreen(vm: RolePlayViewModel, onBack: () -> Unit, onOpenSettings: () -> Unit) {
    val st by vm.state.collectAsStateWithLifecycle()
    BackHandler(enabled = st.phase != RolePhase.SETUP) { if (st.phase == RolePhase.TALKING) vm.finish() else vm.backToSetup() }
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PolyIconButton(
                PolyIcons.Back, "Back", { if (st.phase == RolePhase.SETUP) onBack() else vm.backToSetup() },
                tint = Diacritica.colors.ink, modifier = Modifier.padding(start = 4.dp, top = 10.dp),
            )
            ScreenHeader(if (st.phase == RolePhase.SETUP) "Role-play" else st.scenario.title, Modifier.weight(1f)) {
                if (st.phase == RolePhase.TALKING) Text(
                    "Finish", style = bodyStyle(Diacritica.colors.accent),
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(role = Role.Button) { vm.finish() }.padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
        }
        when (st.phase) {
            RolePhase.SETUP -> Setup(st, vm, onOpenSettings)
            RolePhase.TALKING -> Talk(st, vm)
            RolePhase.FEEDBACK -> FeedbackView(st, vm)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Setup(st: RoleUi, vm: RolePlayViewModel, onOpenSettings: () -> Unit) {
    val c = Diacritica.colors
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Diacritica.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Act out an everyday scene with Gemini playing the other person. Speak or type your lines; they answer in character. When you finish, you get your mistakes corrected and useful phrases.", style = captionStyle())
        if (!st.hasKey) {
            Text("Role-play uses Gemini with your own free API key.", style = bodyStyle(c.warning))
            PolyButton("Add a key in Settings", onOpenSettings, primary = false)
        }
        Gap(4.dp); SectionLabel("Language")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            st.langs.forEach { l -> PolyChip(l.short, st.lang == l, { vm.setLang(l) }) }
        }
        Gap(4.dp); SectionLabel("Scene")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            RolePlay.scenarios.forEach { s -> PolyChip(s.title, st.scenarioId == s.id, { vm.setScenario(s.id) }) }
            PolyChip("Your own…", st.scenarioId == RolePlay.CUSTOM, { vm.setScenario(RolePlay.CUSTOM) })
        }
        if (st.scenarioId == RolePlay.CUSTOM) {
            InputBox(st.custom, vm::setCustom, null, "Describe the scene and who they are (e.g. a pharmacy; they're the pharmacist)", Modifier.fillMaxWidth())
        } else {
            val s = st.scenario
            Text("You're ${s.you}; they're ${s.them}.", style = captionStyle())
        }
        Gap(4.dp)
        PolyChip("Read their lines aloud", st.speak, { vm.setSpeak(!st.speak) })
        Gap(8.dp)
        PolyButton("Start", vm::start, Modifier.fillMaxWidth(), enabled = st.hasKey && (st.scenarioId != RolePlay.CUSTOM || st.custom.isNotBlank()))
        Gap(16.dp)
    }
}

@Composable
private fun Talk(st: RoleUi, vm: RolePlayViewModel) {
    val c = Diacritica.colors
    val context = LocalContext.current
    val listener = remember { VoiceListener(context) }
    val scope = rememberCoroutineScope()
    var listening by remember { mutableStateOf(false) }
    var listenJob by remember { mutableStateOf<Job?>(null) }
    var micNote by remember { mutableStateOf<String?>(null) }
    var showHelp by remember(st.lines.size) { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { listener.stop() } }

    fun listen() {
        vm.stopSpeaking()
        listening = true; micNote = null
        val before = st.input
        listenJob = scope.launch {
            val heard = listener.listen(st.lang, preferOffline = false, onPartial = { vm.setInput(listOf(before, it).filter { s -> s.isNotBlank() }.joinToString(" ")) }, silenceMs = 2_000L)
            listening = false
            val best = heard.best
            if (best != null) vm.setInput(listOf(before, best).filter { it.isNotBlank() }.joinToString(" ")) else micNote = heard.error
        }
    }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) listen() else micNote = "Diacritica needs the microphone to hear you. You can type instead." }

    val list = rememberLazyListState()
    val count = st.lines.size + (if (st.busy || st.error != null || st.ended) 1 else 0)
    LaunchedEffect(count) { if (count > 0) list.animateScrollToItem(count - 1) }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), state = list,
            contentPadding = PaddingValues(horizontal = Diacritica.spacing.screen, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(st.lines) { _, line -> if (line.mine) MyLine(line) else TheirLine(line, st.lang, onPlay = { vm.play(line) }) }
            when {
                st.busy -> item { Text("…", style = headwordStyle().copy(color = c.inkMuted)) }
                st.error != null -> item {
                    Column {
                        Text(st.error, style = captionStyle(c.error))
                        Text("Try again", style = captionStyle(c.accent), modifier = Modifier.clickable { vm.retry() }.padding(vertical = 8.dp))
                    }
                }
                st.ended -> item {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("The scene has come to an end.", style = bodyStyle())
                        PolyButton("See my feedback", vm::finish)
                    }
                }
            }
        }
        // Help: something you could say next, from Gemini's last line.
        val last = st.lines.lastOrNull()?.takeIf { !it.mine && it.suggestion.isNotBlank() }
        Column(Modifier.fillMaxWidth().background(c.ground).padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (last != null && !st.busy) {
                if (showHelp) Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface).clickable { vm.setInput(last.suggestion); showHelp = false }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(last.suggestion, style = TextStyle(fontFamily = Diacritica.fonts.reading, fontSize = 16.sp, color = c.ink))
                        Text(last.suggestionTranslation, style = captionStyle())
                    }
                    Text("Use", style = captionStyle(c.accent), modifier = Modifier.padding(start = 8.dp))
                }
                else Text("Not sure what to say?", style = captionStyle(c.accent), modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { showHelp = true }.padding(vertical = 4.dp, horizontal = 2.dp))
            }
            micNote?.let { Text(it, style = captionStyle(c.error)) }
            Row(verticalAlignment = Alignment.Bottom) {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(if (listening) c.accent else c.accentSoft)
                        .clickable(role = Role.Button) {
                            if (listening) { listener.stop(); listenJob?.cancel(); listening = false }
                            else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) listen()
                            else askMic.launch(Manifest.permission.RECORD_AUDIO)
                        },
                    contentAlignment = Alignment.Center,
                ) { Icon(PolyIcons.Mic, contentDescription = if (listening) "Stop listening" else "Speak", tint = if (listening) c.onAccent else c.onAccentSoft) }
                InputBox(st.input, vm::setInput, st.lang, if (listening) "Listening…" else "Say or type your line", Modifier.weight(1f).padding(horizontal = 8.dp))
                PolyIconButton(PolyIcons.Send, "Send", { vm.send() }, tint = if (st.input.isNotBlank() && !st.busy) c.accent else c.inkMuted.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
private fun TheirLine(line: Line, lang: Lang, onPlay: () -> Unit) {
    val c = Diacritica.colors
    var translated by rememberSaveable { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f, fill = false).widthIn(max = 330.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(line.text, style = TextStyle(fontFamily = Diacritica.fonts.reading, fontSize = 18.sp, lineHeight = 25.sp, color = c.ink))
            if (lang == Lang.ZH && line.pinyin.isNotBlank()) Text(line.pinyin, style = captionStyle(c.inkMuted))
            if (translated) Text(line.translation, style = captionStyle(c.inkMuted))
            else if (line.translation.isNotBlank()) Text("Translate", style = captionStyle(c.accent), modifier = Modifier.clickable { translated = true }.padding(vertical = 4.dp))
        }
        PolyIconButton(PolyIcons.Speaker, "Play again", onPlay, tint = c.inkMuted)
    }
}

@Composable
private fun MyLine(line: Line) {
    val c = Diacritica.colors
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Text(
            line.text, style = bodyStyle(c.onAccentSoft, 16.sp),
            modifier = Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)).background(c.accentSoft).padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun FeedbackView(st: RoleUi, vm: RolePlayViewModel) {
    val c = Diacritica.colors
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Diacritica.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val f = st.feedback
        when {
            st.feedbackBusy -> Text("Reading through your conversation…", style = captionStyle(c.accent))
            f == null -> {
                Text(st.error ?: "Couldn't get feedback.", style = captionStyle(c.error))
                PolyButton("Try again", vm::retryFeedback, primary = false)
            }
            else -> {
                Text(f.summary, style = bodyStyle(size = 16.sp))
                if (f.corrections.isNotEmpty()) {
                    Gap(4.dp); SectionLabel("Corrections")
                    f.corrections.forEach { k ->
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface).padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(k.said, style = bodyStyle(c.error).copy(textDecoration = TextDecoration.LineThrough))
                            Text(k.better, style = TextStyle(fontFamily = Diacritica.fonts.reading, fontSize = 17.sp, color = c.success))
                            if (k.why.isNotBlank()) Text(k.why, style = captionStyle())
                            SaveLink(k.better in st.saved) { vm.saveCorrection(k) }
                        }
                    }
                } else Text("No mistakes to correct. Nicely done!", style = bodyStyle(c.success))
                if (f.phrases.isNotEmpty()) {
                    Gap(4.dp); SectionLabel("Useful phrases")
                    f.phrases.forEach { p ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface).padding(start = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(p.text, style = TextStyle(fontFamily = Diacritica.fonts.reading, fontSize = 16.sp, color = c.ink))
                                Text(p.translation, style = captionStyle())
                            }
                            PolyIconButton(PolyIcons.Speaker, "Listen", { vm.play(Line(false, p.text)) }, tint = c.inkMuted)
                            SaveLink(p.text in st.saved) { vm.savePhrase(p) }
                        }
                    }
                }
            }
        }
        Gap(6.dp)
        if (!st.feedbackBusy) {
            PolyButton("Play this scene again", vm::start, Modifier.fillMaxWidth())
            PolyButton("Choose another scene", vm::backToSetup, Modifier.fillMaxWidth(), primary = false)
        }
        Gap(16.dp)
    }
}

@Composable
private fun SaveLink(saved: Boolean, onSave: () -> Unit) {
    val c = Diacritica.colors
    if (saved) Text("In Review", style = captionStyle(c.success), modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
    else Text("+ Review", style = captionStyle(c.accent), modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(role = Role.Button, onClick = onSave).padding(horizontal = 8.dp, vertical = 6.dp))
}

@Composable
private fun InputBox(value: String, onChange: (String) -> Unit, lang: Lang?, hint: String, modifier: Modifier) {
    val c = Diacritica.colors
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier.clip(shape).background(c.surface)
            .border(BorderStroke(if (Diacritica.tokens.heavyRules) 2.dp else 1.dp, if (Diacritica.tokens.heavyRules) c.rule else c.line), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        if (value.isEmpty()) Text(hint, style = bodyStyle(c.inkMuted, 16.sp), maxLines = 2)
        BasicTextField(
            value = value, onValueChange = onChange, maxLines = 5,
            textStyle = TextStyle(fontFamily = Diacritica.fonts.body, fontSize = 16.sp, lineHeight = 22.sp, color = c.ink),
            cursorBrush = SolidColor(c.accent), keyboardOptions = keyboardFor(lang),
            modifier = Modifier.fillMaxWidth().heightIn(min = 22.dp).semantics { contentDescription = hint },
        )
    }
}
