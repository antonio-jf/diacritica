package app.diacritica.ui.library

import androidx.compose.foundation.background
import app.diacritica.ui.components.SwipeToDelete
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import app.diacritica.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import app.diacritica.ui.components.EmptyHint
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.diacritica.data.Lang
import app.diacritica.ui.DictionaryViewModel
import app.diacritica.ui.components.Hairline
import app.diacritica.ui.components.PolyChip
import app.diacritica.ui.components.PolyIconButton
import app.diacritica.ui.components.PolyIcons
import app.diacritica.ui.components.ScreenHeader
import app.diacritica.ui.components.SectionLabel
import app.diacritica.ui.components.bodyStyle
import app.diacritica.ui.components.captionStyle
import app.diacritica.ui.components.headwordStyle
import app.diacritica.ui.theme.Diacritica
import java.text.DateFormat
import java.util.Date

/** Saved words and search history. Decks, Anki/CSV export and the story shelf come in later versions. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    vm: DictionaryViewModel, onOpenArchive: () -> Unit, onOpenStory: (Long) -> Unit = {}, onOpen: (String, Lang?) -> Unit,
) {
    // Tapping a saved word or a past search shows its meaning in the word sheet, over the list,
    // instead of leaving Library; "Open in Dictionary" in the sheet still goes to the full entry.
    val application = androidx.compose.ui.platform.LocalContext.current.applicationContext as app.diacritica.DiacriticaApp
    val sheetScope = androidx.compose.runtime.rememberCoroutineScope()
    val lookup = androidx.compose.runtime.remember { app.diacritica.ui.components.WordLookup(application.container, sheetScope, source = "Library") }
    app.diacritica.ui.components.WordLookupSheet(lookup, onOpenDictionary = { l, w -> onOpen(w, l) })
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val allSaved by vm.saved.collectAsStateWithLifecycle()
    // Search and filters for the saved list (language, source, date, sort); the sheet holds the filters.
    var query by rememberSaveable { mutableStateOf("") }
    var langFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var sourceFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var timeFilter by rememberSaveable { mutableStateOf(SavedWhen.ANY) }
    var sort by rememberSaveable { mutableStateOf(SavedSort.NEWEST) }
    val filter = SavedFilter(query, langFilter, sourceFilter, timeFilter, sort)
    val setFilter: (SavedFilter) -> Unit = { f -> query = f.query; langFilter = f.lang; sourceFilter = f.source; timeFilter = f.time; sort = f.sort }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val filtered = filter.apply(allSaved)
    // Themes (Food, Travel…) sorted by Gemini; a chip row filters by one.
    val themes by vm.wordThemes.collectAsStateWithLifecycle()
    val theming by vm.theming.collectAsStateWithLifecycle()
    val writing by vm.storyWriting.collectAsStateWithLifecycle()
    val storyReady by vm.storyReady.collectAsStateWithLifecycle()
    val savedMessage by vm.savedMessage.collectAsStateWithLifecycle()
    var themeFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val themeOf: (app.diacritica.data.user.SavedWord) -> String? = { themes["${it.lang}:${it.word}"] }
    val saved = themeFilter?.let { t -> filtered.filter { themeOf(it) == t } } ?: filtered
    // Words saved since the last sort get a theme too (quietly; only once themes are in use).
    val unthemed = allSaved.count { themeOf(it) == null }
    androidx.compose.runtime.LaunchedEffect(tab, unthemed, themes.isNotEmpty()) {
        if (tab == 0 && themes.isNotEmpty() && unthemed > 0) vm.sortThemes(quiet = true)
    }
    androidx.compose.runtime.LaunchedEffect(storyReady) { storyReady?.let { vm.storyOpened(); onOpenStory(it) } }
    if (showFilters) SavedFilterSheet(allSaved, filter, setFilter, onDismiss = { showFilters = false })
    // Day and month in the phone's own order and words ("20 Nov", "11月20日", "20. Nov.").
    val shortDate = java.util.Locale.getDefault().let { loc ->
        java.text.SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(loc, "dMMM"), loc)
    }
    val history by vm.history.collectAsStateWithLifecycle()
    val fmt = DateFormat.getDateInstance(DateFormat.MEDIUM)

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            ScreenHeader("Library") {
                if (tab == 1 && history.isNotEmpty()) PolyIconButton(PolyIcons.Trash, "Clear history", vm::clearHistory, tint = Diacritica.colors.inkMuted)
            }
            androidx.compose.foundation.layout.FlowRow(Modifier.padding(horizontal = Diacritica.spacing.screen, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PolyChip("Saved (${allSaved.size})", tab == 0, { tab = 0 })
                PolyChip("History", tab == 1, { tab = 1 })
                PolyChip("Rehearse archive", false, onOpenArchive)
            }
        }
        if (tab == 0) {
            val sources = allSaved.map { sourceLabel(it.deck) }.distinct()
            if (allSaved.isNotEmpty()) item {
                Column(Modifier.padding(horizontal = Diacritica.spacing.screen, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SavedSearchBar(filter, onQuery = { query = it }, onOpenFilters = { showFilters = true })
                    SavedTools(
                        shown = saved.size, themesInUse = themes.isNotEmpty(), theming = theming, writing = writing, message = savedMessage,
                        onStory = { vm.makeStory(saved, themeFilter) }, onSortThemes = { vm.sortThemes() }, onDismissMessage = vm::clearSavedMessage,
                    )
                    if (themes.isNotEmpty()) {
                        val counts = filtered.mapNotNull(themeOf).groupingBy { it }.eachCount()
                            .entries.sortedWith(compareBy<Map.Entry<String, Int>> { it.key == "Other" }.thenByDescending { it.value })
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PolyChip("All themes", themeFilter == null, { themeFilter = null })
                            counts.forEach { (t, n) -> PolyChip(t, themeFilter == t, { themeFilter = if (themeFilter == t) null else t }, count = n) }
                            if (theming) Text("Sorting new words…", style = captionStyle())
                        }
                    }
                    // What's narrowing the list, in one quiet line, with a way to clear it.
                    val active = listOfNotNull(
                        langFilter?.let { Lang.fromCode(it)?.short ?: it }, themeFilter, sourceFilter,
                        timeFilter.takeIf { it != SavedWhen.ANY }?.label, sort.takeIf { it != SavedSort.NEWEST }?.label,
                    )
                    if (active.isNotEmpty() || query.isNotBlank() || themeFilter != null) Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${saved.size} of ${allSaved.size}" + if (active.isNotEmpty()) " · " + active.joinToString(" · ") else "",
                            style = captionStyle(), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "Clear", style = captionStyle(Diacritica.colors.accent),
                            modifier = Modifier.clickable(role = Role.Button) { setFilter(SavedFilter()); themeFilter = null }.padding(horizontal = 6.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            if (allSaved.isEmpty()) item {
                EmptyHint(
                    "No saved words yet",
                    "Tap ☆ on a word in the Dictionary, Reader, Books or Vocabulary. Saved words become Review cards and feed Rehearse › My words.",
                )
            } else if (saved.isEmpty()) item {
                Text(
                    if (query.isNotBlank()) "No saved words match “${query.trim()}”" + (if (filter.activeCount > 0) " with these filters." else ".")
                    else "No saved words match these filters.",
                    style = captionStyle(), modifier = Modifier.padding(20.dp),
                )
            }
            items(saved, key = { "s-${it.lang}:${it.word}" }) { w ->
                val lang = Lang.fromCode(w.lang)
                SwipeToDelete(onDelete = { vm.removeSaved(w) }) {
                Column(Modifier.background(Diacritica.colors.ground).padding(horizontal = 20.dp)) {
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Button) { lookup.open(w.word, lang) }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SectionLabel(lang?.short ?: w.lang)
                        Column(Modifier.weight(1f)) {
                            Text(w.word, style = headwordStyle())
                            val src = sourceLabel(w.deck)
                            Text(
                                listOfNotNull(src.takeIf { sources.size > 1 }, shortDate.format(Date(w.at)), w.note).joinToString(" · "),
                                style = captionStyle(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        PolyIconButton(PolyIcons.Close, "Remove ${w.word}", { vm.removeSaved(w) }, tint = Diacritica.colors.inkMuted)
                    }
                    Hairline()
                }
                }
            }
        } else {
            if (history.isEmpty()) item { EmptyHint("No searches yet", "Words you look up in the Dictionary, Reader and Books are listed here.") }
            items(history, key = { "h-${it.id}" }) { h ->
                val lang = Lang.fromCode(h.lang)
                SwipeToDelete(onDelete = { vm.deleteHistory(h) }) {
                Column(Modifier.background(Diacritica.colors.ground).padding(horizontal = 20.dp)) {
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Button) { lookup.open(h.query, lang) }.padding(vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SectionLabel(lang?.short ?: h.lang)
                        Text(h.query, style = bodyStyle(), modifier = Modifier.weight(1f))
                        Text(fmt.format(Date(h.at)), style = captionStyle())
                    }
                    Hairline()
                }
                }
            }
        }
    }
}

/** Where a saved word came from (stored in its deck); words saved before this existed show as "Earlier". */
internal fun sourceLabel(deck: String): String = if (deck == "Saved" || deck.isBlank()) "Earlier" else deck

/**
 * Things to do with the saved words: write a Reader story that uses them, and sort them into themes.
 * The story takes up to 20 of the words [shown], so a language or theme filter chooses what it's about.
 */
@Composable
private fun SavedTools(
    shown: Int, themesInUse: Boolean, theming: Boolean, writing: Boolean, message: String?,
    onStory: () -> Unit, onSortThemes: () -> Unit, onDismissMessage: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            app.diacritica.ui.components.PolyButton(
                if (writing) "Writing a story…" else "Make a story", onStory,
                modifier = Modifier.weight(1f), primary = false, enabled = !writing && shown > 0,
            )
            if (!themesInUse) app.diacritica.ui.components.PolyButton(
                if (theming) "Sorting…" else "Sort into themes", onSortThemes,
                modifier = Modifier.weight(1f), primary = false, enabled = !theming,
            )
        }
        Text(
            when {
                writing -> "Gemini is writing a short story with your words. It opens in the Reader when it's ready."
                else -> "A Reader story with up to 20 of the ${if (shown == 1) "word" else "$shown words"} shown. Filter by language or theme to choose."
            },
            style = captionStyle(),
        )
        message?.let {
            Text(
                it, style = captionStyle(Diacritica.colors.error),
                modifier = Modifier.clickable(role = Role.Button, onClick = onDismissMessage),
            )
        }
    }
}
