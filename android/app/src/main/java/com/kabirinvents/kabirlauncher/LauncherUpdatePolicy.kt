package com.kabirinvents.kabirlauncher

internal const val LAUNCHER_VERSION_CHECK_INTERVAL_MILLIS = 12L * 60L * 60L * 1000L
private const val DAY_MILLIS = 24L * 60L * 60L * 1000L

internal fun shouldCheckLauncherVersion(
    nowMillis: Long,
    lastCheckMillis: Long,
    checkedInstalledVersionCode: Int,
    installedVersionCode: Int,
    intervalMillis: Long = LAUNCHER_VERSION_CHECK_INTERVAL_MILLIS
): Boolean = when {
    checkedInstalledVersionCode != installedVersionCode -> true
    nowMillis < lastCheckMillis -> true
    else -> nowMillis - lastCheckMillis >= intervalMillis
}

internal fun launcherUpdatePopupEligibleAt(release: LauncherRelease): Long {
    val delayMillis = release.popupAfterDays.toLong() * DAY_MILLIS
    return if (release.publishedAtMillis > Long.MAX_VALUE - delayMillis) Long.MAX_VALUE
    else release.publishedAtMillis + delayMillis
}

internal fun shouldShowImportantLauncherUpdate(
    release: LauncherRelease,
    nowMillis: Long,
    snoozedVersionCode: Int,
    snoozedUntilMillis: Long
): Boolean = release.importance == "important" &&
    nowMillis >= launcherUpdatePopupEligibleAt(release) &&
    (snoozedVersionCode != release.versionCode || nowMillis >= snoozedUntilMillis)
