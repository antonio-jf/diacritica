package app.diacritica.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import app.diacritica.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Home-screen widget (and lock screen, where the phone allows app widgets there): one saved word at a time. */
class SavedWordWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refreshAsync(context)

    override fun onEnabled(context: Context) { SavedWordGlance.schedule(context) }

    override fun onDisabled(context: Context) { SavedWordGlance.schedule(context) }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        // A new phone language (Langflip, Settings): show the translation in it right away.
        if (intent.action == ACTION_NEXT || intent.action == Intent.ACTION_LOCALE_CHANGED) refreshAsync(context)
    }

    private fun refreshAsync(context: Context) {
        val pending = goAsync()
        scope.launch {
            try {
                SavedWordGlance.refresh(context.applicationContext)
                SavedWordGlance.schedule(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val ACTION_NEXT = "app.diacritica.widget.NEXT_WORD"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun views(c: Context, w: GlanceWord?): RemoteViews = RemoteViews(c.packageName, R.layout.widget_saved_word).apply {
            if (w == null) {
                setTextViewText(R.id.widget_lang, "")
                setTextViewText(R.id.widget_word, "No saved words yet")
                setViewVisibility(R.id.widget_reading, View.GONE)
                setTextViewText(R.id.widget_translation, "Tap ☆ on a word in Diacritica to see it here.")
            } else {
                setTextViewText(R.id.widget_lang, w.lang.short)
                setTextViewText(R.id.widget_word, w.title)
                setViewVisibility(R.id.widget_reading, if (w.reading.isNullOrBlank()) View.GONE else View.VISIBLE)
                setTextViewText(R.id.widget_reading, w.reading.orEmpty())
                // One text: the translation in the phone's language, then (smaller, dimmer) the other languages,
                // so everything fits the small fixed height some hosts give the widget.
                val text = android.text.SpannableStringBuilder()
                w.translation?.let { text.append(it) }
                if (w.meaning.isNotBlank()) {
                    val start = text.length
                    text.append(if (text.isEmpty()) w.meaning else "   ${w.meaning}")
                    if (start > 0) {
                        text.setSpan(android.text.style.RelativeSizeSpan(0.8f), start, text.length, 0)
                        text.setSpan(android.text.style.ForegroundColorSpan(0xA6FFFFFF.toInt()), start, text.length, 0)
                    }
                }
                setViewVisibility(R.id.widget_translation, if (text.isEmpty()) View.GONE else View.VISIBLE)
                setTextViewText(R.id.widget_translation, text)
            }
            setOnClickPendingIntent(R.id.widget_root, SavedWordGlance.openIntent(c, w, 30))
            val next = Intent(c, SavedWordWidget::class.java).setAction(ACTION_NEXT)
            setOnClickPendingIntent(R.id.widget_next, PendingIntent.getBroadcast(c, 32, next, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        }
    }
}
