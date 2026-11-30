package app.diacritica.voice

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.diacritica.DiacriticaApp
import app.diacritica.data.Lang
import app.diacritica.data.TextNorm
import app.diacritica.rehearse.WordDiff
import app.diacritica.ui.components.PolyButton
import app.diacritica.ui.components.PolyIcons
import app.diacritica.ui.components.SectionLabel
import app.diacritica.ui.components.Text
import app.diacritica.ui.components.bodyStyle
import app.diacritica.ui.components.captionStyle
import app.diacritica.ui.theme.Diacritica
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Opens "Say it" for a sentence: you say it aloud and see which words the phone understood. Provided by the
 * app's root; null where there's no such sheet.
 */
val LocalSayIt = staticCompositionLocalOf<((Lang, String) -> Unit)?> { null }

private sealed interface SayState {
    data object Idle : SayState
    data object Listening : SayState
    data class Done(val result: SpeakResult) : SayState
    data class Failed(val message: String) : SayState
}

/** Say it: listen to the sentence, say it, and see which words were recognised. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SayItSheet(lang: Lang, sentence: String, onDismiss: () -> Unit) {
    val c = Diacritica.colors
    val context = LocalContext.current
    val container = remember { (context.applicationContext as DiacriticaApp).container }
    val listener = remember { VoiceListener(context) }
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<SayState>(SayState.Idle) }
    var partial by remember { mutableStateOf("") }
    var level by remember { mutableFloatStateOf(0f) }
    var job by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(Unit) { onDispose { listener.stop(); container.speaker.stop() } }

    fun listen() {
        container.speaker.stop()
        job?.cancel()
        partial = ""
        state = SayState.Listening
        job = scope.launch {
            val words = sentence.split(' ').size
            val heard = listener.listen(
                lang, preferOffline = false, onPartial = { partial = it }, onLevel = { level = it },
                silenceMs = if (TextNorm.containsHan(sentence) || words > 3) 2_000L else 1_200L,
            )
            state = SpeakCheck.best(heard.texts, sentence)?.let { SayState.Done(it) }
                ?: SayState.Failed(heard.error ?: "Didn't catch that. Try again, a little closer to the phone.")
        }
    }
    var denied by remember { mutableStateOf(false) }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> denied = !ok; if (ok) listen() }
    fun start() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) listen()
        else askMic.launch(Manifest.permission.RECORD_AUDIO)
    }
    fun play(slow: Boolean) {
        listener.stop(); job?.cancel(); if (state == SayState.Listening) state = SayState.Idle
        scope.launch { container.speaker.speak(sentence, lang, container.settings.settings.first().speechRate, slow) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.ground) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Diacritica.spacing.screen).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionLabel("Say it · ${lang.englishName}")
            val done = state as? SayState.Done
            // The sentence, coloured once you've said it: recognised words in green, missed ones in red.
            Text(
                if (done == null) buildAnnotatedString { append(sentence) } else buildAnnotatedString {
                    val parts = done.result.diff.filter { it.op != WordDiff.Op.REMOVED }
                    val han = TextNorm.containsHan(sentence)
                    parts.forEachIndexed { i, seg ->
                        if (i > 0 && !han) append(' ')
                        if (seg.op == WordDiff.Op.SAME) withStyle(SpanStyle(color = c.success)) { append(seg.text) }
                        else withStyle(SpanStyle(color = c.error, textDecoration = TextDecoration.Underline)) { append(seg.text) }
                    }
                },
                style = TextStyle(fontFamily = Diacritica.fonts.reading, fontSize = 20.sp, lineHeight = 28.sp, color = c.ink),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PolyButton("Listen", { play(false) }, primary = false)
                PolyButton("Slowly", { play(true) }, primary = false)
            }
            // The mic: tap to say the sentence; it pulses with your voice.
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                val listening = state == SayState.Listening
                val pulse by animateFloatAsState(if (listening) 1f + (level.coerceIn(0f, 10f) / 40f) else 1f, label = "mic")
                Box(
                    Modifier.size(84.dp).scale(pulse).clip(CircleShape).background(if (listening) c.accent else c.accentSoft)
                        .clickable(role = Role.Button) { if (listening) { listener.stop(); job?.cancel(); state = SayState.Idle } else start() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(PolyIcons.Mic, contentDescription = if (listening) "Stop" else "Say it", tint = if (listening) c.onAccent else c.onAccentSoft, modifier = Modifier.size(36.dp))
                }
            }
            when (val s = state) {
                SayState.Idle -> Text(if (denied) "Diacritica needs the microphone for this. Allow it in Android's settings." else "Tap the mic and say the sentence.", style = captionStyle(if (denied) c.error else c.inkMuted))
                SayState.Listening -> Text(partial.ifBlank { "Listening…" }, style = bodyStyle(c.accent))
                is SayState.Failed -> Text(s.message, style = captionStyle(c.error))
                is SayState.Done -> {
                    val r = s.result
                    Text(
                        when {
                            r.perfect -> "Every word came through."
                            r.right == r.total -> "Every word came through, plus a few extra."
                            else -> "${r.right} of ${r.total} words came through. The red ones were missed or heard as something else."
                        },
                        style = bodyStyle(if (r.right == r.total) c.success else c.ink, 16.sp),
                    )
                    Text("Heard: “${r.heard}”", style = captionStyle(c.inkMuted))
                    if (lang == Lang.ZH) Text("Speech recognition writes characters, so it can't tell whether your tones were right, only whether the words came through.", style = captionStyle())
                    else Text("Numbers and names may be written differently by the phone even when you said them right.", style = captionStyle())
                    Text(
                        "Try again", style = bodyStyle(c.accent),
                        modifier = Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp)).clickable(role = Role.Button) { start() }.padding(vertical = 8.dp),
                    )
                }
            }
            Box(Modifier.padding(bottom = 12.dp))
        }
    }
}
