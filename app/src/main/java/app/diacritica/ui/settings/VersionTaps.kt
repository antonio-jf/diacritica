package app.diacritica.ui.settings

import android.content.Context
import android.widget.Toast

/**
 * Counts taps on the version, like Android's "tap the build number 7 times": after a few taps it says how many
 * are left, then shows Settings › Debug. Taps more than [gapMs] apart start the count again.
 */
class VersionTaps(private val needed: Int = 7, private val hintFrom: Int = 3, private val gapMs: Long = 1500) {
    sealed interface Result {
        object None : Result
        data class Steps(val left: Int) : Result
        object Unlocked : Result
        object AlreadyOn : Result
    }

    private var count = 0
    private var last = Long.MIN_VALUE
    private var toast: Toast? = null

    fun tap(alreadyOn: Boolean, now: Long): Result {
        count = if (last != Long.MIN_VALUE && now - last <= gapMs) count + 1 else 1
        last = now
        if (alreadyOn) return if (count >= hintFrom) Result.AlreadyOn.also { reset() } else Result.None
        return when {
            count >= needed -> Result.Unlocked.also { reset() }
            count >= hintFrom -> Result.Steps(needed - count)
            else -> Result.None
        }
    }

    fun reset() { count = 0; last = Long.MIN_VALUE }

    /** One toast at a time, replaced by the next tap's. */
    fun toast(context: Context, text: String) {
        toast?.cancel()
        toast = Toast.makeText(context, text, Toast.LENGTH_SHORT).also { it.show() }
    }
}
