package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductivityWidgetsTest {
    @Test fun timerSettingsPersistAndContinueAgainstSavedDeadline() {
        val initial = TimerWidgetSettings(durationSeconds = 25 * 60L, remainingSeconds = 25 * 60L)
        val started = initial.toggleAt(10_000L)
        assertTrue(started.running)
        assertEquals(1_510_000L, started.targetTimeMillis)
        assertEquals(started, TimerWidgetSettings.fromJson(started.toJson().toString()))
        assertEquals(60L, started.remainingAt(1_450_000L))
        val paused = started.toggleAt(1_450_000L)
        assertFalse(paused.running)
        assertEquals(60L, paused.remainingSeconds)
        assertEquals(0L, paused.targetTimeMillis)
    }

    @Test fun timerDurationChangeAndResetClampToSupportedInterval() {
        assertEquals(60L, TimerWidgetSettings().withDuration(1).durationSeconds)
        assertEquals(7_200L, TimerWidgetSettings().withDuration(99_999).remainingSeconds)
        assertEquals(120L, TimerWidgetSettings(title = "Study", durationSeconds = 120, remainingSeconds = 2).reset().remainingSeconds)
        assertEquals(TimerWidgetSettings(), TimerWidgetSettings.fromJson("invalid"))
    }

    @Test fun timerWithMissingDeadlineRestoresPausedWithItsSavedTime() {
        val restored = TimerWidgetSettings.fromJson("""{"duration_seconds":900,"remaining_seconds":240,"target_time_millis":0,"running":true}""")

        assertFalse(restored.running)
        assertEquals(240L, restored.remainingSeconds)
        assertEquals(0L, restored.targetTimeMillis)
    }

    @Test fun countdownUsesNonNegativeDaysHoursMinutesAndSeconds() {
        assertEquals(CountdownParts(2, 3, 4, 5), countdownParts(2L * 86_400_000 + 3L * 3_600_000 + 4L * 60_000 + 5_000, 0L))
        assertEquals(CountdownParts(0, 0, 0, 0), countdownParts(999L, 2_000L))
        assertTrue(countdownTargetIsFuture(2_001L, 2_000L))
        assertFalse(countdownTargetIsFuture(2_000L, 2_000L))
        assertFalse(countdownTargetIsFuture(1_999L, 2_000L))
        val config = CountdownWidgetSettings("Launch", 1_900_000_000_000L)
        assertEquals(config, CountdownWidgetSettings.fromJson(config.toJson().toString()))
    }

    @Test fun quickNoteRoundTripsAndTruncatesUnboundedInput() {
        val saved = QuickNoteWidgetSettings("Ideas", "Remember the aurora wallpaper")
        assertEquals(saved, QuickNoteWidgetSettings.fromJson(saved.toJson().toString()))
        assertEquals(2_000, QuickNoteWidgetSettings.fromJson(QuickNoteWidgetSettings(note = "x".repeat(2_400)).toJson().toString()).note.length)
        assertEquals(QuickNoteWidgetSettings(), QuickNoteWidgetSettings.fromJson("not json"))
    }
}
