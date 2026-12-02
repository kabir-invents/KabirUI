package com.kabirinvents.kabirlauncher

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.annotation.StringRes
import java.util.Locale

/**
 * Resolve a UI string from Android resources for the active per-app locale.
 * Prefer this over hardcoded English; translations live in values-xx/strings_ui.xml.
 */
private val localeContextLock = Any()
@Volatile private var cachedLocaleTags: String? = null
@Volatile private var cachedLocalizedContext: Context? = null

/** Drop the cached configuration context after a language change. */
internal fun invalidateLocalizedAppContext() {
    synchronized(localeContextLock) {
        cachedLocaleTags = null
        cachedLocalizedContext = null
    }
}

private fun localizedAppContext(): Context? {
    val app = KabirApp.instanceOrNull ?: return null
    val tags = KabirLanguages.activeLanguageTags(app)
    synchronized(localeContextLock) {
        if (tags.isBlank()) {
            cachedLocaleTags = ""
            cachedLocalizedContext = app
            return app
        }
        cachedLocalizedContext?.let { cached ->
            if (cachedLocaleTags == tags) return cached
        }
        val parsed = tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }.map { Locale.forLanguageTag(it) }
        if (parsed.isEmpty()) {
            cachedLocaleTags = tags
            cachedLocalizedContext = app
            return app
        }
        return runCatching {
            val locales = LocaleList(*parsed.toTypedArray())
            val config = Configuration(app.resources.configuration)
            config.setLocales(locales)
            val created = app.createConfigurationContext(config)
            cachedLocaleTags = tags
            cachedLocalizedContext = created
            created
        }.getOrElse {
            cachedLocaleTags = tags
            cachedLocalizedContext = app
            app
        }
    }
}

private fun safeGetString(@StringRes id: Int, vararg formatArgs: Any): String {
    val localized = localizedAppContext()
    val app = KabirApp.instanceOrNull
    return runCatching {
        if (formatArgs.isEmpty()) localized?.getString(id) else localized?.getString(id, *formatArgs)
    }.getOrNull()
        ?: runCatching {
            if (formatArgs.isEmpty()) app?.getString(id) else app?.getString(id, *formatArgs)
        }.getOrNull()
        ?: ""
}

internal fun uiString(@StringRes id: Int): String = safeGetString(id)

internal fun uiString(@StringRes id: Int, vararg formatArgs: Any): String = safeGetString(id, *formatArgs)

/**
 * Fill `$name`-style placeholders used in the UI catalog (not Android `%1$s` format).
 * Example: `uiFormat(R.string.read_title, "title" to "Privacy Policy")`
 */
internal fun uiFormat(@StringRes id: Int, vararg slots: Pair<String, Any>): String {
    var text = uiString(id)
    for ((key, value) in slots) {
        text = text.replace("\$$key", value.toString())
    }
    return text
}

internal fun Context.uiString(@StringRes id: Int): String =
    runCatching { getString(id) }.getOrDefault("")

internal fun Context.uiString(@StringRes id: Int, vararg formatArgs: Any): String =
    runCatching { getString(id, *formatArgs) }.getOrDefault("")

internal fun Context.uiFormat(@StringRes id: Int, vararg slots: Pair<String, Any>): String {
    var text = uiString(id)
    for ((key, value) in slots) {
        text = text.replace("\$$key", value.toString())
    }
    return text
}
