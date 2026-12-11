package com.kabirinvents.kabirlauncher

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import java.util.Locale

/** One launcher language choice. Empty [tag] follows the system language. */
internal data class KabirLanguageOption(
    val tag: String,
    val nativeLabel: String,
    val englishLabel: String,
    val flagEmoji: String,
) {
    /** True until [KabirLanguageCoverage.fullTags] includes this locale (or English). */
    val isPartial: Boolean
        get() {
            if (tag.isEmpty() || tag.lowercase(Locale.ROOT).startsWith("en")) return false
            val language = Locale.forLanguageTag(tag).language
            return tag !in KabirLanguageCoverage.fullTags && language !in KabirLanguageCoverage.fullTags
        }
    @Deprecated("Use isPartial", ReplaceWith("isPartial"))
    val isBeta: Boolean get() = isPartial
}

private val languageDefaultRegion = mapOf(
    "af" to "ZA", "sq" to "AL", "am" to "ET", "ar" to "SA", "be" to "BY",
    "bg" to "BG", "ca" to "ES", "hr" to "HR", "et" to "EE", "fil" to "PH",
    "gu" to "IN", "id" to "ID", "kk" to "KZ", "lv" to "LV", "lt" to "LT",
    "ms" to "MY", "fa" to "IR", "pa" to "IN", "ro" to "RO", "rm" to "CH",
    "sr" to "RS", "sk" to "SK", "sl" to "SI", "sw" to "KE", "th" to "TH",
    "uk" to "UA", "ur" to "PK", "vi" to "VN", "zu" to "ZA", "es" to "ES"
)

private fun regionToFlag(region: String): String {
    val upper = region.uppercase(Locale.ROOT)
    return if (upper.length == 2 && upper.all { it in 'A'..'Z' }) {
        upper.map { char -> String(Character.toChars(0x1F1E6 + char.code - 'A'.code)) }.joinToString("")
    } else {
        "🇺🇸"
    }
}

private fun playStoreLanguage(tag: String): KabirLanguageOption {
    val locale = Locale.forLanguageTag(tag)
    val region = locale.country.takeIf { it.length == 2 && it.all { c -> c in 'A'..'Z' } }
        ?: if (tag.equals("es-419", true)) "MX" else languageDefaultRegion[locale.language] ?: "US"
    return KabirLanguageOption(tag, locale.getDisplayName(locale), locale.getDisplayName(Locale.US), regionToFlag(region))
}

internal object KabirLanguageCatalog {
    val system = KabirLanguageOption(
        "",
        "System default",
        "System default",
        regionToFlag(Locale.getDefault().country.ifBlank { "US" })
    )

    /**
     * System default first, then English variants, then major world languages.
     * Non-English options show Partial until [KabirLanguageCoverage] marks the pack Full.
     */
    val all: List<KabirLanguageOption> = listOf(system) + listOf(
        "af",
        "sq",
        "am",
        "ar",
        "hy-AM",
        "az-AZ",
        "bn-BD",
        "eu-ES",
        "be",
        "bg",
        "my-MM",
        "ca",
        "zh-HK",
        "zh-CN",
        "zh-TW",
        "hr",
        "cs-CZ",
        "da-DK",
        "nl-NL",
        "en-AU",
        "en-CA",
        "en-US",
        "en-GB",
        "en-IN",
        "en-SG",
        "en-ZA",
        "et",
        "fil",
        "fi-FI",
        "fr-CA",
        "fr-FR",
        "gl-ES",
        "ka-GE",
        "de-DE",
        "el-GR",
        "gu",
        "he-IL",
        "hi-IN",
        "hu-HU",
        "is-IS",
        "id",
        "it-IT",
        "ja-JP",
        "kn-IN",
        "kk",
        "km-KH",
        "ko-KR",
        "ky-KG",
        "lo-LA",
        "lv",
        "lt",
        "mk-MK",
        "ms-MY",
        "ms",
        "ml-IN",
        "mr-IN",
        "mn-MN",
        "ne-NP",
        "no-NO",
        "fa",
        "fa-AE",
        "fa-AF",
        "fa-IR",
        "pl-PL",
        "pt-BR",
        "pt-PT",
        "pa",
        "ro",
        "rm",
        "ru-RU",
        "sr",
        "si-LK",
        "sk",
        "sl",
        "es-419",
        "es-ES",
        "es-US",
        "sw",
        "sv-SE",
        "ta-IN",
        "te-IN",
        "th",
        "tr-TR",
        "uk",
        "ur",
        "vi",
        "zu",
    ).map(::playStoreLanguage)

    private val aliases = mapOf(
        "en" to "en-US",
        "tl" to "fil",
        "b+fil" to "fil",
        "in" to "id",
        "iw" to "he-IL",
        "iw-il" to "he-IL",
        "he" to "he-IL",
        "nb" to "no-NO",
        "nb-no" to "no-NO",
        "pt-pt" to "pt",
        "zh" to "zh-CN",
        "zh-hans" to "zh-CN",
        "zh-hant" to "zh-TW",
        "zh-hk" to "zh-HK",
        "tr" to "tr-TR",
    )

    fun fromStoredTag(tag: String?): KabirLanguageOption {
        val normalized = tag.orEmpty().trim()
        if (normalized.isEmpty()) return system
        all.firstOrNull { it.tag.equals(normalized, ignoreCase = true) }?.let { return it }
        val lower = normalized.lowercase(Locale.ROOT)
        aliases[lower]?.let { aliased ->
            all.firstOrNull { it.tag.equals(aliased, ignoreCase = true) }?.let { return it }
        }
        val language = lower.substringBefore('-').substringBefore('_')
        all.firstOrNull { it.tag.equals(language, ignoreCase = true) }?.let { return it }
        aliases[language]?.let { aliased ->
            return all.firstOrNull { it.tag.equals(aliased, ignoreCase = true) } ?: system
        }
        return system
    }

    /** Every non-system BCP-47 tag for Android localeConfig. */
    fun localeConfigTags(): List<String> = all.map { it.tag }.filter { it.isNotEmpty() }
}

internal object KabirLanguages {
    const val PREFS = "launcher"
    const val KEY = "app_language"

    private const val PLATFORM_LOCALE_MIGRATED = "platform_locale_migrated"

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun activeLanguageTags(context: Context): String =
        if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(LocaleManager::class.java)?.applicationLocales
                ?.toLanguageTags().orEmpty()
        } else {
            AppCompatDelegate.getApplicationLocales().toLanguageTags()
        }

    fun currentOption(context: Context): KabirLanguageOption =
        KabirLanguageCatalog.fromStoredTag(activeLanguageTags(context).substringBefore(','))

    fun applyStored(context: Context) {
        val prefs = preferences(context)
        val saved = KabirLanguageCatalog.fromStoredTag(prefs.getString(KEY, "")).tag
        if (Build.VERSION.SDK_INT >= 33) {
            if (prefs.getBoolean(PLATFORM_LOCALE_MIGRATED, false)) return
            val manager = context.getSystemService(LocaleManager::class.java) ?: return
            if (manager.applicationLocales.isEmpty && saved.isNotEmpty()) {
                manager.applicationLocales = LocaleList.forLanguageTags(saved)
            }
            prefs.edit().putBoolean(PLATFORM_LOCALE_MIGRATED, true).apply()
        } else {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(saved))
        }
        invalidateLocalizedAppContext()
    }

    fun apply(context: Context, tag: String) {
        val desired = KabirLanguageCatalog.fromStoredTag(tag).tag
        if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(LocaleManager::class.java)?.applicationLocales =
                LocaleList.forLanguageTags(desired)
            preferences(context).edit().putBoolean(PLATFORM_LOCALE_MIGRATED, true).apply()
        } else {
            preferences(context).edit().putString(KEY, desired).apply()
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(desired))
        }
        invalidateLocalizedAppContext()
    }

    fun summaryLabel(context: Context): String {
        val option = currentOption(context)
        val base = if (option.tag.isEmpty()) {
            context.getString(R.string.language_system_default)
        } else {
            "${option.flagEmoji} ${option.nativeLabel}"
        }
        return if (option.isPartial) {
            "$base · ${context.getString(R.string.language_beta_label)}"
        } else {
            base
        }
    }
}

@Composable
private fun LanguageBetaBadge() {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = colors.tertiary.copy(alpha = .18f),
        contentColor = colors.tertiary,
        modifier = Modifier.testTag("language_beta_badge")
    ) {
        Text(
            stringResource(R.string.language_beta_label),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun LanguageOptionRow(
    option: KabirLanguageOption,
    selected: Boolean,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val a = androidx.activity.compose.LocalActivity.current as? MainActivity
    val contrast = a?.highContrast == true
    val large = a?.largeTouchTargets == true
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .defaultMinSize(minHeight = if (large) 60.dp else 50.dp)
            .clip(KabirDesign.shape(KabirDesign.Radii.md))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .testTag("language_option_${option.tag.ifEmpty { "system" }}"),
        shape = KabirDesign.shape(KabirDesign.Radii.md),
        contentColor = colors.onSurface,
        color = if (selected) colors.primary.copy(alpha = if (contrast) .24f else .16f) else colors.surfaceVariant,
        border = BorderStroke(
            if (contrast) 1.5.dp else 1.dp,
            if (selected) colors.primary.copy(alpha = if (contrast) .9f else .7f)
            else colors.onSurface.copy(alpha = if (contrast) .22f else .06f)
        )
    ) {
        Row(
            Modifier.padding(horizontal = if (large) 16.dp else 14.dp, vertical = if (large) 14.dp else 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(option.flagEmoji, fontSize = 22.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(title, fontSize = 16.sp, modifier = Modifier.weight(1f, fill = false))
                    if (option.isPartial) LanguageBetaBadge()
                }
                if (description.isNotBlank()) {
                    Text(
                        description,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
            }
            Box(
                Modifier
                    .size(22.dp)
                    .background(if (selected) colors.primary else Color.Transparent, CircleShape)
                    .border(1.dp, if (selected) colors.primary else colors.onSurfaceVariant, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (selected) CheckmarkIcon(colors.onPrimary, size = 12.dp)
            }
        }
    }
}

@Composable
internal fun LanguagePickerContent(
    selected: KabirLanguageOption,
    onSelect: (KabirLanguageOption) -> Unit,
    modifier: Modifier = Modifier,
    showIntroCopy: Boolean = true,
) {
    var query by remember { mutableStateOf("") }
    val systemTitle = stringResource(R.string.language_system_default)
    val systemDetail = stringResource(R.string.language_system_default_detail)
    val searchPlaceholder = stringResource(R.string.language_search_placeholder)
    val filtered = remember(query) {
        val q = query.trim()
        if (q.isEmpty()) KabirLanguageCatalog.all
        else KabirLanguageCatalog.all.filter { option ->
            option.tag.isEmpty() ||
                option.nativeLabel.contains(q, true) ||
                option.englishLabel.contains(q, true) ||
                option.tag.contains(q, true)
        }
    }
    Column(modifier.fillMaxSize().testTag("language_picker")) {
        if (showIntroCopy) {
            Text(
                stringResource(R.string.language_page_copy),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
                .testTag("language_machine_translation_warning"),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
            color = androidx.compose.ui.graphics.Color(0xFF1A160B),
            border = androidx.compose.foundation.BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFFE0B84C).copy(alpha = 0.45f))
        ) {
            Text(
                text = stringResource(R.string.language_machine_translation_warning),
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                color = androidx.compose.ui.graphics.Color(0xFFF5DE98),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
        if (KabirLanguageCatalog.all.any { it.isPartial }) {
            Text(
                stringResource(R.string.language_beta_notice),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .testTag("language_beta_notice")
            )
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            leadingIcon = { IconSearch(MaterialTheme.colorScheme.onSurfaceVariant) },
            placeholder = { Text(searchPlaceholder, modifier = Modifier.clearAndSetSemantics {}) },
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                .semantics { contentDescription = searchPlaceholder }.testTag("language_search")
        )
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 120.dp)
        ) {
            items(filtered, key = { it.tag.ifEmpty { "system" } }) { option ->
                val rawTitle = if (option.tag.isEmpty()) systemTitle else option.nativeLabel
                val title = rawTitle.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                val description = when {
                    option.tag.isEmpty() -> systemDetail
                    option.nativeLabel.equals(option.englishLabel, ignoreCase = true) -> ""
                    else -> option.englishLabel
                }
                LanguageOptionRow(
                    option = option,
                    selected = selected.tag == option.tag,
                    title = title,
                    description = description,
                    onClick = { onSelect(option) }
                )
            }
        }
    }
}

@Composable
internal fun LanguageSettingsPage(a: MainActivity) {
    var selected by remember { mutableStateOf(KabirLanguages.currentOption(a)) }
    // Re-read after AppCompat recreates the activity for a locale change.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        selected = KabirLanguages.currentOption(a)
    }
    LanguagePickerContent(
        selected = selected,
        onSelect = { option ->
            selected = option
            KabirLanguages.apply(a, option.tag)
        },
        modifier = Modifier.fillMaxSize().testTag("settings_language_page"),
    )
}
