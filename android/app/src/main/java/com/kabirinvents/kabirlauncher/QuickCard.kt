package com.kabirinvents.kabirlauncher

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal const val QUICK_CARD_KIND = "quick_card"
internal const val GOOGLE_WALLET_PACKAGE = "com.google.android.apps.walletnfcrel"

internal data class QuickCardShortcut(val id: String, val label: String, val artwork: ImageBitmap?)
internal data class QuickCardWallet(
    val available: Boolean,
    val needsDefaultHome: Boolean = false,
    val shortcuts: List<QuickCardShortcut> = emptyList(),
    val appIcon: ImageBitmap? = null
) {
    fun choice(id: String?): QuickCardShortcut? = shortcuts.firstOrNull { it.id == id }
}

/** Only queries shortcuts published to Android by Wallet in the current profile. */
private object QuickCardPlatform {
    // A device-local preference, excluded from Android backups. Home stores only the generic tile.
    private const val PREFS = "quick_card_shortcuts"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun bind(context: Context, tileId: String, shortcutId: String) {
        prefs(context).edit().putString(tileId, shortcutId).apply()
    }

    fun selected(context: Context, tileId: String): String? = prefs(context).getString(tileId, null)

    fun appIntent(context: Context): Intent? =
        runCatching { context.packageManager.getLaunchIntentForPackage(GOOGLE_WALLET_PACKAGE) }.getOrNull()

    private fun artwork(drawable: Drawable?): ImageBitmap? {
        if (drawable == null) return null
        return runCatching {
            val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: 128
            val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: 128
            val scale = 160f / maxOf(width, height)
            drawable.toBitmap((width * scale).roundToInt().coerceAtLeast(1),
                (height * scale).roundToInt().coerceAtLeast(1)).asImageBitmap()
        }.getOrNull()
    }

    fun read(context: Context, selectedOnly: String? = null, includeShortcuts: Boolean = true): QuickCardWallet {
        if (appIntent(context) == null) return QuickCardWallet(false)
        val icon = artwork(runCatching { context.packageManager.getApplicationIcon(GOOGLE_WALLET_PACKAGE) }.getOrNull())
        if (!includeShortcuts || Build.VERSION.SDK_INT < 25) return QuickCardWallet(true, appIcon = icon)
        val launcher = context.getSystemService(LauncherApps::class.java)
        if (!LauncherShortcutPlatform.hasHostPermission(context) || launcher == null) {
            return QuickCardWallet(true, needsDefaultHome = true, appIcon = icon)
        }
        val shortcuts = runCatching {
            val query = LauncherApps.ShortcutQuery().setPackage(GOOGLE_WALLET_PACKAGE).setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
            )
            if (selectedOnly != null) query.setShortcutIds(listOf(selectedOnly))
            launcher.getShortcuts(query, Process.myUserHandle()).orEmpty()
                .filter { it.isEnabled && !it.shortLabel.isNullOrBlank() }
                .distinctBy { it.id }
                .map { info ->
                    QuickCardShortcut(info.id, info.shortLabel.toString(),
                        artwork(runCatching { launcher.getShortcutIconDrawable(info, context.resources.displayMetrics.densityDpi) }.getOrNull()))
                }
                .sortedBy { it.label }
        }.getOrDefault(emptyList())
        return QuickCardWallet(true, shortcuts = shortcuts, appIcon = icon)
    }
}

internal fun MainActivity.attachQuickCardChoice(tileId: String, shortcutId: String) =
    QuickCardPlatform.bind(this, tileId, shortcutId)

internal fun MainActivity.launchQuickCard(tileId: String) {
    val openWallet: () -> Unit = {
        val shortcutId = QuickCardPlatform.selected(this, tileId)
        if (shortcutId == null || !LauncherShortcutPlatform.start(this, GOOGLE_WALLET_PACKAGE, shortcutId, appLaunchOptions())) {
            QuickCardPlatform.appIntent(this)?.let(::open) ?: message(uiString(R.string.quick_card_wallet_missing))
        }
    }
    if (lockedApps.any { it.substringBefore('/') == GOOGLE_WALLET_PACKAGE }) {
        authenticateLauncherAction(
            uiString(R.string.app_lock_prompt_title),
            uiFormat(R.string.app_lock_prompt_sub, "app" to "Google Wallet")
        ) { allowed -> if (allowed) openWallet() }
    } else openWallet()
}

@Composable
private fun rememberQuickCardWallet(a: MainActivity, tileId: String? = null): QuickCardWallet? {
    var revision by remember(a) { mutableIntStateOf(0) }
    DisposableEffect(a) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) revision++ }
        a.lifecycle.addObserver(observer)
        onDispose { a.lifecycle.removeObserver(observer) }
    }
    val result by produceState<QuickCardWallet?>(null, a, tileId, revision) {
        value = withContext(Dispatchers.IO) {
            val target = tileId?.let { QuickCardPlatform.selected(a, it) }
            QuickCardPlatform.read(a, target, includeShortcuts = tileId == null || target != null)
        }
    }
    return result
}

@Composable
internal fun QuickCardTile(
    artwork: ImageBitmap? = null,
    appIcon: ImageBitmap? = null,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    BoxWithConstraints(
        modifier.padding(2.dp).clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF355C48), Color(0xFF102B23))))
            .border(1.dp, Color(0xFF648371), shape)
    ) {
        val tight = maxHeight < 65.dp || maxWidth < 125.dp
        if (artwork != null) {
            Image(artwork, contentDescription = null, contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = if (tight) 18.dp else 23.dp))
        } else {
            Canvas(Modifier.matchParentSize()) {
                val stripe = Color(0xFF9CC7A6).copy(alpha = .17f)
                drawCircle(stripe, radius = size.width * .56f,
                    center = Offset(size.width * .92f, -size.height * .58f))
                drawCircle(stripe, radius = size.width * .52f,
                    center = Offset(size.width * .89f, -size.height * .70f))
                val chipWidth = minOf(24.dp.toPx(), size.width * .2f)
                val chipHeight = minOf(17.dp.toPx(), size.height * .29f)
                val chip = Offset(size.width * .10f, size.height * .22f)
                drawRoundRect(Color(0xFFB2C8A5), chip, Size(chipWidth, chipHeight), CornerRadius(3.dp.toPx()))
                drawLine(Color(0xFF526752), chip + Offset(0f, chipHeight * .5f),
                    chip + Offset(chipWidth, chipHeight * .5f), 1.dp.toPx())
            }
        }
        Row(
            Modifier.align(Alignment.BottomEnd).padding(if (tight) 4.dp else 7.dp)
                .clip(RoundedCornerShape(50)).background(Color(0xFF12231B))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            appIcon?.let { Image(it, null, Modifier.size(if (tight) 11.dp else 14.dp)) }
            Text(uiString(R.string.quick_card_wallet_badge), color = Color(0xFFE6F4E9),
                fontSize = if (tight) 9.sp else 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}

@Composable
internal fun HomeQuickCard(a: MainActivity, item: HomeItem, modifier: Modifier) {
    val wallet = rememberQuickCardWallet(a, item.id)
    // For home tiles the query is scoped to the selected ID, not all Wallet shortcuts.
    QuickCardTile(wallet?.shortcuts?.firstOrNull()?.artwork, wallet?.appIcon, modifier)
}

@Composable
internal fun QuickCardConfiguration(a: MainActivity, onDismiss: () -> Unit, onAdd: (String?) -> Unit) {
    QuickCardSetup(rememberQuickCardWallet(a), onDismiss, onAdd, a::openDefaultHomeSettings)
}

@Composable
internal fun QuickCardSetup(
    wallet: QuickCardWallet?,
    onDismiss: () -> Unit,
    onAdd: (String?) -> Unit,
    onDefaultHome: () -> Unit
) {
    var selectedId by remember { mutableStateOf<String?>(null) }
    val selected = wallet?.choice(selectedId)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(uiString(R.string.quick_card_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    QuickCardTile(selected?.artwork, wallet?.appIcon, Modifier.size(144.dp, 68.dp))
                }
                when {
                    wallet == null -> Text(uiString(R.string.quick_card_checking_wallet))
                    !wallet.available -> Text(uiString(R.string.quick_card_wallet_missing))
                    else -> {
                        Text(uiString(R.string.quick_card_handoff), style = MaterialTheme.typography.bodySmall)
                        if (wallet.needsDefaultHome) {
                            Text(uiString(R.string.quick_card_default_home), style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = onDefaultHome) { Text(uiString(R.string.quick_card_default_home_action)) }
                        } else if (wallet.shortcuts.isEmpty()) {
                            Text(uiString(R.string.quick_card_no_shortcuts), style = MaterialTheme.typography.bodySmall)
                        }
                        LazyColumn(Modifier.heightIn(max = 144.dp)) {
                            item("wallet") {
                                QuickCardOption(uiString(R.string.quick_card_open_wallet), selected == null) { selectedId = null }
                            }
                            items(wallet.shortcuts, key = { "shortcut:${it.id}" }) { option ->
                                QuickCardOption(option.label, selected?.id == option.id) { selectedId = option.id }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(selected?.id) }, enabled = wallet?.available == true,
                modifier = Modifier.testTag("quick_card_confirm")) { Text(uiString(R.string.add_to_home)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(uiString(R.string.cancel)) } }
    )
}

@Composable
private fun QuickCardOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected, role = Role.RadioButton, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, onClick = null)
        Text(label, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
