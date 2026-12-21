package app.diacritica.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class VersionTapsTest {
    @Test fun sevenQuickTapsUnlock() {
        val t = VersionTaps()
        val results = (0 until 7).map { t.tap(false, 1000L + it * 300) }
        assertEquals(VersionTaps.Result.None, results[0])
        assertEquals(VersionTaps.Result.None, results[1])
        assertEquals(VersionTaps.Result.Steps(4), results[2])
        assertEquals(VersionTaps.Result.Steps(1), results[5])
        assertEquals(VersionTaps.Result.Unlocked, results[6])
    }

    @Test fun aPauseStartsAgain() {
        val t = VersionTaps()
        repeat(5) { t.tap(false, 1000L + it * 300) }
        assertEquals(VersionTaps.Result.None, t.tap(false, 10_000L))
        assertEquals(VersionTaps.Result.None, t.tap(false, 10_300L))
        assertEquals(VersionTaps.Result.Steps(4), t.tap(false, 10_600L))
    }

    @Test fun alreadyOnSaysSo() {
        val t = VersionTaps()
        assertEquals(VersionTaps.Result.None, t.tap(true, 0))
        assertEquals(VersionTaps.Result.None, t.tap(true, 100))
        assertEquals(VersionTaps.Result.AlreadyOn, t.tap(true, 200))
    }
}
