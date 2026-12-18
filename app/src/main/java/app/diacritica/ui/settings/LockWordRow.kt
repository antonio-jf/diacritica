package app.diacritica.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.diacritica.ui.components.Text
import app.diacritica.ui.components.captionStyle
import app.diacritica.ui.theme.Diacritica
import app.diacritica.widget.SavedWordGlance
import kotlinx.coroutines.launch

/**
 * Settings › Review: a saved word as a silent notification on the lock screen, changing every 15 minutes.
 * Asks for notification permission (Android 13+) when switched on.
 */
@Composable
internal fun LockWordRow() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(SavedWordGlance.lockScreenOn(context)) }
    var denied by remember { mutableStateOf(false) }
    fun apply(v: Boolean) {
        on = v
        SavedWordGlance.setLockScreen(context, v)
        if (v) scope.launch { runCatching { SavedWordGlance.refresh(context.applicationContext) } }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        denied = !ok
        if (ok) apply(true)
    }
    Column {
        SwitchRow(
            "Saved word on the lock screen",
            "One of your saved words and its meaning as a silent notification, a new one every 15 minutes. Tap it to open the word.",
            on,
        ) { v ->
            val needs = v && Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (needs) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else apply(v)
        }
        if (denied) Text(
            "Notifications are blocked for Diacritica. Allow them in the phone's app settings.",
            style = captionStyle(Diacritica.colors.error), modifier = Modifier.padding(horizontal = 20.dp),
        )
    }
}
