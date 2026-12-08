package app.diacritica.ui.theme

import android.content.Context
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import app.diacritica.settings.HanFont
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Fonts for Chinese characters. Sans and Serif are the phone's own (Noto CJK); the others are data packs
 * (kind "font") downloaded into files/fonts/<pack id>.ttf, so the app itself stays small.
 */
object HanFonts {
    private val _installed = MutableStateFlow<Set<String>>(emptySet())
    /** Pack ids of the downloaded fonts. */
    val installed: StateFlow<Set<String>> = _installed.asStateFlow()
    @Volatile private var loaded = false
    private val families = HashMap<String, FontFamily>()

    fun dir(context: Context) = File(context.filesDir, "fonts").apply { mkdirs() }
    fun file(context: Context, packId: String) = File(dir(context), "$packId.ttf")

    fun init(context: Context) { if (!loaded) refresh(context) }

    fun refresh(context: Context) {
        loaded = true
        _installed.value = dir(context).listFiles { f -> f.name.endsWith(".ttf") }?.map { it.nameWithoutExtension }?.toSet().orEmpty()
    }

    fun isAvailable(context: Context, h: HanFont): Boolean {
        init(context)
        return h.packId == null || h.packId in _installed.value
    }

    /** The family for [h], or null for the default (Sans); a font that isn't downloaded yet falls back to Sans. */
    fun family(context: Context, h: HanFont?): FontFamily? = when {
        h == null || h == HanFont.SANS -> null
        h == HanFont.SERIF -> FontFamily.Serif
        else -> {
            val f = file(context, h.packId!!)
            if (!f.exists()) null
            else synchronized(families) { families.getOrPut("${f.path}@${f.lastModified()}") { FontFamily(Font(f)) } }
        }
    }
}
