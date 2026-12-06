package app.diacritica.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.diacritica.DiacriticaApp
import app.diacritica.chat.ChatMessage
import app.diacritica.chat.Made
import app.diacritica.chat.Quote
import app.diacritica.data.Lang
import app.diacritica.settings.AppSettings
import app.diacritica.ui.components.Gap
import app.diacritica.ui.components.InlineMarkdown
import app.diacritica.ui.components.PolyButton
import app.diacritica.ui.components.PolyIconButton
import app.diacritica.ui.components.PolyIcons
import app.diacritica.ui.components.ScreenHeader
import app.diacritica.ui.components.Text
import app.diacritica.ui.components.bodyStyle
import app.diacritica.ui.components.captionStyle
import app.diacritica.ui.theme.Diacritica
import kotlinx.coroutines.launch

/**
 * Ask: a chat with Gemini about grammar, words and phrases. Text selected anywhere in the app (or in another
 * app, with "Ask Diacritica") arrives here as a quote above the input, ready for your question.
 */
@Composable
fun ChatScreen(
    settings: AppSettings, onBack: (() -> Unit)?, onOpenSettings: () -> Unit,
    /** Opens a full lesson made from an answer (by its key). */
    onOpenLesson: (String) -> Unit = {},
    /** Starts a test made from an answer (by its id), translating into [Lang] when known. */
    onOpenTest: (String, Lang?) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val chat = remember { (context.applicationContext as DiacriticaApp).container.chat }
    val st by chat.state.collectAsStateWithLifecycle()
    val c = Diacritica.colors
    val pad = Diacritica.spacing.screen
    var input by rememberSaveable { mutableStateOf("") }
    val list = rememberLazyListState()
    val noKey = settings.geminiKey.isBlank()
    var showHistory by rememberSaveable { mutableStateOf(false) }
    if (showHistory) {
        androidx.activity.compose.BackHandler { showHistory = false }
        HistoryView(
            past = st.past, onClose = { showHistory = false },
            onOpen = { id -> chat.open(id); input = ""; showHistory = false },
            onDelete = chat::delete,
        )
        return
    }

    // Keep the newest message (or "Thinking…") in view.
    val itemCount = (if (noKey) 1 else 0) + (if (st.messages.isEmpty()) 1 else 0) + st.messages.size +
        (if (st.busy) 1 else 0) + (if (st.error != null) 1 else 0)
    LaunchedEffect(itemCount) { if (itemCount > 0) list.animateScrollToItem(itemCount - 1) }

    // Speak your question: in any of your languages (plus English and Spanish), chosen next to the mic.
    val prefs = remember { (context.applicationContext as DiacriticaApp).container.drafts }
    val micLangs = remember(settings.activeLanguages) { (listOf(Lang.EN, Lang.ES) + settings.activeLanguages).distinct() }
    var micLang by remember { mutableStateOf(prefs.getString("ask_mic_lang", null)?.let { Lang.fromCode(it) }?.takeIf { it in micLangs } ?: Lang.EN) }
    val listener = remember { app.diacritica.voice.VoiceListener(context) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var listening by remember { mutableStateOf(false) }
    var listenJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var micNote by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { listener.stop() } }
    fun listen() {
        listening = true; micNote = null
        val before = input
        fun joined(heard: String) = listOf(before, heard).filter { it.isNotBlank() }.joinToString(" ")
        listenJob = scope.launch {
            val heard = listener.listen(micLang, preferOffline = false, onPartial = { input = joined(it) }, silenceMs = 2_000L)
            listening = false
            heard.best?.let { input = joined(it) } ?: run { input = before; micNote = heard.error }
        }
    }
    val askMic = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) listen() else micNote = "Diacritica needs the microphone to hear your question. You can type instead."
    }
    val onMic = {
        if (listening) { listener.stop(); listenJob?.cancel(); listening = false }
        else if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) listen()
        else askMic.launch(android.Manifest.permission.RECORD_AUDIO)
    }

    // In a short window (split screen with the keyboard open) the header goes, so the box you type in stays visible.
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
    val compact = maxHeight < 320.dp
    Column(Modifier.fillMaxSize()) {
        if (!compact) Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) PolyIconButton(PolyIcons.Back, "Back", onBack, tint = c.ink, modifier = Modifier.padding(start = 4.dp, top = 10.dp))
            ScreenHeader("Ask", Modifier.weight(1f)) {
                if (st.past.isNotEmpty()) PolyIconButton(PolyIcons.History, "Earlier chats", { showHistory = true }, tint = c.inkMuted)
                if (st.messages.isNotEmpty() || st.pendingQuote != null) {
                    PolyIconButton(PolyIcons.NewChat, "New chat", { chat.newChat(); input = "" }, tint = c.inkMuted)
                }
            }
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), state = list,
            contentPadding = PaddingValues(horizontal = pad, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (noKey) item(key = "key") { KeyNotice(onOpenSettings) }
            if (st.messages.isEmpty()) item(key = "intro") {
                Intro(settings.activeLanguages) { q -> input = q }
            }
            items(st.messages, key = { it.id }) { m ->
                if (m.fromUser) UserBubble(m)
                else ModelAnswer(
                    m, making = st.making[m.id], error = st.makeErrors[m.id], canMake = !noKey,
                    onMake = { kind -> chat.make(m.id, kind) },
                    onSaveExample = { i -> chat.saveExample(m.id, i) },
                    onOpen = { made ->
                        when (made.kind) {
                            Made.Kind.LESSON -> onOpenLesson(made.ref)
                            Made.Kind.TEST -> onOpenTest(made.ref, made.lang)
                        }
                    },
                )
            }
            if (st.busy) item(key = "busy") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Thinking…", style = captionStyle(c.accent), modifier = Modifier.weight(1f))
                    androidx.compose.material3.TextButton(onClick = chat::stop) { Text("Stop", style = captionStyle(c.inkMuted)) }
                }
            }
            st.error?.let { err ->
                item(key = "error") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(err, style = captionStyle(c.error))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            if (st.messages.lastOrNull()?.fromUser == true) {
                                LinkText("Try again") { chat.retry() }
                                LinkText("Edit question") { chat.takeBackLast()?.let { input = it.text } }
                            }
                        }
                    }
                }
            }
        }
        Composer(
            value = input, onChange = { input = it },
            quote = st.pendingQuote, onClearQuote = chat::clearQuote,
            canSend = !st.busy && !noKey && (input.isNotBlank() || st.pendingQuote != null),
            onSend = { if (listening) { listener.stop(); listenJob?.cancel(); listening = false }; chat.send(input); input = "" },
            compact = compact,
            mic = MicState(micLang, micLangs, listening, micNote),
            onMic = onMic,
            onMicLang = { l -> micLang = l; prefs.edit().putString("ask_mic_lang", l.code).apply() },
        )
    }
    }
}

@Composable
private fun KeyNotice(onOpenSettings: () -> Unit) {
    val c = Diacritica.colors
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Ask uses Gemini with your own free API key, like Rehearse and Tests.", style = bodyStyle(size = 15.sp))
        PolyButton("Add a key in Settings", onOpenSettings, primary = false)
    }
}

/** What Ask is for, with a few questions to start from (tapping one puts it in the box). */
@Composable
private fun Intro(langs: List<Lang>, onPick: (String) -> Unit) {
    val c = Diacritica.colors
    val ideas = buildList {
        if (Lang.FR in langs) add("Passé composé or imparfait: how do I choose?")
        if (Lang.DE in langs) add("When does German use the dative?")
        if (Lang.IT in langs) add("When do I need the congiuntivo in Italian?")
        if (Lang.ZH in langs) add("What's the difference between 了 and 过?")
        if (Lang.ES in langs && size < 3) add("¿Cuándo se usa «por» y cuándo «para»?")
        add("Is this sentence correct? ")
    }.take(5)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            InlineMarkdown.render(
                "Ask anything about grammar, words or phrases in your languages. To ask about a sentence, select it " +
                    "(in Books, Rehearse, Tests, lessons or Translate) and tap **Ask**, or tap Ask in the Reader's sentence bar. " +
                    "In other apps, select text and pick *Ask Diacritica*.",
                c.ink,
            ),
            style = bodyStyle(c.inkMuted, 15.sp),
        )
        Gap(2.dp)
        ideas.forEach { q ->
            Text(
                q.trim(), style = bodyStyle(c.accent, 15.sp),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .border(1.dp, c.line, RoundedCornerShape(10.dp)).clickable { onPick(q) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun UserBubble(m: ChatMessage) {
    val c = Diacritica.colors
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Column(
            Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)).background(c.accentSoft)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            m.quote?.let { QuoteBlock(it, c.onAccentSoft) }
            if (m.text.isNotBlank()) Text(m.text, style = bodyStyle(c.onAccentSoft, 16.sp))
            else if (m.quote != null) Text("Explain this", style = captionStyle(c.onAccentSoft.copy(alpha = 0.75f)))
        }
    }
}

@Composable
private fun ModelAnswer(
    m: ChatMessage, making: Made.Kind?, error: String?, canMake: Boolean,
    onMake: (Made.Kind) -> Unit, onOpen: (Made) -> Unit, onSaveExample: (Int) -> Unit = {},
) {
    val c = Diacritica.colors
    val clipboard = LocalClipboardManager.current
    Column {
        // Select part of an answer and tap Ask to follow up on exactly that.
        Askable(source = "from your earlier answer") {
            Text(InlineMarkdown.render(m.text, c.ink), style = bodyStyle(size = 16.sp))
        }
        if (m.examples.isNotEmpty()) Examples(m.examples, onSaveExample)
        // Lessons and tests already made from this answer.
        m.made.forEach { made ->
            Row(
                Modifier.padding(top = 6.dp).clip(RoundedCornerShape(10.dp)).background(c.surface).clickable { onOpen(made) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val what = if (made.kind == Made.Kind.LESSON) "Lesson" else "Test"
                Text("$what: ", style = captionStyle(c.inkMuted))
                Text(made.title, style = captionStyle(c.ink), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Text(if (made.kind == Made.Kind.LESSON) "  Open ›" else "  Start ›", style = captionStyle(c.accent))
            }
        }
        Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            PolyIconButton(PolyIcons.Copy, "Copy answer", { clipboard.setText(AnnotatedString(InlineMarkdown.render(m.text).text)) }, tint = c.inkMuted)
            when {
                making != null -> Text(
                    if (making == Made.Kind.LESSON) "Writing a lesson…" else "Writing a test…",
                    style = captionStyle(c.accent), modifier = Modifier.padding(start = 8.dp),
                )
                canMake && (m.teachable || m.made.isNotEmpty()) -> {
                    MakeLink("Make a lesson") { onMake(Made.Kind.LESSON) }
                    MakeLink("Make a test") { onMake(Made.Kind.TEST) }
                }
            }
        }
        error?.let { Text(it, style = captionStyle(c.error)) }
    }
}

@Composable
private fun MakeLink(text: String, onClick: () -> Unit) {
    Text(
        text, style = captionStyle(Diacritica.colors.accent),
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
    )
}

/** A quoted passage: a bar on the left, where it's from, and the text (cut after a few lines). */
@Composable
private fun QuoteBlock(q: Quote, color: androidx.compose.ui.graphics.Color, maxLines: Int = 6) {
    Row(Modifier.height(IntrinsicSize.Min)) {
        Box(Modifier.width(3.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(color.copy(alpha = 0.5f)))
        Column(Modifier.padding(start = 8.dp)) {
            q.source?.let { Text(it, style = captionStyle(color.copy(alpha = 0.75f)), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            Text(
                q.text, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Diacritica.fonts.reading, fontSize = 15.sp, lineHeight = 21.sp, color = color),
            )
        }
    }
}

private class MicState(val lang: Lang, val langs: List<Lang>, val listening: Boolean, val note: String?)

@Composable
private fun Composer(
    value: String, onChange: (String) -> Unit,
    quote: Quote?, onClearQuote: () -> Unit,
    canSend: Boolean, onSend: () -> Unit,
    compact: Boolean = false,
    mic: MicState? = null, onMic: () -> Unit = {}, onMicLang: (Lang) -> Unit = {},
) {
    val c = Diacritica.colors
    val shape = RoundedCornerShape(Diacritica.shapes.field.coerceAtMost(18.dp))
    Column(Modifier.fillMaxWidth().background(c.ground).padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        quote?.let { q ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface).padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) { QuoteBlock(q, c.ink, maxLines = if (compact) 1 else 3) }
                PolyIconButton(PolyIcons.Close, "Remove quote", onClearQuote, tint = c.inkMuted)
            }
        }
        mic?.note?.let { Text(it, style = captionStyle(c.error)) }
        Row(verticalAlignment = Alignment.Bottom) {
            // The box, with the mic (and the language you speak in) inside it, at the end, like a messaging app.
            Row(
                Modifier.weight(1f).clip(shape).background(c.surface)
                    .border(BorderStroke(if (Diacritica.tokens.heavyRules) 2.dp else 1.dp, if (Diacritica.tokens.heavyRules) c.rule else c.line), shape)
                    .padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Box(Modifier.weight(1f).padding(vertical = 12.dp)) {
                    if (value.isEmpty()) {
                        Text(when {
                            mic?.listening == true -> "Listening (${mic.lang.englishName})…"
                            quote != null -> "Ask about this (or just send to have it explained)"
                            else -> "Ask about grammar, a word, a phrase…"
                        }, style = bodyStyle(if (mic?.listening == true) c.accent else c.inkMuted, 16.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    BasicTextField(
                        value = value, onValueChange = onChange, maxLines = 6,
                        textStyle = TextStyle(fontFamily = Diacritica.fonts.body, fontSize = 16.sp, lineHeight = 22.sp, color = c.ink),
                        cursorBrush = SolidColor(c.accent),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 22.dp).semantics { contentDescription = "Your question" },
                    )
                }
                if (mic != null) InlineMic(mic, onMic, onMicLang)
            }
            PolyIconButton(PolyIcons.Send, "Send", { if (canSend) onSend() }, tint = if (canSend) c.accent else c.inkMuted.copy(alpha = 0.5f))
        }
    }
}

@Composable
private fun LinkText(text: String, onClick: () -> Unit) {
    Text(
        text, style = captionStyle(Diacritica.colors.accent),
        modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
    )
}

/** Earlier conversations (newest first): tap one to continue it, the bin to delete it. */
@Composable
private fun HistoryView(
    past: List<app.diacritica.chat.ChatThread>,
    onClose: () -> Unit, onOpen: (Long) -> Unit, onDelete: (Long) -> Unit,
) {
    val c = Diacritica.colors
    val pad = Diacritica.spacing.screen
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PolyIconButton(PolyIcons.Back, "Back to the chat", onClose, tint = c.ink, modifier = Modifier.padding(start = 4.dp, top = 10.dp))
            ScreenHeader("Earlier chats", Modifier.weight(1f))
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = pad, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (past.isEmpty()) item { Text("No earlier chats yet. New chat keeps the current one here.", style = bodyStyle(c.inkMuted, 15.sp)) }
            else item {
                Text(
                    "Your last ${app.diacritica.chat.ChatLogic.MAX_HISTORY} chats. Opening one keeps the current chat here.",
                    style = captionStyle(c.inkMuted),
                )
            }
            items(past, key = { it.id }) { t ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface)
                        .clickable { onOpen(t.id) }.padding(start = 14.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(t.title, style = bodyStyle(size = 16.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val answers = t.messages.count { !it.fromUser }
                        Text(
                            android.text.format.DateUtils.getRelativeTimeSpanString(
                                t.updatedAt, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS,
                            ).toString() + " · " + (if (answers == 1) "1 answer" else "$answers answers"),
                            style = captionStyle(c.inkMuted),
                        )
                    }
                    PolyIconButton(PolyIcons.Trash, "Delete chat", { onDelete(t.id) }, tint = c.inkMuted)
                }
            }
        }
    }
}

/** The answer's example sentences, folded; each can go to Review (the English as the prompt). */
@Composable
private fun Examples(examples: List<app.diacritica.chat.Example>, onSave: (Int) -> Unit) {
    val c = Diacritica.colors
    var open by rememberSaveable { mutableStateOf(false) }
    val saved = examples.count { it.saved }
    Column(Modifier.padding(top = 6.dp)) {
        Text(
            (if (open) "▾ " else "▸ ") + "Examples (${examples.size})" + if (saved > 0) " · $saved in Review" else " · save to Review",
            style = captionStyle(c.accent),
            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { open = !open }.padding(vertical = 8.dp),
        )
        if (open) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            examples.forEachIndexed { i, e ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(c.surface).padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(e.text, style = TextStyle(fontFamily = Diacritica.fonts.reading, fontSize = 16.sp, lineHeight = 22.sp, color = c.ink))
                        Text("${e.lang.short} · ${e.translation}", style = captionStyle(c.inkMuted))
                    }
                    if (e.saved) Text("In Review", style = captionStyle(c.success), modifier = Modifier.padding(horizontal = 8.dp))
                    else Text(
                        "+ Review", style = captionStyle(c.accent),
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { onSave(i) }.padding(horizontal = 8.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

/**
 * Inside the question box: the language you'll speak in (tap to change) and the mic. What you say is typed
 * into the box, so you can fix it before sending.
 */
@Composable
private fun InlineMic(mic: MicState, onMic: () -> Unit, onLang: (Lang) -> Unit) {
    val c = Diacritica.colors
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            Text(
                mic.lang.short, style = captionStyle(c.inkMuted),
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClickLabel = "Language you speak") { menu = true }
                    .semantics { contentDescription = "Speaking ${mic.lang.englishName}. Change" }.padding(horizontal = 6.dp, vertical = 10.dp),
            )
            androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                Text("I'll speak in", style = captionStyle(), modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                mic.langs.forEach { l ->
                    app.diacritica.ui.components.ChoiceMenuItem(l.englishName, selected = l == mic.lang, onClick = { menu = false; onLang(l) })
                }
            }
        }
        Box(
            Modifier.size(36.dp).clip(androidx.compose.foundation.shape.CircleShape).background(if (mic.listening) c.accent else androidx.compose.ui.graphics.Color.Transparent)
                .clickable(onClickLabel = if (mic.listening) "Stop listening" else "Speak your question", onClick = onMic)
                .semantics { contentDescription = if (mic.listening) "Stop listening" else "Speak your question in ${mic.lang.englishName}" },
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Icon(PolyIcons.Mic, contentDescription = null, tint = if (mic.listening) c.onAccent else c.accent, modifier = Modifier.size(22.dp))
        }
    }
}
