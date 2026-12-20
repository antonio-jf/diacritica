package app.diacritica.widget

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.diacritica.DiacriticaApp
import app.diacritica.LookupActivity
import app.diacritica.R
import app.diacritica.data.Lang
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/** One saved word, ready to show on the widget or the lock-screen notification. */
data class GlanceWord(
    val lang: Lang, val word: String, val title: String, val reading: String?,
    /** The word in the phone's language ("FR l'autoroute"), when that is one of the app's languages. */
    val translation: String?,
    val meaning: String,
)

/**
 * A saved word to glance at: on the home-screen widget and, if switched on, as a silent notification on the
 * lock screen. Words take turns at random, never the same one twice in a row; a new one comes every 15 minutes
 * (WorkManager's shortest period) and whenever you tap ↻ on the widget.
 */
object SavedWordGlance {
    private const val PREFS = "saved_word_glance"
    private const val WORK = "saved-word-glance"
    private const val CHANNEL = "saved_word"
    private const val NOTIFICATION_ID = 4712
    const val EXTRA_LANG = "app.diacritica.LOOKUP_LANG"

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Settings › Review › Saved word on the lock screen. */
    fun lockScreenOn(c: Context): Boolean = prefs(c).getBoolean("lock_on", false)

    fun setLockScreen(c: Context, on: Boolean) {
        prefs(c).edit().putBoolean("lock_on", on).apply()
        schedule(c)
        if (!on) NotificationManagerCompat.from(c).cancel(NOTIFICATION_ID)
    }

    private fun widgetIds(c: Context): IntArray =
        AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c, SavedWordWidget::class.java))

    /** Runs the 15-minute refresh while a widget is placed or the notification is on; stops it otherwise. */
    fun schedule(c: Context) {
        val wm = WorkManager.getInstance(c)
        if (!lockScreenOn(c) && widgetIds(c).isEmpty()) { wm.cancelUniqueWork(WORK); return }
        wm.enqueueUniquePeriodicWork(
            WORK, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<SavedWordWorker>(15, TimeUnit.MINUTES).build(),
        )
    }

    /** A new word on every widget and on the lock screen (if on). */
    suspend fun refresh(c: Context) {
        val w = next(c)
        val mgr = AppWidgetManager.getInstance(c)
        widgetIds(c).forEach { id -> mgr.updateAppWidget(id, SavedWordWidget.views(c, w)) }
        if (lockScreenOn(c)) notify(c, w)
    }

    /** Picks a saved word at random (not the last one shown) and looks up its reading and meanings. */
    private suspend fun next(c: Context): GlanceWord? {
        val container = (c.applicationContext as DiacriticaApp).container
        val all = container.userDb.saved().allNow().filter { !it.word.startsWith("sentence:") }
        if (all.isEmpty()) return null
        val last = prefs(c).getString("last", null)
        val pick = all.filter { "${it.lang}:${it.word}" != last }.ifEmpty { all }.random()
        prefs(c).edit().putString("last", "${pick.lang}:${pick.word}").apply()
        val lang = Lang.fromCode(pick.lang) ?: Lang.EN
        val s = container.settings.settings.first()
        // The phone's language (it may change every day, e.g. with Langflip) gets its own line under the word.
        val phone = Lang.fromCode(c.resources.configuration.locales[0].language)
        val target = phone?.takeIf { it != lang } ?: Lang.EN.takeIf { it != lang }
        val langs = (s.activeLanguages + listOfNotNull(target)).distinct()
        // The other languages are looked up separately, so a problem there can't cost the word its own entry.
        val r = runCatching { container.dictionary.lookup(pick.word, lang, langs, s.script) }.getOrNull()
            ?: runCatching { container.dictionary.lookup(pick.word, lang, s.activeLanguages, s.script) }.getOrNull()
        // Mandarin: the plain CC-CEDICT entry (pinyin, English), the most direct source when the rest finds nothing.
        val cedict = if (lang == Lang.ZH) runCatching { container.dictionary.cedictEntry(pick.word) }.getOrNull() else null
        val hw = r?.headword
        val title = hw?.article?.let { a -> if (a.endsWith("'")) a + (hw.word) else "$a ${hw.word}" } ?: hw?.word ?: pick.word
        // The meaning in your other languages, English first: "EN highway · IT superstrada · DE die Autobahn".
        fun shown(w: app.diacritica.data.WordInfo) = w.article?.let { a -> if (a.endsWith("'")) a + w.word else "$a ${w.word}" } ?: w.word
        val fromDictionary = target?.let { t -> r?.results.orEmpty().firstOrNull { it.lang == t }?.words?.take(2)?.joinToString(", ") { shown(it) } }
            ?.takeIf { it.isNotBlank() }
        // Not in the dictionary in that language (often Chinese phrases like 数字的): CC-CEDICT's English
        // definition for an English phone, else the phone's own translator if its models are already downloaded.
        val translated = fromDictionary ?: target?.let { t ->
            hw?.gloss?.takeIf { t == Lang.EN && lang == Lang.ZH && it.isNotBlank() }?.split(';')?.take(2)?.joinToString(";")?.trim()
                ?: cachedTranslation(c, pick.lang, pick.word, t)
                ?: runCatching {
                    val have = container.translator.downloaded() + Lang.EN
                    if (lang in have && t in have) container.translator.translate(pick.word, lang, t).trim().takeIf { it.isNotBlank() && it != pick.word } else null
                }.getOrNull()?.also { cacheTranslation(c, pick.lang, pick.word, t, it) }
                // Last resort: Gemini, once per word and language (kept), if there's a key and a connection.
                ?: runCatching {
                    if (s.geminiKey.isBlank() || !container.online.isOnline()) null
                    else container.gemini.translate(s.geminiKey, s.geminiModel, lang, pick.word, listOf(t))[t]
                        ?.trim()?.trimEnd('.')?.takeIf { it.isNotBlank() && it != pick.word }
                }.getOrNull()?.also { cacheTranslation(c, pick.lang, pick.word, t, it) }
        }
        // Nothing in the phone's language: English instead (for Mandarin, CC-CEDICT's own meaning).
        val english = if (translated == null && lang != Lang.EN) {
            r?.results.orEmpty().firstOrNull { it.lang == Lang.EN }?.words?.firstOrNull()?.let { shown(it) }
                ?: cedict?.second?.takeIf { it.isNotBlank() }
                ?: hw?.gloss?.takeIf { lang == Lang.ZH && it.isNotBlank() }?.split(';')?.take(2)?.joinToString(";")?.trim()
        } else null
        val translation = when {
            translated != null && target != null -> "${target.short}  $translated"
            english != null -> "${Lang.EN.short}  $english"
            else -> null
        }
        val others = r?.results.orEmpty().filter {
            it.lang != lang && it.lang in s.activeLanguages &&
                (translated == null || it.lang != target) && (english == null || it.lang != Lang.EN)
        }
            .sortedBy { if (it.lang == Lang.EN) 0 else 1 }
            .mapNotNull { lr -> lr.words.firstOrNull()?.let { w -> "${lr.lang.short} " + shown(w) } }
            .take(3)
        var reading = hw?.pinyin?.takeIf { it.isNotBlank() } ?: cedict?.first
        var meaning = others.joinToString("  ·  ")
        // Chinese phrases that aren't a dictionary entry (数字的): pinyin and meaning from their words or characters.
        if (lang == Lang.ZH && (reading.isNullOrBlank() || meaning.isEmpty())) {
            val parts = runCatching { container.dictionary.wordParts(pick.word, null) }.getOrDefault(emptyList())
            val chars = runCatching { container.dictionary.hanziBreakdown(pick.word, null) }.getOrDefault(emptyList())
            if (reading.isNullOrBlank()) {
                reading = (parts.map { it.pinyin }.takeIf { it.isNotEmpty() } ?: chars.map { it.pinyin })
                    .filter { it.isNotBlank() }.joinToString(" ").ifBlank { null }
            }
            if (meaning.isEmpty()) {
                meaning = (parts.map { it.word to it.meaning }.takeIf { it.isNotEmpty() } ?: chars.map { it.char to it.meaning })
                    .filter { it.second.isNotBlank() }.joinToString("  ·  ") { (w, m) -> "$w ${m.substringBefore(';')}" }
            }
        }
        // The saved note is context, not a meaning: words saved from the Reader keep the sentence they came
        // from, Vocabulary words their topic. It only fills the small line when that line is empty.
        if (meaning.isEmpty()) meaning = pick.note.orEmpty().trim()
        return GlanceWord(lang, pick.word, title, reading, translation ?: if (meaning.isNotEmpty()) "Tap for the meaning" else null, meaning)
    }

    private fun cachedTranslation(c: Context, lang: String, word: String, to: Lang): String? =
        c.getSharedPreferences("$PREFS-translations", Context.MODE_PRIVATE).getString("$lang:$word>${to.code}", null)

    private fun cacheTranslation(c: Context, lang: String, word: String, to: Lang, text: String) {
        c.getSharedPreferences("$PREFS-translations", Context.MODE_PRIVATE).edit().putString("$lang:$word>${to.code}", text).apply()
    }

    /** Opens the word sheet over whatever is on screen (the same one as "Look up" from other apps). */
    fun openIntent(c: Context, w: GlanceWord?, request: Int): PendingIntent {
        val i = if (w == null) {
            c.packageManager.getLaunchIntentForPackage(c.packageName) ?: Intent()
        } else {
            Intent(c, LookupActivity::class.java).setAction(Intent.ACTION_PROCESS_TEXT)
                .putExtra(Intent.EXTRA_PROCESS_TEXT, w.word).putExtra(EXTRA_LANG, w.lang.code)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return PendingIntent.getActivity(c, request, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun notify(c: Context, w: GlanceWord?) {
        if (w == null) return
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL) == null) {
            // Default importance so it shows on the lock screen, but without sound or vibration.
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Saved word on the lock screen", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    setSound(null, null); enableVibration(false); setShowBadge(false)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                },
            )
        }
        val allowed = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!allowed || !NotificationManagerCompat.from(c).areNotificationsEnabled()) return
        val title = listOfNotNull("${w.lang.short} · ${w.title}", w.reading).joinToString("  ")
        val n = NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(w.translation ?: w.meaning)
            .setStyle(NotificationCompat.BigTextStyle().bigText(listOfNotNull(w.translation, w.meaning.ifBlank { null }).joinToString("\n")))
            .setContentIntent(openIntent(c, w, 31))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .build()
        try { NotificationManagerCompat.from(c).notify(NOTIFICATION_ID, n) } catch (_: SecurityException) {}
    }
}

class SavedWordWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        runCatching { SavedWordGlance.refresh(applicationContext) }
        return Result.success()
    }
}
