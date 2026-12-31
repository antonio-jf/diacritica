package app.diacritica.ui.grammar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.diacritica.DiacriticaApp
import app.diacritica.data.Lang
import app.diacritica.grammar.Roadmap
import app.diacritica.grammar.RoadmapLesson
import app.diacritica.grammar.Roadmaps
import app.diacritica.tests.Lesson
import app.diacritica.ui.components.Gap
import app.diacritica.ui.components.LangBadge
import app.diacritica.ui.components.PolyButton
import app.diacritica.ui.components.PolyChip
import app.diacritica.ui.components.PolyIconButton
import app.diacritica.ui.components.PolyIcons
import app.diacritica.ui.components.PolySurface
import app.diacritica.ui.components.ScreenHeader
import app.diacritica.ui.components.SectionLabel
import app.diacritica.ui.components.Text
import app.diacritica.ui.components.bodyStyle
import app.diacritica.ui.components.captionStyle
import app.diacritica.ui.components.headwordStyle
import app.diacritica.ui.components.tonedPinyin
import app.diacritica.ui.theme.Diacritica
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Roadmap: every grammar lesson of a language in order, grouped by level (HSK 1–6 for Mandarin), with what
 * you've learned ticked off and the next lesson one tap away.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoadmapScreen(onBack: (() -> Unit)?, onOpenLesson: (String) -> Unit) {
    val context = LocalContext.current
    val container = remember { (context.applicationContext as DiacriticaApp).container }
    val st by container.roadmap.state.collectAsStateWithLifecycle()
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    val c = Diacritica.colors
    val pad = Diacritica.spacing.screen

    // Roadmaps for your languages first; Mandarin is the only one so far.
    val maps = remember(settings?.activeLanguages) {
        val active = settings?.activeLanguages.orEmpty()
        Roadmaps.all.values.sortedBy { if (it.lang in active) 0 else 1 }
    }
    var langCode by rememberSaveable { mutableStateOf(maps.first().lang.code) }
    val map: Roadmap = maps.firstOrNull { it.lang.code == langCode } ?: maps.first()
    // Open on the level of the next lesson to learn.
    var level by rememberSaveable(map.lang.code) { mutableStateOf(map.next(st.done)?.level ?: map.levels.last()) }
    var confirmLevel by remember { mutableStateOf(false) }
    var chooseWriteAll by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) PolyIconButton(PolyIcons.Back, "Back", onBack, tint = c.ink, modifier = Modifier.padding(start = 4.dp, top = 10.dp))
            ScreenHeader("Roadmap", Modifier.weight(1f))
        }
        Column(Modifier.padding(horizontal = pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Lessons in order: first the writing system and pronunciation, then grammar level by level. Each has a summary and an example offline; the full lesson is written once by Gemini at that level and kept.", style = captionStyle())
            if (maps.size > 1) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    maps.forEach { m -> PolyChip(m.lang.nativeName, m.lang.code == langCode, { langCode = m.lang.code }) }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LangBadge(map.lang, boxed = true); Spacer(Modifier.width(8.dp))
                    Text("${map.lang.nativeName} · ${map.lang.englishName}", style = captionStyle())
                }
            }

            // Overall: where you are and the next lesson.
            val next = map.next(st.done)
            val learned = map.lessons.count { it.id in st.done }
            PolySurface(Modifier.fillMaxWidth(), onClick = next?.let { n -> { onOpenLesson(n.id) } }) {
                Text(
                    if (next == null) "All ${map.lessons.size} lessons learned" else "Next · ${map.levelName(next.level)} · lesson ${map.numberInLevel(next)}",
                    style = captionStyle(c.accent).copy(fontWeight = FontWeight.SemiBold),
                )
                if (next != null) {
                    Gap(4.dp)
                    Text(next.title, style = headwordStyle(20.sp))
                    Text(next.pattern, style = captionStyle(c.accent))
                }
                Gap(10.dp)
                ProgressBar(learned.toFloat() / map.lessons.size)
                Gap(4.dp)
                Text("$learned of ${map.lessons.size} learned", style = captionStyle())
            }

            // Write all full lessons at once (this level or the whole roadmap).
            val batch = st.batch
            when {
                batch != null -> PolySurface(Modifier.fillMaxWidth(), highlighted = batch.running) {
                    val done = batch.written + batch.failed
                    if (batch.running) {
                        Text("Writing lessons for ${batch.label} · ${done + 1} of ${batch.total}", style = captionStyle(c.accent).copy(fontWeight = FontWeight.SemiBold))
                        batch.current?.let { Gap(2.dp); Text(it, style = bodyStyle(size = 15.sp)) }
                        Gap(8.dp)
                        ProgressBar(done.toFloat() / batch.total)
                        Gap(6.dp)
                        Text("One every few seconds. You can keep using the app; leaving it closed for long may stop it.", style = captionStyle())
                        Gap(8.dp)
                        PolyButton("Stop", { container.roadmap.stopBatch() }, primary = false)
                    } else {
                        Text(
                            buildString {
                                append("Wrote ${batch.written} of ${batch.total} lessons for ${batch.label}")
                                if (batch.failed > 0) append(" · ${batch.failed} failed")
                                append(".")
                            },
                            style = bodyStyle(size = 15.sp),
                        )
                        batch.stopped?.let { Gap(4.dp); Text(it, style = captionStyle(if (it == "Stopped.") c.inkMuted else c.error)) }
                        Gap(8.dp)
                        PolyButton("OK", { container.roadmap.dismissBatch() }, primary = false)
                    }
                }
                chooseWriteAll -> PolySurface(Modifier.fillMaxWidth(), highlighted = true) {
                    val levelLeft = container.roadmap.unwritten(map.inLevel(level)).size
                    val allLeft = container.roadmap.unwritten(map.lessons).size
                    Text("Write the full lessons now, so they're ready offline?", style = bodyStyle(size = 15.sp))
                    Gap(4.dp)
                    Text("Gemini writes them one by one, a few seconds apart. Lessons already written are skipped.", style = captionStyle())
                    Gap(8.dp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (levelLeft > 0) PolyButton("${map.levelName(level)} ($levelLeft)", {
                            chooseWriteAll = false
                            container.roadmap.writeAll(map, map.inLevel(level), map.levelName(level))
                        })
                        if (allLeft > levelLeft) PolyButton("Whole roadmap ($allLeft)", {
                            chooseWriteAll = false
                            container.roadmap.writeAll(map, map.lessons, "the whole roadmap")
                        }, primary = levelLeft == 0)
                        PolyButton("Cancel", { chooseWriteAll = false }, primary = false)
                    }
                    if (allLeft == 0) Text("Every lesson of this roadmap is already written.", style = captionStyle())
                }
                else -> {
                    val left = container.roadmap.unwritten(map.lessons).size
                    Text(
                        if (left == 0) "All full lessons written" else "Write all full lessons ($left left)",
                        style = captionStyle(if (left == 0) c.inkMuted else c.accent).copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.clip(RoundedCornerShape(4.dp))
                            .then(if (left > 0) Modifier.clickable(role = Role.Button) { chooseWriteAll = true } else Modifier)
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                    )
                }
            }

            // Levels.
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                map.levels.forEach { lv ->
                    val items = map.inLevel(lv)
                    val n = items.count { it.id in st.done }
                    PolyChip(
                        map.levelName(lv), lv == level, { level = lv },
                        icon = if (n == items.size) PolyIcons.Check else null,
                        count = if (n in 1 until items.size) n else null,
                    )
                }
            }

            val items = map.inLevel(level)
            val n = items.count { it.id in st.done }
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("${map.levelName(level)} · $n of ${items.size}", Modifier.weight(1f))
                Text(
                    if (n == items.size) "Mark all as not learned" else "I know this level",
                    style = captionStyle(c.accent),
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(role = Role.Button) {
                        if (n == items.size) container.roadmap.setLevelDone(items.map { it.id }, false) else confirmLevel = true
                    }.padding(vertical = 6.dp, horizontal = 4.dp),
                )
            }
            if (confirmLevel) {
                PolySurface(Modifier.fillMaxWidth(), highlighted = true) {
                    Text("Mark all ${items.size} lessons of ${map.levelName(level)} as learned?", style = bodyStyle(size = 15.sp))
                    Gap(8.dp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PolyButton("Mark learned", {
                            container.roadmap.setLevelDone(items.map { it.id }, true)
                            confirmLevel = false
                            map.next(st.done + items.map { it.id })?.let { level = it.level }
                        })
                        PolyButton("Cancel", { confirmLevel = false }, primary = false)
                    }
                }
            }
            Column {
                items.forEachIndexed { i, l ->
                    LessonRow(
                        number = i + 1, l = l, done = l.id in st.done, written = l.id in st.written, isNext = l.id == next?.id,
                        onOpen = { onOpenLesson(l.id) },
                        onToggle = { container.roadmap.setDone(l.id, l.id !in st.done) },
                    )
                }
            }
            Text("Ticking a lesson only records that you've learned it; you can open it again any time.", style = captionStyle())
        }
    }
}

@Composable
private fun LessonRow(number: Int, l: RoadmapLesson, done: Boolean, written: Boolean, isNext: Boolean, onOpen: () -> Unit, onToggle: () -> Unit) {
    val c = Diacritica.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if (isNext) c.accentSoft else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(role = Role.Button, onClick = onOpen).padding(vertical = 10.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$number", style = captionStyle(if (isNext) c.onAccentSoft else c.inkMuted), modifier = Modifier.width(26.dp))
        Column(Modifier.weight(1f)) {
            Text(l.title, style = bodyStyle(if (done) c.inkMuted else if (isNext) c.onAccentSoft else c.ink, 16.sp).copy(fontWeight = if (isNext) FontWeight.SemiBold else FontWeight.Normal))
            Text(
                l.pattern + if (written) "  · full lesson kept" else "",
                style = captionStyle(if (isNext) c.onAccentSoft else c.inkMuted), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        // The circle on the right: tap to mark learned.
        Box(
            Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Checkbox, onClick = onToggle)
                .semantics { contentDescription = if (done) "Learned: ${l.title}. Tap to unmark" else "Mark ${l.title} as learned" },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(24.dp).clip(CircleShape)
                    .background(if (done) c.accent else androidx.compose.ui.graphics.Color.Transparent)
                    .border(1.5.dp, if (done) c.accent else c.line, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (done) Icon(PolyIcons.Check, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Composable
internal fun ProgressBar(fraction: Float) {
    val c = Diacritica.colors
    Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.line)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(c.accent))
    }
}

/**
 * One roadmap lesson: the built-in summary and example, the full lesson (written by Gemini the first time),
 * "Learned" and the next lesson.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoadmapLessonScreen(id: String, onBack: () -> Unit, onOpenLesson: (String) -> Unit, onPractise: (Lesson) -> Unit) {
    val context = LocalContext.current
    val container = remember { (context.applicationContext as DiacriticaApp).container }
    val lesson = remember(id) { Roadmaps.lesson(id) }
    val map = remember(id) { lesson?.let { Roadmaps.of(it.lang) } }
    val st by container.roadmap.state.collectAsStateWithLifecycle()
    val full by container.lessons.full.collectAsStateWithLifecycle()
    var showFull by rememberSaveable(id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val c = Diacritica.colors
    LaunchedEffect(Unit) { container.lessons.load() }

    if (lesson == null || map == null) {
        Column(Modifier.fillMaxSize().background(c.ground)) {
            PolyIconButton(PolyIcons.Back, "Back", onBack, tint = c.ink, modifier = Modifier.padding(start = 4.dp, top = 10.dp))
            Text("This lesson isn't available any more.", style = bodyStyle(), modifier = Modifier.padding(Diacritica.spacing.screen))
        }
        return
    }
    val levelName = map.levelName(lesson.level)
    val fullLesson = st.written[id]?.let { full[it] }
    val speak: (Lang, String) -> Unit = { l, text -> scope.launch { container.speaker.speak(text, l, container.settings.settings.first().speechRate) } }

    if (showFull && fullLesson != null) {
        BackHandler { showFull = false }
        FullLessonPage(fullLesson, onBack = { showFull = false }, onSpeak = speak, onPractise = onPractise)
        return
    }

    val done = id in st.done
    val writing = id in st.writing
    val error = st.errors[id]
    val after = map.after(id)
    Column(Modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
            PolyIconButton(PolyIcons.Back, "Back", onBack, tint = c.ink, modifier = Modifier.padding(start = 4.dp))
            Text("$levelName · lesson ${map.numberInLevel(lesson)} of ${map.inLevel(lesson.level).size}", style = captionStyle())
        }
        Column(Modifier.padding(horizontal = Diacritica.spacing.screen), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(lesson.title, style = headwordStyle(26.sp))
            Text(lesson.pattern, style = bodyStyle(c.accent, 17.sp))
            Text(lesson.blurb, style = bodyStyle())

            PolySurface(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel("Example", Modifier.weight(1f))
                    PolyIconButton(PolyIcons.Speaker, "Listen", { speak(lesson.lang, lesson.example) })
                }
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Column {
                        if (lesson.lang == Lang.ZH) {
                            if (lesson.reading.isNotBlank()) Text(tonedPinyin(lesson.reading), style = captionStyle().copy(fontSize = 15.sp))
                            Text(lesson.example, style = headwordStyle(24.sp))
                        } else if (lesson.lang == Lang.RU) {
                            // The reading is the sentence with stress marks: show that instead of the plain text.
                            Text(lesson.reading.ifBlank { lesson.example }, style = headwordStyle(22.sp))
                        } else {
                            // Korean: the sentence, with its romanization under it.
                            Text(lesson.example, style = headwordStyle(22.sp))
                            if (lesson.reading.isNotBlank()) Text(lesson.reading, style = captionStyle().copy(fontSize = 15.sp))
                        }
                        Gap(2.dp)
                        Text(lesson.translation, style = bodyStyle(c.inkMuted, 15.sp))
                    }
                }
            }

            SectionLabel("Full lesson")
            when {
                fullLesson != null -> {
                    Text("How it's formed, each use with examples, common mistakes, and a practice test. Score over ${app.diacritica.grammar.RoadmapProgress.PASS_SCORE}% on the test and the lesson is marked learned.", style = captionStyle())
                    PolyButton("Open full lesson", { showFull = true })
                }
                writing -> Text("Gemini is writing the full lesson at $levelName… You can leave this screen; it keeps going and is kept afterwards.", style = captionStyle())
                else -> {
                    if (error != null) Text(error, style = bodyStyle(c.error, 15.sp))
                    else Text("Written once by Gemini at $levelName (how it's formed, each use with examples, common mistakes, practice), then kept offline.", style = captionStyle())
                    PolyButton(if (error != null) "Try again" else "Write the full lesson", {
                        container.roadmap.write(lesson, levelName); showFull = true
                    })
                }
            }

            Gap(4.dp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!done) {
                    PolyButton("Learned", {
                        container.roadmap.setDone(id, true)
                        after?.let { onOpenLesson(it.id) }
                    })
                } else {
                    PolyChip("Learned", true, { container.roadmap.setDone(id, false) }, icon = PolyIcons.Check)
                }
                if (after != null) PolyButton("Next lesson", { onOpenLesson(after.id) }, primary = false)
            }
            if (!done && after != null) Text("Learned ticks this lesson and opens the next one: ${after.title}.", style = captionStyle())
            if (after == null) Text("This is the last lesson of the roadmap.", style = captionStyle())
        }
    }
}
