package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherUpdatePolicyTest {
    private fun release(
        importance: String = "important",
        versionCode: Int = 12,
        publishedAt: Long = 1_000L,
        popupAfterDays: Int = 2
    ) = LauncherRelease(
        versionName = "4.0.0",
        versionCode = versionCode,
        channel = "stable",
        publishedAtMillis = publishedAt,
        importance = importance,
        popupAfterDays = popupAfterDays,
        popupReminderDays = 7,
        releaseNotes = "Update",
        changes = emptyList(),
        updateUrl = null
    )

    @Test fun importantPopupWaitsForItsConfiguredReleaseDelay() {
        val release = release()
        val eligibleAt = launcherUpdatePopupEligibleAt(release)
        assertFalse(shouldShowImportantLauncherUpdate(release, eligibleAt - 1, -1, 0))
        assertTrue(shouldShowImportantLauncherUpdate(release, eligibleAt, -1, 0))
        assertFalse(shouldShowImportantLauncherUpdate(release("normal"), Long.MAX_VALUE, -1, 0))
    }

    @Test fun snoozeAppliesOnlyToThatVersionAndEndsAtItsSavedDeadline() {
        val release = release()
        val eligibleAt = launcherUpdatePopupEligibleAt(release)
        val snoozedUntil = eligibleAt + 1_000L
        assertFalse(shouldShowImportantLauncherUpdate(release, eligibleAt, 12, snoozedUntil))
        assertTrue(shouldShowImportantLauncherUpdate(release, snoozedUntil, 12, snoozedUntil))
        assertTrue(shouldShowImportantLauncherUpdate(release, eligibleAt, 10, Long.MAX_VALUE))
    }

    @Test fun versionCheckRespectsIntervalAndRechecksForNewInstallOrClockRollback() {
        val interval = LAUNCHER_VERSION_CHECK_INTERVAL_MILLIS
        assertFalse(shouldCheckLauncherVersion(interval - 1, 0, 12, 12))
        assertTrue(shouldCheckLauncherVersion(interval, 0, 12, 12))
        assertFalse(shouldCheckLauncherVersion(10_999, 10_000, 12, 12, intervalMillis = 5_000))
        assertTrue(shouldCheckLauncherVersion(15_000, 10_000, 12, 12, intervalMillis = 5_000))
        assertTrue(shouldCheckLauncherVersion(10_999, 10_000, 11, 12, intervalMillis = 5_000))
        assertTrue(shouldCheckLauncherVersion(9_000, 10_000, 12, 12, intervalMillis = 5_000))
    }

    @Test fun popupDelaySaturatesInsteadOfOverflowingFutureReleaseDate() {
        val farFuture = release(publishedAt = Long.MAX_VALUE - 1)
        assertTrue(launcherUpdatePopupEligibleAt(farFuture) == Long.MAX_VALUE)
        assertFalse(shouldShowImportantLauncherUpdate(farFuture, Long.MAX_VALUE - 1, -1, 0))
        assertTrue(shouldShowImportantLauncherUpdate(farFuture, Long.MAX_VALUE, -1, 0))
    }
}
