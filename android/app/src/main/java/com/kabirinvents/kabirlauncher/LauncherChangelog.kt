package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

internal val whatsNewBannerSurface = Color(0xF01C1C1C)
internal val whatsNewReadForeground = Color(0xFFF5F5F5)

internal data class ReleaseChange(val title: String, val detail: String)

internal object KabirUIChangelog {
    const val VERSION_CODE = 25
    const val VERSION_NAME = "6.0.0"

    val currentChanges = listOf(
        ReleaseChange("A new look for KabirUI", "Geist Sans, black surfaces, and white controls give the launcher a consistent look."),
        ReleaseChange("App drawer and widget picker", "Browse apps and widgets in more compact layouts. Hold an app or widget to see its actions."),
        ReleaseChange("Feedback and bug reports", "Leave a star rating or report a problem from this screen."),
        ReleaseChange(
            "Phone preview and performance slider",
            "Adjust the performance score beside a phone preview. One slider controls motion, glass, and blur, and your choice is saved.",
        ),
    )

    fun localizedChanges(changes: List<ReleaseChange> = currentChanges): List<ReleaseChange> =
        changes.map { ReleaseChange(uiText(it.title), uiText(it.detail)) }

    fun shouldShowWhatsNewBanner(dismissedVersionCode: Int, installedVersionCode: Int): Boolean =
        installedVersionCode > 0 && dismissedVersionCode != installedVersionCode

    fun bannerSummary(changes:List<ReleaseChange>):String {
        val titles = localizedChanges(changes).map { it.title }.filter(String::isNotBlank)
        val title = titles.firstOrNull()
        return if (title != null) {
            "${uiString(R.string.label_new).ifBlank { "New" }}: $title · ${uiString(R.string.tap_to_read).ifBlank { "tap to read" }}"
        } else {
            uiString(R.string.see_what_changed_tap_to_read).ifBlank { "See what changed · tap to read" }
        }
    }

    fun displayVersion(versionName: String): String = versionName.trim().ifBlank { VERSION_NAME }
        .let { if (it == VERSION_NAME) "6" else it }
        .replace("-beta", " Beta", ignoreCase = true)
        .replace("-", " ")


    fun displayPublishedOn(publishedAtMillis: Long?, nowMillis: Long = System.currentTimeMillis()): String {
        if (publishedAtMillis == null || publishedAtMillis <= 0L || publishedAtMillis > nowMillis) return ""
        val format = java.text.SimpleDateFormat("d/M/yyyy", Locale.UK).apply {
            timeZone = java.util.TimeZone.getTimeZone("Asia/Singapore")
        }
        return "Published · ${format.format(java.util.Date(publishedAtMillis))}"
    }
}

internal fun releaseForInstalledVersion(
    appVersionName: String,
    installedVersionCode: Int,
    latestRelease: LauncherRelease?
): LauncherRelease? = latestRelease?.takeIf {
    it.versionCode == installedVersionCode && it.versionName == appVersionName
}

internal fun changelogChangesForInstalledVersion(
    appVersionName: String,
    installedVersionCode: Int,
    latestRelease: LauncherRelease?
): List<ReleaseChange> {
    val release = releaseForInstalledVersion(appVersionName, installedVersionCode, latestRelease)
    val remoteChanges = release?.let {
        it.changes.ifEmpty {
            it.releaseNotes.takeIf(String::isNotBlank)?.let { notes -> listOf(ReleaseChange(uiString(R.string.release_notes), notes)) }.orEmpty()
        }
    }.orEmpty()
    val bundledChanges = if (
        appVersionName == KabirUIChangelog.VERSION_NAME &&
        installedVersionCode == KabirUIChangelog.VERSION_CODE
    ) KabirUIChangelog.currentChanges else emptyList()

    return KabirUIChangelog.localizedChanges(
        (remoteChanges + bundledChanges).distinctBy { it.title.lowercase(Locale.ROOT) }
    )
}

@Composable
internal fun WhatsNewBanner(versionName: String, summary:String, onOpen: () -> Unit, onDismiss: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("whats_new_banner"),
        shape = KabirDesign.shape(KabirDesign.Radii.md),
        color = KabirDesign.glassFill,
        contentColor = KabirDesign.cream,
        border = KabirDesign.glassStrokeSoft,
        shadowElevation = 2.dp
    ) {
        Box {
            Box(Modifier.matchParentSize().background(KabirDesign.glassSheen))
            Row(
                Modifier.padding(start = 16.dp, top = 12.dp, bottom = 10.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(Modifier.weight(1f).clickable(role = Role.Button, onClick = onOpen).padding(vertical = 2.dp)) {
                    Text(uiString(R.string.what_s_new_2), fontSize = 12.sp, letterSpacing = 0.sp, color = KabirDesign.chromeAccent, fontWeight = FontWeight.Medium)
                    Text(kabirBrandStyledText("KabirUI ${KabirUIChangelog.displayVersion(versionName)}"), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                    Text(summary, fontSize = 11.sp, color = KabirDesign.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                }
                TextButton(
                    onClick = onOpen,
                    modifier = Modifier.testTag("whats_new_open"),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = whatsNewReadForeground)
                ) { Text(uiString(R.string.read)) }
                PineGlassIconButton(
                    onClick = onDismiss,
                    modifier = Modifier.semantics { contentDescription = uiString(R.string.dismiss_release_notes) }
                        .testTag("whats_new_dismiss"),
                ) { CloseGlyph(color = androidx.compose.material3.LocalContentColor.current, size = 14.dp) }
            }
        }
    }
}

@Composable
internal fun KofiHomeBanner(onOpen: () -> Unit, onDismiss: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("kofi_home_card"),
        shape = KabirDesign.shape(KabirDesign.Radii.md),
        color = Color(0xFF121212),
        contentColor = Color.White,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
        shadowElevation = 2.dp
    ) {
        Row(
            Modifier.padding(start = 12.dp, top = 5.dp, bottom = 5.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.White.copy(alpha = 0.12f),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    HeartGlyph(color = Color.White, size = 16.dp)
                }
            }
            Column(Modifier.weight(1f).clickable(role = Role.Button, onClick = onOpen).padding(vertical = 2.dp)) {
                Text(
                    uiString(R.string.kofi_home_title),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    uiString(R.string.kofi_home_sub),
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.68f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            PineGlassButton(
                onClick = onOpen,
                modifier = Modifier.testTag("kofi_home_open"),
                shape = RoundedCornerShape(999.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(uiString(R.string.settings_about_open), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            PineGlassIconButton(
                onClick = onDismiss,
                modifier = Modifier.semantics { contentDescription = uiString(R.string.kofi_dismiss) }
                    .testTag("kofi_home_dismiss"),
            ) { CloseGlyph(color = androidx.compose.material3.LocalContentColor.current, size = 14.dp) }
        }
    }
}

@Composable
internal fun WhatsNewWidget(
    versionName: String = KabirUIChangelog.VERSION_NAME,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    onClick: () -> Unit = {}
) {
    val version = KabirUIChangelog.displayVersion(versionName)
    val label = uiString(R.string.release_notes)
    WidgetFaceFrame(
        modifier.then(if (interactive) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics { contentDescription = "KabirUI $version. $label" }
            .testTag("whats_new_widget")
    ) {
        val w = maxWidth
        val h = maxHeight
        val mode = widgetFaceShape(w.value, h.value)
        val inset = minOf(w * .11f, 24.dp)
        @Composable fun Mark(side: androidx.compose.ui.unit.Dp) {
            Image(painterResource(R.drawable.kabirui_submark), contentDescription = null,
                contentScale = ContentScale.Fit, modifier = Modifier.size(side))
        }
        @Composable fun Copy(size: Float) {
            WidgetFaceText("KabirUI $version", size, weight = FontWeight.SemiBold)
            WidgetFaceText(label, (size * .61f).coerceIn(9f, 16f), color = widgetFaceSecondary)
        }
        when (mode) {
            WidgetFaceShape.MINI -> Column(
                Modifier.fillMaxSize().padding(horizontal = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
            ) {
                Mark(minOf(w * .46f, h * .43f, 36.dp))
                WidgetFaceText(label, minOf(10f, w.value * .12f), align = androidx.compose.ui.text.style.TextAlign.Center,
                    color = widgetFaceSecondary, lines = 2)
            }
            WidgetFaceShape.WIDE -> Row(
                Modifier.fillMaxSize().padding(horizontal = inset),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Mark(minOf(40.dp, w * .22f, h * .55f))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Copy(minOf(w.value * .11f, h.value * .29f, 26f))
                }
            }
            else -> Column(
                Modifier.fillMaxSize().padding(horizontal = inset),
                verticalArrangement = Arrangement.spacedBy(minOf(9.dp, h * .045f), Alignment.CenterVertically)
            ) {
                Mark(minOf(63.dp, w * .42f, h * .26f))
                val headline = minOf(w.value * .155f, h.value * .21f, 38f)
                if (mode != WidgetFaceShape.DETAIL) Copy(headline)
                else {
                    WidgetFaceText("KabirUI $version", headline, weight = FontWeight.SemiBold)
                    if (versionName == KabirUIChangelog.VERSION_NAME) {
                        WidgetFaceText(uiString(R.string.intro_gallery_drawer), 15f, weight = FontWeight.Medium)
                        WidgetFaceText(uiString(R.string.settings_quick_search), 14f, color = widgetFaceSecondary)
                    }
                    HorizontalDivider(color = widgetFaceLine)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { WidgetFaceText(label, 15f, weight = FontWeight.Medium) }
                        Chevron()
                    }
                }
            }
        }
    }
}

@Composable
private fun VisualReleaseCard(
    title: String,
    description: String,
    tag: String,
    preview: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth().testTag(tag),
        shape = RoundedCornerShape(22.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.onSurface.copy(alpha = .16f))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            preview()
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun VisualReleasePhoto(image: Int) {
    Image(
        painterResource(image),
        contentDescription = null,
        modifier = Modifier.fillMaxWidth().height(124.dp).clip(RoundedCornerShape(16.dp)),
        contentScale = ContentScale.Crop,
        alignment = Alignment.TopCenter
    )
}

@Composable
private fun VisualBatterySample(style: Int, label: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.fillMaxWidth().height(78.dp).background(Color(0xFF0B1010), RoundedCornerShape(16.dp))) {
            BatteryChoicePreview(style)
        }
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun VisualReleaseHighlights() {
    Text(
        uiString(R.string.changelog_at_a_glance),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 2.dp)
    )
    VisualReleaseCard(
        uiString(R.string.changelog_visual_battery),
        uiString(R.string.changelog_visual_battery_sub),
        "changelog_highlight_battery"
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 280.dp && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.45f) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VisualBatterySample(0, uiString(R.string.changelog_pine_glass), Modifier.weight(1f))
                    VisualBatterySample(WidgetStyleCatalog.CLASSIC_BATTERY_STYLE, uiString(R.string.changelog_classic_bar), Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    VisualBatterySample(0, uiString(R.string.changelog_pine_glass), Modifier.width(208.dp))
                    VisualBatterySample(WidgetStyleCatalog.CLASSIC_BATTERY_STYLE, uiString(R.string.changelog_classic_bar), Modifier.width(208.dp))
                }
            }
        }
    }
    VisualReleaseCard(
        uiString(R.string.intro_gallery_drawer),
        uiString(R.string.changelog_visual_drawer_sub),
        "changelog_highlight_drawer"
    ) { VisualReleasePhoto(R.drawable.intro_photo_drawer) }
    VisualReleaseCard(
        uiString(R.string.changelog_visual_look),
        uiString(R.string.changelog_visual_look_sub),
        "changelog_highlight_look"
    ) { VisualReleasePhoto(R.drawable.intro_photo_home) }
}

@Composable
internal fun ChangeLogContent(
    versionName: String = KabirUIChangelog.VERSION_NAME,
    changes: List<ReleaseChange> = KabirUIChangelog.currentChanges,
    channel: String? = null,
    publishedAtMillis: Long? = null
) {
    val colors = MaterialTheme.colorScheme
    val chrome = colors.onSurface
    val publishedLabel = KabirUIChangelog.displayPublishedOn(publishedAtMillis)
    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.testTag("changelog_content")) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, chrome.copy(alpha = .18f))
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(chrome.copy(alpha = .13f), chrome.copy(alpha = .025f))))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = chrome.copy(alpha = .11f),
                    border = BorderStroke(1.dp, chrome.copy(alpha = .14f))
                ) {
                    Text(
                        versionName.trim().ifBlank { KabirUIChangelog.VERSION_NAME },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Text(
                    kabirBrandStyledText("KabirUI ${KabirUIChangelog.displayVersion(versionName)}"),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.SemiBold
                )
                if (publishedLabel.isNotBlank() && !channel.isNullOrBlank()) {
                    Text(
                        uiFormat(R.string.release_channel_label, "channel" to channel.replaceFirstChar { it.titlecase(Locale.ROOT) }),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurfaceVariant
                    )
                }
                Text(
                    publishedLabel.ifBlank { uiString(R.string.release_notes) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.testTag("changelog_published_on")
                )
            }
        }
        if (versionName.trim() == KabirUIChangelog.VERSION_NAME) VisualReleaseHighlights()
        Text(
            uiString(R.string.changes_in_this_update),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 2.dp)
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, chrome.copy(alpha = .13f))
        ) {
            Column {
                if (changes.isEmpty()) {
                    Text(uiString(R.string.no_release_notes_yet), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, modifier = Modifier.padding(16.dp))
                }
                changes.forEachIndexed { index, change ->
                    if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = chrome.copy(alpha = .10f))
                    Row(
                        Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Surface(shape = RoundedCornerShape(10.dp), color = chrome.copy(alpha = .08f)) {
                            Box(Modifier.defaultMinSize(minWidth = 32.dp).padding(horizontal = 6.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
                                Text((index + 1).toString().padStart(2, '0'), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(change.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(change.detail, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChangeLogScreen(a: MainActivity, onBack: () -> Unit) {
    val release = a.changelogRelease
    FocusedTheme(a) {
        FocusedPage(
            title = uiString(R.string.what_s_new),
            onBack = onBack
        ) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 28.dp)) {
                ChangeLogContent(
                    a.changelogVersionName,
                    a.changelogChanges,
                    release?.channel,
                    release?.publishedAtMillis
                )
                Spacer(Modifier.height(20.dp))
                LauncherFeedbackSection(a.changelogVersionName)
            }
        }
    }
}

internal const val KOFI_REMINDER_DELAY_MILLIS = 3L * 24 * 60 * 60 * 1000
internal fun isKofiReminderDue(startedAt: Long, now: Long): Boolean =
    startedAt > 0L && now >= startedAt && now - startedAt >= KOFI_REMINDER_DELAY_MILLIS
