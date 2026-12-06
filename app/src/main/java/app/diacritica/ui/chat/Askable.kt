package app.diacritica.ui.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import app.diacritica.DiacriticaApp
import app.diacritica.data.Lang
import app.diacritica.ui.components.PolyButton
import app.diacritica.ui.components.WordLookup
import app.diacritica.ui.components.WordLookupSheet
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import app.diacritica.ui.books.AboveSelection
import app.diacritica.ui.books.CapturingClipboard
import app.diacritica.ui.books.SelectionPill
import app.diacritica.ui.books.ToolbarAction
import app.diacritica.ui.components.PolyIcons

/**
 * Opens the Ask chat with [text] attached as a quote. Provided by the app's root; null where there's no chat
 * (the word sheet over other apps).
 */
val LocalAsk = staticCompositionLocalOf<((text: String, source: String?) -> Unit)?> { null }

/** Opens a word in the Dictionary (from the word sheet's "Dictionary ›"). Provided by the app's root. */
val LocalOpenWord = staticCompositionLocalOf<((Lang, String) -> Unit)?> { null }

/** A selection short enough to look up as a word or expression (longer text goes to Ask). */
internal fun isLookupSized(text: String): Boolean {
    val t = text.trim()
    if (t.isEmpty() || t.length > 40) return false
    val han = t.count { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HAN }
    return if (han > 0) han <= 8 else t.split(Regex("\\s+")).size <= 4
}

private class AskRequest(val rect: Rect, val copy: (() -> Unit)?, val selectAll: (() -> Unit)?)

/** A selection toolbar for read-only text: Ask, Copy and Select all, drawn by the app. */
private class AskToolbar : TextToolbar {
    var request by mutableStateOf<AskRequest?>(null)
        private set

    override val status: TextToolbarStatus get() = if (request != null) TextToolbarStatus.Shown else TextToolbarStatus.Hidden

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?,
    ) {
        request = AskRequest(rect, onCopyRequested, onSelectAllRequested)
    }

    override fun hide() { request = null }
}

/**
 * Makes the text in [content] selectable (long-press, drag the handles), with **Look up** (a word or short
 * expression: the dictionary's word sheet, right here) and **Ask** (the Ask chat with the selection quoted) next
 * to Copy. [source] says where it came from ("Rehearse feedback"…), for Gemini; [lang] is the text's language
 * when known (otherwise it's detected). Only for read-only text: text fields keep the system menu. [content]
 * should be one element (a Column…).
 */
@Composable
fun Askable(source: String?, modifier: Modifier = Modifier, lang: Lang? = null, content: @Composable () -> Unit) {
    val ask = LocalAsk.current
    val openWord = LocalOpenWord.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lookup = remember {
        (context.applicationContext as? DiacriticaApp)?.container?.let { WordLookup(it, scope, source = "Selection") }
    }
    // The word sheet for "Look up", with a way on to Ask when the dictionary isn't enough.
    var lookedUp by remember { mutableStateOf<String?>(null) }
    val realClipboard = LocalClipboardManager.current
    val clipboard = remember(realClipboard) { CapturingClipboard(realClipboard) }
    val realClip = androidx.compose.ui.platform.LocalClipboard.current
    val clip = remember(realClip) { app.diacritica.ui.books.CapturingClip(realClip) }
    val toolbar = remember { AskToolbar() }
    // Bumping this rebuilds the selection container, which drops the selection once an action is done.
    var epoch by remember { mutableIntStateOf(0) }
    // A Box, so the (zero-size) popup doesn't take a slot in the parent's spacing.
    Box(modifier) {
    // Composed only while a word is open (the sheet watches your saved words).
    val openNow = lookup?.word?.collectAsState()?.value != null
    if (openNow) lookup?.let { l ->
        WordLookupSheet(
            l, onOpenDictionary = openWord,
            extraActions = {
                val text = lookedUp
                if (ask != null && text != null) PolyButton("Ask about it", { l.dismiss(); ask(text, source) }, primary = false)
            },
        )
    }
    CompositionLocalProvider(LocalTextToolbar provides toolbar, LocalClipboardManager provides clipboard, androidx.compose.ui.platform.LocalClipboard provides clip) {
        key(epoch) { SelectionContainer { content() } }
    }
    toolbar.request?.let { r ->
        val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
        fun take(action: (String) -> Unit) {
            val copy = r.copy ?: return
            toolbar.hide()
            scope.launch {
                val text = app.diacritica.ui.books.captureSelection(copy, clipboard, clip)?.trim()
                // Only now drop the selection: the copy runs in its scope.
                epoch++
                if (!text.isNullOrEmpty()) action(text)
            }
        }
        val actions = buildList {
            // The selection can't be read before an action is tapped (reading it ends the selection), so Look up
            // is always there: a word or short expression opens the word sheet, longer text goes to Ask.
            if (r.copy != null && lookup != null) {
                add(ToolbarAction(PolyIcons.Search, "Look up") {
                    take { t -> if (isLookupSized(t) || ask == null) { lookedUp = t; lookup.open(t, lang) } else ask(t, source) }
                })
            }
            if (r.copy != null && ask != null) add(ToolbarAction(PolyIcons.Chat, "Ask") { take { ask(it, source) } })
            if (r.copy != null) add(ToolbarAction(PolyIcons.Copy, "Copy") { take { clipboard.setReal(it) } })
            r.selectAll?.let { all -> add(ToolbarAction(PolyIcons.Explain, "Select all") { all() }) }
        }
        if (actions.isNotEmpty()) {
            Popup(popupPositionProvider = AboveSelection(r.rect, gap), properties = PopupProperties(focusable = false)) {
                SelectionPill(actions)
            }
        }
    }
    }
}
