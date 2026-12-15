package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import androidx.compose.ui.graphics.Color
import kotlin.math.pow

class LauncherChangelogTest {
    @Test fun formatsBetaVersionForPeople() {
        assertEquals("2.2.0 Beta", KabirUIChangelog.displayVersion("2.2.0-beta"))
        assertEquals("6.5", KabirUIChangelog.displayVersion("6.5.0"))
        assertEquals("3.1.0", KabirUIChangelog.displayVersion("3.1.0"))
        assertEquals("6", KabirUIChangelog.displayVersion("6.0.0"))
    }

    @Test fun startupBannerShowsOnceForEachInstalledVersion() {
        assertTrue(KabirUIChangelog.shouldShowWhatsNewBanner(-1, 11))
        assertTrue(KabirUIChangelog.shouldShowWhatsNewBanner(10, 11))
        org.junit.Assert.assertFalse(KabirUIChangelog.shouldShowWhatsNewBanner(11, 11))
    }

    @Test fun startupBannerNamesTheNewestFeature() {
        assertEquals("New: Floating dock · tap to read", KabirUIChangelog.bannerSummary(KabirUIChangelog.currentChanges))
        assertEquals("See what changed · tap to read", KabirUIChangelog.bannerSummary(emptyList()))
    }

    @Test fun whatsNewReadButtonHasReadableContrastOnItsBanner() {
        fun luminance(color: Color): Double {
            fun linear(channel: Float): Double = if (channel <= .04045f) channel / 12.92 else ((channel + .055f) / 1.055).pow(2.4)
            return .2126 * linear(color.red) + .7152 * linear(color.green) + .0722 * linear(color.blue)
        }
        val window = Color(0xFF101614)
        val alpha = whatsNewBannerSurface.alpha
        val surface = Color(
            whatsNewBannerSurface.red * alpha + window.red * (1f - alpha),
            whatsNewBannerSurface.green * alpha + window.green * (1f - alpha),
            whatsNewBannerSurface.blue * alpha + window.blue * (1f - alpha)
        )
        val lighter = maxOf(luminance(whatsNewReadForeground), luminance(surface))
        val darker = minOf(luminance(whatsNewReadForeground), luminance(surface))
        assertTrue("Read text should meet WCAG AA contrast", (lighter + .05) / (darker + .05) >= 4.5)
    }

    @Test fun currentSourceBundlesKabirUiSixChangelog() {
        assertEquals("6.5.0", KabirUIChangelog.VERSION_NAME)
        assertEquals("6", KabirUIChangelog.displayVersion("6.0.0"))
        assertEquals(28, KabirUIChangelog.VERSION_CODE)
        assertEquals(listOf("Floating dock", "More room on Home", "Simpler setup"), KabirUIChangelog.currentChanges.map { it.title })
        assertTrue(KabirUIChangelog.currentChanges.any { it.title == "Simpler setup" })
    }

    @Test fun publicationDateRequiresAReportedPastTimestamp() {
        val published = 1_793_894_400_000L
        assertEquals("", KabirUIChangelog.displayPublishedOn(null, nowMillis = published))
        assertEquals("", KabirUIChangelog.displayPublishedOn(published, nowMillis = published - 1))
        assertEquals("Published · 6/11/2026", KabirUIChangelog.displayPublishedOn(published, nowMillis = published))
    }

    @Test fun installedCurrentReleaseUsesItsRemoteNotesWithoutBundledDuplicates() {
        val remote = LauncherRelease(
            versionName = "6.5.0", versionCode = 28, channel = "stable", publishedAtMillis = 1,
            importance = "normal", popupAfterDays = 14, popupReminderDays = 7,
            releaseNotes = "Remote notes", changes = listOf(
                ReleaseChange("Floating dock", "Remote mode notes"),
                ReleaseChange("Adaptive Home", "Remote suggestion notes")
            ), updateUrl = null
        )
        val displayed = changelogChangesForInstalledVersion("6.5.0", 28, remote)
        assertEquals(1, displayed.count { it.title == "Floating dock" })
        assertEquals(1, displayed.count { it.title == "Adaptive Home" })
        assertEquals("Remote mode notes", displayed.single { it.title == "Floating dock" }.detail)
        // Bundled 6.5 notes still appear when titles differ from remote.
        assertTrue(displayed.any { it.title == "Simpler setup" })
    }

    @Test fun futureRemoteReleaseDoesNotReplaceInstalledKabirUiSixChangelog() {
        val future = LauncherRelease(
            versionName = "6.6.0", versionCode = 29, channel = "stable", publishedAtMillis = 1,
            importance = "normal", popupAfterDays = 14, popupReminderDays = 7,
            releaseNotes = "Future notes", changes = listOf(ReleaseChange("New feature", "Details")), updateUrl = null
        )
        assertNull(releaseForInstalledVersion("6.5.0", 28, future))
        val displayed = changelogChangesForInstalledVersion("6.5.0", 28, future)
        assertEquals(3, displayed.size)
        assertTrue(displayed.any { it.title == "Simpler setup" })
        assertTrue(displayed.none { it.title == "New feature" })
    }

    @Test fun parsesVersionedChangesFromReleaseApi() {
        val release = LauncherRelease.parse(
            """{"versionName":"2.2.0-beta","versionCode":7,"channel":"beta","publishedAtMillis":1791874229000,"importance":"normal","popupAfterDays":14,"popupReminderDays":7,"releaseNotes":"New widget","changes":[{"title":"New widget","detail":"Shows the current version."}],"updateUrl":""}"""
        )
        assertEquals("2.2.0-beta", release.versionName)
        assertEquals("beta", release.channel)
        assertEquals("New widget", release.changes.single().title)
        assertEquals("Shows the current version.", release.changes.single().detail)
        assertEquals(release.changes.single().title, LauncherRelease.parse(release.toJson().toString()).changes.single().title)
    }

    @Test fun normalizesHighImportanceFromReleaseApi() {
        val release = LauncherRelease.parse(
            """{"versionName":"3.0.0","versionCode":9,"channel":"stable","publishedAtMillis":1793318400000,"importance":"high","popupAfterDays":14,"popupReminderDays":7,"releaseNotes":"KabirUI 3.0","changes":[],"updateUrl":"https://play.google.com/store/apps/details?id=com.kabirinvents.kabirlauncher"}"""
        )

        assertEquals("important", release.importance)
        assertEquals("important", LauncherRelease.parse(release.toJson().toString()).importance)
    }
    @org.junit.Test fun supportReminderWaitsThreeFullDays() {
        val start = 1000L
        val due = start + KOFI_REMINDER_DELAY_MILLIS
        org.junit.Assert.assertFalse(isKofiReminderDue(0L,due))
        org.junit.Assert.assertFalse(isKofiReminderDue(start,start-1))
        org.junit.Assert.assertFalse(isKofiReminderDue(start,due-1))
        org.junit.Assert.assertTrue(isKofiReminderDue(start,due))
    }
}
