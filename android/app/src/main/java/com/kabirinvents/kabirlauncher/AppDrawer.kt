package com.kabirinvents.kabirlauncher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

private val drawerGridGutter = 16.dp
private val drawerGridVerticalInset = 4.dp
private val drawerGridColumnGap = 6.dp
private val drawerGridComfortableRowGap = 8.dp

@Composable
private fun drawerGridRowGap(compactHeight: Boolean, largeTouchTargets: Boolean) =
    if (compactHeight || largeTouchTargets || LocalDensity.current.fontScale >= 1.5f) 6.dp
    else drawerGridComfortableRowGap

internal enum class DrawerViewMode(val labelRes: Int) {
    GRID(R.string.grid), LIST(R.string.list), LIBRARY(R.string.app_library)
}
internal enum class DrawerDensity { COMPACT, COMFORTABLE, LARGE }
internal enum class DrawerSortMode { CUSTOM, NAME, MOST_USED, NEWEST }

internal fun alphabetJumpAccessibilityLabel(template: String, letter: Char): String =
    template.replace("\$letter", letter.toString())

internal data class UserDrawerCategory(val id: String, val name: String)

internal data class AppDrawerConfig(
    val viewMode: DrawerViewMode = DrawerViewMode.GRID,
    val density: DrawerDensity = DrawerDensity.COMFORTABLE,
    val sortMode: DrawerSortMode = DrawerSortMode.NAME,
    val showMostUsed: Boolean = false,
    val showCategoryButtons: Boolean = true,
    val protectHiddenApps: Boolean = true,
    val customCategories: List<UserDrawerCategory> = emptyList(),
    /** Ordered category IDs, excluding the always-first All page. */
    val pageOrder: List<String> = DEFAULT_PAGE_ORDER,
    /** A missing entry uses the app's automatically detected category. */
    val categoryOverrides: Map<String, String> = emptyMap(),
    /** Custom app key order for One UI style manual arrangement. */
    val customOrder: List<String> = emptyList()
) {
    companion object {
        val DEFAULT_PAGE_ORDER = listOf("communication", "media", "games", "utilities")
    }
}

internal data class DrawerCategory(val id: String, val title: String, val builtIn: Boolean)

internal fun DrawerCategory.localizedTitle(): String = when (id) {
    "all" -> uiString(R.string.all_apps_2)
    "communication" -> uiString(R.string.communication).replaceFirstChar { it.titlecase() }
    "media" -> uiString(R.string.media).replaceFirstChar { it.titlecase() }
    "games" -> uiString(R.string.games).replaceFirstChar { it.titlecase() }
    "utilities" -> uiString(R.string.utilities).replaceFirstChar { it.titlecase() }
    "hidden" -> uiString(R.string.hidden)
    else -> if (builtIn) uiText(title) else title
}

private fun drawerCategoryIcon(id: String): Int? = when (id) {
    "all" -> R.drawable.drawer_category_all
    "communication" -> R.drawable.drawer_category_communication
    "media" -> R.drawable.drawer_category_media
    "games" -> R.drawable.drawer_category_games
    "utilities" -> R.drawable.drawer_category_utilities
    else -> null
}

@Composable
private fun DrawerCategoryStrip(
    categories: List<DrawerCategory>,
    activeIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val builtInCount = categories.count { it.builtIn && it.id != "hidden" }.coerceAtLeast(1)
    val shape = RoundedCornerShape(24.dp)
    BoxWithConstraints(
        modifier
            .clip(shape)
            .opticalChrome(shape, Color(0xE6202227))
            .selectableGroup()
            .testTag("drawer_category_strip"),
    ) {
        val iconWidth = (maxWidth / builtInCount).coerceIn(48.dp, 68.dp)
        Row(
            Modifier.horizontalScroll(rememberScrollState()).widthIn(min = maxWidth),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            categories.forEachIndexed { index, category ->
                if (category.id == "hidden") return@forEachIndexed
                key(category.id) {
                    val active = activeIndex == index
                    val label = category.localizedTitle()
                    val drawable = drawerCategoryIcon(category.id)
                    val requester = remember { BringIntoViewRequester() }
                    LaunchedEffect(active) {
                        if (active) requester.bringIntoView()
                    }
                    Box(
                        Modifier
                            .size(width = if (drawable == null) 88.dp else iconWidth, height = 48.dp)
                            .bringIntoViewRequester(requester)
                            .selectable(selected = active, role = Role.Tab, onClick = { onSelect(index) })
                            .then(if (drawable != null) Modifier.semantics { contentDescription = label } else Modifier)
                            .testTag("drawer_category_${category.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        val tint = Color.White.copy(alpha = if (active) 1f else .76f)
                        if (drawable != null) {
                            Icon(
                                painter = painterResource(drawable),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = tint
                            )
                        } else {
                            Text(
                                label,
                                modifier = Modifier.padding(horizontal = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (active) {
                            Box(
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 2.dp)
                                    .size(width = 26.dp, height = 2.dp)
                                    .background(Color(0xFF86B7FF), CircleShape)
                            )
                        }
                    }
                }
            }
        }
    }
}

internal object AppDrawerStore {
    const val PREF_KEY = "app_drawer_config_v1"
    const val MAX_CUSTOM_CATEGORIES = 12
    const val MAX_CATEGORY_NAME_LENGTH = 24
    const val MAX_ASSIGNMENTS = 2048
    private const val MAX_CONFIG_CHARS = 512 * 1024
    private val validId = Regex("^[A-Za-z0-9_-]{1,48}$")
    private val builtInCategories = listOf(
        DrawerCategory("communication", AppCategory.COMMUNICATION.title, true),
        DrawerCategory("media", AppCategory.MEDIA.title, true),
        DrawerCategory("games", AppCategory.GAMES.title, true),
        DrawerCategory("utilities", AppCategory.UTILITIES.title, true)
    )

    fun normalize(input: AppDrawerConfig): AppDrawerConfig {
        val usedIds = builtInCategories.mapTo(mutableSetOf()) { it.id }
        val usedNames = builtInCategories.mapTo(mutableSetOf()) { it.title.lowercase(Locale.ROOT) }
        val custom = input.customCategories.asSequence().take(MAX_CUSTOM_CATEGORIES).mapNotNull { row ->
            val id = row.id.trim()
            val name = row.name.trim().take(MAX_CATEGORY_NAME_LENGTH)
            val normalizedName = name.lowercase(Locale.ROOT)
            if (!validId.matches(id) || id == "all" || !usedIds.add(id) || name.isBlank() || !usedNames.add(normalizedName)) null
            else UserDrawerCategory(id, name)
        }.toList()
        val validPageIds = (builtInCategories.map { it.id } + custom.map { it.id }).toSet()
        val order = (input.pageOrder.filter { it in validPageIds }.distinct() + validPageIds.filter { it !in input.pageOrder }).distinct()
        val validAssignmentTargets = validPageIds
        val overrides = input.categoryOverrides.entries.asSequence().take(MAX_ASSIGNMENTS).mapNotNull { (appKey, categoryId) ->
            val key = appKey.trim().substringBefore('/')
            if (key.isBlank() || key.length > 512 || categoryId !in validAssignmentTargets) null else key to categoryId
        }.toMap()
        val customOrder = input.customOrder.asSequence().map { it.trim() }.filter { it.isNotBlank() && it.length <= 512 }.distinct().take(MAX_ASSIGNMENTS).toList()
        return AppDrawerConfig(
            viewMode = input.viewMode,
            density = input.density,
            sortMode = input.sortMode,
            showMostUsed = input.showMostUsed,
            showCategoryButtons = input.showCategoryButtons,
            protectHiddenApps = input.protectHiddenApps,
            customCategories = custom,
            pageOrder = order,
            categoryOverrides = overrides,
            customOrder = customOrder
        )
    }

    fun categories(config: AppDrawerConfig): List<DrawerCategory> {
        val safe = normalize(config)
        val byId = (builtInCategories + safe.customCategories.map { DrawerCategory(it.id, it.name, false) }).associateBy { it.id }
        return listOf(DrawerCategory("all", "All Apps", true)) + safe.pageOrder.mapNotNull(byId::get)
    }

    fun autoCategoryId(app: DeviceApp): String = when (app.appCategory()) {
        AppCategory.COMMUNICATION -> "communication"
        AppCategory.MEDIA -> "media"
        AppCategory.GAMES -> "games"
        AppCategory.UTILITIES -> "utilities"
        AppCategory.ALL -> "utilities"
    }

    fun categoryIdFor(config: AppDrawerConfig, app: DeviceApp): String =
        normalize(config).categoryOverrides[app.key.substringBefore('/')] ?: autoCategoryId(app)

    fun createCategory(config: AppDrawerConfig, rawName: String, id: String = UUID.randomUUID().toString()): AppDrawerConfig {
        val safe = normalize(config)
        val name = rawName.trim()
        require(name.isNotBlank()) { "Enter a name for this category." }
        require(name.length <= MAX_CATEGORY_NAME_LENGTH) { uiFormat(R.string.category_names_can_be_up_to_max_category_name_le_7b09b69c, "MAX_CATEGORY_NAME_LENGTH" to MAX_CATEGORY_NAME_LENGTH) }
        require(safe.customCategories.size < MAX_CUSTOM_CATEGORIES) { uiFormat(R.string.you_can_create_up_to_max_custom_categories_custo_fe373cad, "MAX_CUSTOM_CATEGORIES" to MAX_CUSTOM_CATEGORIES) }
        val allNames = builtInCategories.map { it.title.lowercase(Locale.ROOT) } + safe.customCategories.map { it.name.lowercase(Locale.ROOT) }
        require(name.lowercase(Locale.ROOT) !in allNames) { "That category name is already in use." }
        require(validId.matches(id) && (builtInCategories + safe.customCategories.map { DrawerCategory(it.id, it.name, false) }).none { it.id == id }) { "That category could not be created." }
        return normalize(safe.copy(customCategories = safe.customCategories + UserDrawerCategory(id, name), pageOrder = safe.pageOrder + id))
    }

    fun renameCategory(config: AppDrawerConfig, id: String, rawName: String): AppDrawerConfig {
        val safe = normalize(config)
        require(safe.customCategories.any { it.id == id }) { "Built-in category names cannot be changed." }
        val name = rawName.trim()
        require(name.isNotBlank()) { "Enter a name for this category." }
        require(name.length <= MAX_CATEGORY_NAME_LENGTH) { "Category names can be up to $MAX_CATEGORY_NAME_LENGTH characters." }
        val existing = builtInCategories.map { it.title.lowercase(Locale.ROOT) } + safe.customCategories.filterNot { it.id == id }.map { it.name.lowercase(Locale.ROOT) }
        require(name.lowercase(Locale.ROOT) !in existing) { "That category name is already in use." }
        return normalize(safe.copy(customCategories = safe.customCategories.map { if (it.id == id) it.copy(name = name) else it }))
    }

    fun deleteCategory(config: AppDrawerConfig, id: String): AppDrawerConfig {
        val safe = normalize(config)
        require(safe.customCategories.any { it.id == id }) { "Built-in categories cannot be deleted." }
        return normalize(safe.copy(
            customCategories = safe.customCategories.filterNot { it.id == id },
            pageOrder = safe.pageOrder.filterNot { it == id },
            categoryOverrides = safe.categoryOverrides.filterValues { it != id }
        ))
    }

    fun moveCategory(config: AppDrawerConfig, id: String, targetIndex: Int): AppDrawerConfig {
        val safe = normalize(config)
        val order = safe.pageOrder.toMutableList()
        val oldIndex = order.indexOf(id)
        if (oldIndex < 0) return safe
        val item = order.removeAt(oldIndex)
        order.add(targetIndex.coerceIn(0, order.size), item)
        return normalize(safe.copy(pageOrder = order))
    }

    fun assign(config: AppDrawerConfig, appKeys: Collection<String>, categoryId: String?): AppDrawerConfig {
        val safe = normalize(config)
        val validTargets = (builtInCategories.map { it.id } + safe.customCategories.map { it.id }).toSet()
        require(categoryId == null || categoryId in validTargets) { "Choose an available category." }
        val values = safe.categoryOverrides.toMutableMap()
        appKeys.map { it.substringBefore('/') }.filter { it.isNotBlank() && it.length <= 512 }.distinct().forEach { key ->
            if (categoryId == null) values.remove(key) else values[key] = categoryId
        }
        return normalize(safe.copy(categoryOverrides = values))
    }

    fun encode(config: AppDrawerConfig): String {
        val safe = normalize(config)
        val json = JSONObject()
            .put("view", safe.viewMode.name)
            .put("density", safe.density.name)
            .put("sort", safe.sortMode.name)
            .put("showMostUsed", safe.showMostUsed)
            .put("showCategoryButtons", safe.showCategoryButtons)
            .put("protectHidden", safe.protectHiddenApps)
            .put("custom", JSONArray().apply { safe.customCategories.forEach { put(JSONObject().put("id", it.id).put("name", it.name)) } })
            .put("order", JSONArray(safe.pageOrder))
            .put("overrides", JSONObject().apply { safe.categoryOverrides.forEach { (key, value) -> put(key, value) } })
            .put("customOrder", JSONArray(safe.customOrder))
        return json.toString()
    }

    fun encodeForTransfer(config: AppDrawerConfig): String = encode(config.copy(protectHiddenApps = false))

    fun isValidTransferConfig(raw: String): Boolean = runCatching {
        raw.length <= MAX_CONFIG_CHARS && encodeForTransfer(decode(raw)) == raw
    }.getOrDefault(false)

    fun decode(raw: String?): AppDrawerConfig {
        if (raw.isNullOrBlank() || raw.length > MAX_CONFIG_CHARS) return AppDrawerConfig()
        return runCatching {
            val json = JSONObject(raw)
            val custom = mutableListOf<UserDrawerCategory>()
            json.optJSONArray("custom")?.let { rows -> repeat(rows.length().coerceAtMost(MAX_CUSTOM_CATEGORIES)) { index ->
                val row = rows.optJSONObject(index) ?: return@repeat
                custom += UserDrawerCategory(row.optString("id"), row.optString("name"))
            } }
            val order = mutableListOf<String>()
            json.optJSONArray("order")?.let { rows -> repeat(rows.length().coerceAtMost(MAX_CUSTOM_CATEGORIES + 4)) { index -> rows.optString(index).takeIf(String::isNotBlank)?.let(order::add) } }
            val overrides = linkedMapOf<String, String>()
            json.optJSONObject("overrides")?.let { rows ->
                val keys = rows.keys()
                while (keys.hasNext() && overrides.size < MAX_ASSIGNMENTS) {
                    val key = keys.next()
                    rows.optString(key).takeIf(String::isNotBlank)?.let { overrides[key] = it }
                }
            }
            val customOrder = mutableListOf<String>()
            json.optJSONArray("customOrder")?.let { rows -> repeat(rows.length().coerceAtMost(MAX_ASSIGNMENTS)) { index -> rows.optString(index).takeIf(String::isNotBlank)?.let(customOrder::add) } }
            normalize(AppDrawerConfig(
                viewMode = enumValueOr(json.optString("view"), DrawerViewMode.GRID),
                density = enumValueOr(json.optString("density"), DrawerDensity.COMFORTABLE),
                sortMode = enumValueOr(json.optString("sort"), DrawerSortMode.NAME),
                showMostUsed = json.optBoolean("showMostUsed", false),
            showCategoryButtons = json.optBoolean("showCategoryButtons", true),
                protectHiddenApps = json.optBoolean("protectHidden", true),
                customCategories = custom,
                pageOrder = order,
                categoryOverrides = overrides,
                customOrder = customOrder
            ))
        }.getOrDefault(AppDrawerConfig())
    }

    fun sortApps(
        apps: List<DeviceApp>,
        mode: DrawerSortMode,
        label: (DeviceApp) -> String,
        installTime: Map<String, Long> = emptyMap(),
        foregroundTime: Map<String, Long> = emptyMap(),
        customOrder: List<String> = emptyList()
    ): List<DeviceApp> = when (mode) {
        DrawerSortMode.CUSTOM -> {
            val rank = customOrder.withIndex().associate { it.value to it.index }
            apps.sortedWith(
                compareBy<DeviceApp> { rank[it.key] ?: Int.MAX_VALUE }
                    .thenBy { label(it).trim().lowercase(Locale.ROOT) }
                    .thenBy { it.key }
            )
        }
        DrawerSortMode.NAME -> apps.sortedWith(compareBy<DeviceApp> { label(it).trim().lowercase(Locale.ROOT) }.thenBy { it.key })
        DrawerSortMode.NEWEST -> apps.sortedWith(compareByDescending<DeviceApp> { installTime[it.key.substringBefore('/')] ?: 0L }.thenBy { label(it).trim().lowercase(Locale.ROOT) })
        DrawerSortMode.MOST_USED -> apps.sortedWith(compareByDescending<DeviceApp> { foregroundTime[it.key.substringBefore('/')] ?: 0L }.thenBy { label(it).trim().lowercase(Locale.ROOT) })
    }

    fun recentlyAdded(apps: List<DeviceApp>, installTime: Map<String, Long>, nowMillis: Long, limit: Int = 5): List<DeviceApp> =
        apps.filter { val installed = installTime[it.key.substringBefore('/')] ?: 0L; installed in (nowMillis - 7L * 24 * 60 * 60 * 1000)..nowMillis }
            .distinctBy { it.key.substringBefore('/') }
            .sortedByDescending { installTime[it.key.substringBefore('/')] ?: 0L }
            .take(limit.coerceAtLeast(0))

    fun mostUsed(apps: List<DeviceApp>, foregroundTime: Map<String, Long>, limit: Int = 5): List<DeviceApp> =
        apps.filter { (foregroundTime[it.key.substringBefore('/')] ?: 0L) > 0L }
            .distinctBy { it.key.substringBefore('/') }
            .sortedByDescending { foregroundTime[it.key.substringBefore('/')] ?: 0L }
            .take(limit.coerceAtLeast(0))

    private inline fun <reified T : Enum<T>> enumValueOr(raw: String, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == raw } ?: fallback
}

internal fun MainActivity.drawerConfigChanged(transform: (AppDrawerConfig) -> AppDrawerConfig) {
    val next = AppDrawerStore.normalize(transform(drawerConfig))
    drawerConfig = next
    getSharedPreferences("launcher", Context.MODE_PRIVATE).edit().putString(AppDrawerStore.PREF_KEY, AppDrawerStore.encode(next)).apply()
}

internal fun MainActivity.refreshDrawerConfig() {
    drawerConfig = AppDrawerStore.decode(getSharedPreferences("launcher", Context.MODE_PRIVATE).getString(AppDrawerStore.PREF_KEY, null))
}

internal fun MainActivity.drawerInstalledTimes(appSnapshot: List<DeviceApp>): Map<String, Long> {
    val pm = packageManager
    return appSnapshot.asSequence().map { it.key.substringBefore('/') }.distinct().mapNotNull { packageName ->
        runCatching {
            val info = if (Build.VERSION.SDK_INT >= 33) pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0)) else @Suppress("DEPRECATION") pm.getPackageInfo(packageName, 0)
            packageName to info.firstInstallTime
        }.getOrNull()
    }.toMap()
}

internal suspend fun MainActivity.drawerForegroundTimes(appSnapshot: List<DeviceApp>): Map<String, Long> = withContext(Dispatchers.IO) {
    if (!drawerConfig.showMostUsed || !hasUsageAccess()) return@withContext emptyMap()
    val manager = getSystemService(Context.USAGE_STATS_SERVICE) as? android.app.usage.UsageStatsManager ?: return@withContext emptyMap()
    val packages = appSnapshot.mapTo(mutableSetOf()) { it.key.substringBefore('/') }
    val now = System.currentTimeMillis()
    runCatching {
        manager.queryAndAggregateUsageStats(now - 7L * 24 * 60 * 60 * 1000, now)
            .filterKeys { it in packages }
            .mapValues { it.value.totalTimeInForeground.coerceAtLeast(0L) }
    }.getOrDefault(emptyMap())
}

internal fun drawerAlphabetLetter(label: String): Char =
    label.trimStart().firstOrNull()?.uppercaseChar()?.takeIf(Char::isLetter) ?: '#'

internal fun drawerAlphabetTargets(entries: Sequence<Pair<String, Int>>): Map<Char, Int> =
    buildMap<Char, Int> {
        entries.forEach { (label, target) -> putIfAbsent(drawerAlphabetLetter(label), target) }
    }.toSortedMap(compareBy { if (it == '#') Int.MAX_VALUE else it.code })

private data class DrawerAlphabetIndex(
    val letters: List<Char>,
    val currentLetter: Char?,
    val onSelect: (Char) -> Unit
)

private data class DrawerListLetterJump(
    val letter: Char,
    val firstVisibleIndex: Int,
    val scrollOffset: Int
)

private data class DrawerUnifiedPage(
    val category: DrawerCategory,
    val categoryIndex: Int,
    val pageInCategory: Int,
    val items: List<Pair<DeviceApp, Boolean>> = emptyList(),
    val isHiddenLocked: Boolean = false,
    val isListMode: Boolean = false
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Drawer(
    a: MainActivity,
    isOpen: Boolean,
    onBack: () -> Unit,
    onLaunch: (DeviceApp) -> Unit,
    onHold: (DeviceApp) -> Unit,
    onSearchEverything: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onDrawerDrag: (Float) -> Unit,
    onDrawerDragEnd: () -> Unit,
    kabirApps: List<DeviceApp> = emptyList(),
    onKabirApp: (DeviceApp) -> Unit = onLaunch,
    onKabirHold: (DeviceApp) -> Unit = onHold,
    installedApps: List<DeviceApp> = a.apps
) {
    val config = a.drawerConfig
    val compactDrawerText = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 450 || androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.6f
    val kabirDrawerApps = kabirApps
    val kabirDrawerKeys = remember(kabirDrawerApps) { kabirDrawerApps.mapTo(hashSetOf()) { it.key } }
    val allApps = installedApps.filter { it.key !in a.hiddenApps && it.key !in kabirDrawerKeys }
    val customizations = a.appCustomizations.toMap()
    val labels: (DeviceApp) -> String = remember(a, customizations) {
        { app -> a.appLabel(app) }
    }
    val categoryRows = remember(config.customCategories, config.pageOrder) {
        AppDrawerStore.categories(config) + DrawerCategory("hidden", "Hidden", false)
    }
    val scope = rememberCoroutineScope()
    var search by rememberSaveable { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    var libraryFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var showCategoryManager by rememberSaveable { mutableStateOf(false) }
    var drawerActionsExpanded by remember { mutableStateOf(false) }
    var selecting by rememberSaveable { mutableStateOf(false) }
    var selectedApps by remember { mutableStateOf<Set<String>>(emptySet()) }
    var categoryPicker by remember { mutableStateOf(false) }
    val hiddenBioRequired = a.canAuthenticateHiddenApps()
    var hiddenUnlocked by remember { mutableStateOf(!hiddenBioRequired) }
    var usageTimes by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var installTimes by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var usageReady by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(isOpen, a.accessVersion, installedApps, config.showMostUsed) {
        if (!isOpen) return@LaunchedEffect
        val snapshot = installedApps.toList()
        installTimes = withContext(Dispatchers.IO) { a.drawerInstalledTimes(snapshot) }
        usageReady = false
        usageTimes = if (config.showMostUsed && a.hasUsageAccess()) a.drawerForegroundTimes(snapshot) else emptyMap()
        usageReady = true
    }
    if (!isOpen) {
        LaunchedEffect(Unit) {
            hiddenUnlocked = !a.canAuthenticateHiddenApps()
            search = ""
            searchFocused = false
            libraryFolderId = null
            selecting = false
            selectedApps = emptySet()
            showCategoryManager = false
            drawerActionsExpanded = false
            categoryPicker = false
        }
        // End the pager and its per-category list positions with the visible session.
        return
    }

    val useLibrary = config.viewMode == DrawerViewMode.LIBRARY && !selecting
    val libraryScroll = rememberLazyGridState()
    val visibleKabir = kabirDrawerApps.filterNot { it.key in a.hiddenApps }
    val usageSuggestions = remember(allApps, usageTimes, config.showMostUsed) {
        if (config.showMostUsed) AppDrawerStore.mostUsed(allApps, usageTimes, limit = 7).map { it.key } else emptyList()
    }
    val suggestionKeys = usageSuggestions + a.recentApps.toList() + a.dock.toList() +
        a.items.filter { it.kind == "app" }.map { it.key }
    val folders = remember(useLibrary, allApps, visibleKabir, suggestionKeys, config, installTimes, usageTimes, customizations) {
        if (useLibrary) appLibraryFolders(allApps + visibleKabir, emptySet(), config, a::appLabel, suggestionKeys, installTimes, usageTimes)
        else emptyList()
    }
    val hiddenApps = if (useLibrary && libraryFolderId == LIBRARY_HIDDEN && hiddenUnlocked) {
        (installedApps + kabirDrawerApps).filter { it.key in a.hiddenApps }.distinctBy { it.key }
    } else emptyList()
    LaunchedEffect(useLibrary, folders, libraryFolderId) {
        if (libraryFolderId != LIBRARY_HIDDEN && folders.none { it.id == libraryFolderId }) libraryFolderId = null
    }
    fun closeLibraryFolder() {
        libraryFolderId = null
        if (hiddenBioRequired) hiddenUnlocked = false
    }
    BackHandler(enabled = useLibrary && libraryFolderId != null && !searchFocused && !showCategoryManager && !categoryPicker) {
        closeLibraryFolder()
    }
    val columns = 4
    val compactHeight = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 450
    val rows = if (compactHeight) 3 else 5
    val gridRowGap = drawerGridRowGap(compactHeight, a.largeTouchTargets)
    val pageSize = columns * rows
    val iconSize = when (config.density) { DrawerDensity.COMPACT -> 42.dp; DrawerDensity.COMFORTABLE -> 54.dp; DrawerDensity.LARGE -> 58.dp }

    val unifiedPages = remember(
        categoryRows, allApps, installedApps, a.hiddenApps.toList(), kabirDrawerApps, kabirDrawerKeys,
        config, installTimes, usageTimes, hiddenUnlocked, selecting, pageSize, useLibrary, labels
    ) {
        if (useLibrary) emptyList() else buildList {
            categoryRows.forEachIndexed { catIdx, category ->
                when {
                    category.id == "hidden" && hiddenBioRequired && !hiddenUnlocked -> {
                        add(DrawerUnifiedPage(category, catIdx, 0, isHiddenLocked = true))
                    }
                    config.viewMode == DrawerViewMode.LIST -> {
                        add(DrawerUnifiedPage(category, catIdx, 0, isListMode = true))
                    }
                    category.id == "hidden" -> {
                        val hiddenRegular = installedApps.filter { it.key in a.hiddenApps && it.key !in kabirDrawerKeys }
                        val hiddenKabir = kabirDrawerApps.filter { it.key in a.hiddenApps }
                        val sortedHidden = AppDrawerStore.sortApps(hiddenRegular, config.sortMode, a::appLabel, installTimes, usageTimes, config.customOrder)
                        val combined = hiddenKabir.map { it to true } + sortedHidden.map { it to false }
                        val chunks = combined.chunked(pageSize).ifEmpty { listOf(emptyList()) }
                        chunks.forEachIndexed { subIdx, chunk ->
                            add(DrawerUnifiedPage(category, catIdx, subIdx, items = chunk))
                        }
                    }
                    else -> {
                        val catRegular = sortedAppsForCategory(category.id, "", allApps, config, installTimes, usageTimes, a)
                        val catKabir = if (!selecting) kabirDrawerApps.filter {
                            it.key !in a.hiddenApps && (category.id == "all" || AppDrawerStore.categoryIdFor(config, it) == category.id)
                        } else emptyList()
                        val regularItems = catRegular.map { it to false }
                        val kabirItems = catKabir.map { it to true }
                        val combined = if (category.id == "all") regularItems + kabirItems else kabirItems + regularItems
                        val chunks = combined.chunked(pageSize).ifEmpty { listOf(emptyList()) }
                        chunks.forEachIndexed { subIdx, chunk ->
                            add(DrawerUnifiedPage(category, catIdx, subIdx, items = chunk))
                        }
                    }
                }
            }
        }
    }
    val categoryStartPage = remember(unifiedPages) {
        buildMap {
            unifiedPages.forEachIndexed { index, page ->
                putIfAbsent(page.category.id, index)
            }
        }
    }
    val pager = rememberPagerState(initialPage = 0, pageCount = { unifiedPages.size.coerceAtLeast(1) })
    val activeDrawerPage = unifiedPages.getOrNull(pager.currentPage)
    val activeCategoryId = activeDrawerPage?.category?.id
    val activeCategoryIndex = activeDrawerPage?.categoryIndex ?: 0
    val query = search.trim()
    val listAlphabetIndex = remember(activeCategoryId, config.viewMode, query.isBlank(), selecting) {
        mutableStateOf<DrawerAlphabetIndex?>(null)
    }
    val gridAlphabetTargets = remember(unifiedPages, activeCategoryId, labels) {
        drawerAlphabetTargets(
            unifiedPages.asSequence().withIndex()
                .filter { it.value.category.id == activeCategoryId }
                .flatMap { (page, group) ->
                    group.items.asSequence().filterNot { it.second }.map { (app, _) -> labels(app) to page }
                }
        )
    }
    var gridLetterJump by remember(activeCategoryId) { mutableStateOf<Pair<Int, Char>?>(null) }
    LaunchedEffect(pager.settledPage, gridAlphabetTargets) {
        val (page, letter) = gridLetterJump ?: return@LaunchedEffect
        if (page != pager.settledPage || gridAlphabetTargets[letter] != page) {
            gridLetterJump = null
        }
    }

    LaunchedEffect(pager.currentPage) {
        val pageKey = unifiedPages.getOrNull(pager.currentPage)?.category?.id ?: return@LaunchedEffect
        if (pageKey != "hidden") {
            if (hiddenBioRequired) hiddenUnlocked = false
        }
    }
    LaunchedEffect(hiddenBioRequired) {
        if (hiddenBioRequired) {
            hiddenUnlocked = false
            if (unifiedPages.getOrNull(pager.currentPage)?.category?.id == "hidden") pager.scrollToPage(0)
        } else hiddenUnlocked = true
    }
    LaunchedEffect(unifiedPages.size) {
        if (pager.currentPage >= unifiedPages.size) pager.scrollToPage((unifiedPages.size - 1).coerceAtLeast(0))
    }

    fun submitSearch() {
        if (query.isBlank()) return
        keyboard?.hide()
        focusManager.clearFocus()
        onSearchEverything(query)
    }
    val mostUsedApps = remember(allApps, usageTimes) { if (config.showMostUsed && a.hasUsageAccess()) AppDrawerStore.mostUsed(allApps, usageTimes) else emptyList() }

    fun goToCategoryPage(targetPage: Int) {
        if (a.reducedMotion) pager.requestScrollToPage(targetPage)
        else scope.launch { pager.animateScrollToPage(targetPage) }
    }

    fun selectCategoryPage(categoryIndex: Int) {
        val row = categoryRows.getOrNull(categoryIndex) ?: return
        val targetPage = categoryStartPage[row.id] ?: 0
        if (row.id == "hidden" && hiddenBioRequired && !hiddenUnlocked) {
            a.authenticateHiddenApps { success ->
                if (success) {
                    hiddenUnlocked = true
                    goToCategoryPage(targetPage)
                } else a.message(uiString(R.string.hidden_apps_stayed_locked))
            }
        } else {
            goToCategoryPage(targetPage)
        }
    }

    val actions: @Composable () -> Unit = {
        Box {
            IconButton(
                onClick = { drawerActionsExpanded = true },
                modifier = Modifier.size(48.dp).testTag("drawer_actions")
                    .semantics { contentDescription = uiString(R.string.app_drawer_actions) },
            ) { MoreVertGlyph(color = Color.White, size = 20.dp) }
            GlassDropdownMenu(expanded = drawerActionsExpanded, onDismissRequest = { drawerActionsExpanded = false }) {
                DrawerViewMode.entries.forEach { mode ->
                    val current = mode == config.viewMode
                    DropdownMenuItem(
                        text = { Text(uiString(mode.labelRes), fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal) },
                        modifier = Modifier.semantics { selected = current }.testTag("drawer_layout_${mode.name.lowercase(Locale.ROOT)}"),
                        onClick = {
                            drawerActionsExpanded = false
                            search = ""
                            closeLibraryFolder()
                            a.drawerConfigChanged { it.copy(viewMode = mode) }
                        }
                    )
                }
                HorizontalDivider()
                if (useLibrary) DropdownMenuItem(
                    text = { Text(uiString(R.string.hidden_apps)) },
                    onClick = { drawerActionsExpanded = false; libraryFolderId = LIBRARY_HIDDEN }
                )
                DropdownMenuItem(
                    text = { Text(if (config.sortMode == DrawerSortMode.NEWEST) uiString(R.string.sort_a_to_z) else uiString(R.string.sort_recently_added_first)) },
                    onClick = {
                        drawerActionsExpanded = false
                        a.drawerConfigChanged { it.copy(sortMode = if (it.sortMode == DrawerSortMode.NEWEST) DrawerSortMode.NAME else DrawerSortMode.NEWEST) }
                    }
                )
                DropdownMenuItem(text = { Text(uiString(R.string.organize_categories)) }, onClick = { drawerActionsExpanded = false; showCategoryManager = true })
                DropdownMenuItem(text = { Text(uiString(R.string.select_apps)) }, onClick = { drawerActionsExpanded = false; selecting = true; selectedApps = emptySet() })
                DropdownMenuItem(text = { Text(uiString(R.string.app_drawer_settings)) }, onClick = { drawerActionsExpanded = false; onOpenSettings() })
            }
        }
    }
    val searchField: @Composable () -> Unit = {
        val libraryPrompt = useLibrary && !searchFocused && search.isEmpty()
        BasicTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier
                .launcherSearchPill(useLibrary || searchFocused || search.isNotEmpty(), searchFocused, a.highContrast, a.reducedMotion)
                .heightIn(min = 58.dp)
                .onFocusChanged { searchFocused = it.isFocused }
                .semantics { contentDescription = uiString(R.string.search_apps) }
                .testTag("drawer_search"),
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
            cursorBrush = SolidColor(KabirDesign.chromeAccent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(start = 18.dp, end = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (libraryPrompt) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterStart) { innerTextField() }
                            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconSearch(color = Color.White.copy(alpha = .88f))
                                Text(uiString(R.string.app_library), modifier = Modifier.clearAndSetSemantics { },
                                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                                    color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    } else {
                        IconSearch(color = Color.White.copy(alpha = 0.78f))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (search.isEmpty()) {
                                Text(
                                    uiString(R.string.search),
                                    modifier = Modifier.clearAndSetSemantics {},
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color.White.copy(alpha = 0.72f),
                                    maxLines = 1
                                )
                            }
                            innerTextField()
                        }
                        if (query.isNotEmpty()) {
                            val clear = Modifier.size(48.dp).testTag("drawer_search_clear")
                                .semantics { contentDescription = uiString(R.string.clear_app_search) }
                            if (useLibrary) {
                                // Keep Clear inside the field without a second glass ring.
                                androidx.compose.material3.IconButton(onClick = { search = "" }, modifier = clear) {
                                    CloseGlyph(color = Color.White.copy(alpha = .87f), size = 16.dp)
                                }
                            } else PineGlassIconButton(onClick = { search = "" }, modifier = clear) {
                                CloseGlyph(color = Color.White.copy(alpha = .85f), size = 14.dp)
                            }
                        }
                    }
                }
            }
        )
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        if (useLibrary) AppLibraryBackdrop()
        Column(
        Modifier.then(if (useLibrary) Modifier.widthIn(max = 540.dp) else Modifier)
            .fillMaxSize().systemBarsPadding().imePadding().padding(top = 4.dp, bottom = 6.dp)
    ) {
        if (useLibrary) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { searchField() }
                if (query.isBlank() && !searchFocused && libraryFolderId == null) actions()
                else PineGlassIconButton(
                    onClick = {
                        if (searchFocused || search.isNotBlank()) {
                            keyboard?.hide()
                            focusManager.clearFocus()
                            search = ""
                        } else closeLibraryFolder()
                    },
                    modifier = Modifier.size(48.dp).semantics {
                        contentDescription = uiString(R.string.back)
                    }.testTag("app_library_close")
                ) {
                    Chevron(
                        back = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Ltr,
                        color = Color.White
                    )
                }
            }
        }
        if (selecting) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    uiFormat(R.string.drawer_selected_count, "count" to selectedApps.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = .9f),
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
                TextButton(onClick = { selecting = false; selectedApps = emptySet() }) { Text(uiString(R.string.cancel), color = Color.White) }
            }
        }

        if (!useLibrary && !selecting && query.isBlank()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (config.showCategoryButtons && categoryRows.count { it.id != "hidden" } > 1) {
                    DrawerCategoryStrip(
                        categories = categoryRows,
                        activeIndex = activeCategoryIndex,
                        onSelect = ::selectCategoryPage,
                        modifier = Modifier.weight(1f)
                    )
                } else Spacer(Modifier.weight(1f))
                val alphabetIndex = if (activeDrawerPage?.isListMode == true) listAlphabetIndex.value else {
                    val visibleLetter = activeDrawerPage?.items?.firstOrNull { !it.second }
                        ?.let { drawerAlphabetLetter(labels(it.first)) }
                    DrawerAlphabetIndex(
                        letters = gridAlphabetTargets.keys.toList(),
                        currentLetter = gridLetterJump?.takeIf { (page, letter) ->
                            page == pager.currentPage && page == gridAlphabetTargets[letter]
                        }?.second ?: visibleLetter,
                        onSelect = { letter ->
                            gridAlphabetTargets[letter]?.let { target ->
                                gridLetterJump = target to letter
                                goToCategoryPage(target)
                            }
                        }
                    )
                }
                if (!searchFocused && alphabetIndex != null && alphabetIndex.letters.size > 1) {
                    key(activeCategoryId, config.viewMode) { DrawerAlphabetNavigator(alphabetIndex) }
                }
                actions()
            }
        }

        if (query.isNotBlank() || (useLibrary && searchFocused)) {
            Box(Modifier.weight(1f).fillMaxWidth().testTag("drawer_pages")) {
                DrawerAppList(
                    apps = sortedAppsForCategory("all", query, allApps, config, installTimes, usageTimes, a),
                    kabirApps = if (!selecting) kabirDrawerApps.filter {
                        it.key !in a.hiddenApps && (a.appLabel(it).contains(query, true) || "KabirUI".contains(query, true))
                    } else emptyList(),
                    onKabirLaunch = onKabirApp,
                    config = if (useLibrary) config.copy(viewMode = DrawerViewMode.LIST, sortMode = DrawerSortMode.NAME) else config,
                    labels = a::appLabel,
                    installTimes = installTimes,
                    usageTimes = usageTimes,
                    title = "",
                    emptyText = "No apps match this search.",
                    showShelves = false,
                    showKabirHeading = false,
                    selecting = selecting,
                    selectedApps = selectedApps,
                    onToggleSelection = { key -> selectedApps = if (key in selectedApps) selectedApps - key else selectedApps + key },
                    onLaunch = { app -> if (selecting) selectedApps = if (app.key in selectedApps) selectedApps - app.key else selectedApps + app.key else onLaunch(app) },
                    onHold = { app -> if (!selecting) onHold(app) },
                    onKabirHold = onKabirHold,
                    isSearching = true,
                    isActivePage = true,
                    isOpen = isOpen,
                    reducedMotion = a.reducedMotion,
                    onDrawerDrag = onDrawerDrag,
                    onDrawerDragEnd = onDrawerDragEnd
                )
            }
        } else if (useLibrary) {
            AnimatedContent(
                targetState = libraryFolderId,
                modifier = Modifier.weight(1f).fillMaxWidth().testTag("drawer_pages"),
                transitionSpec = {
                    if (a.reducedMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                    else (fadeIn(tween(180)) + scaleIn(tween(215, easing = FastOutSlowInEasing), initialScale = .96f)) togetherWith
                        (fadeOut(tween(115)) + scaleOut(tween(155), targetScale = .98f))
                },
                label = "app library folder",
            ) { target ->
                val folder = folders.firstOrNull { it.id == target }
                if (target == null) {
                    AppLibraryFolders(a, folders, libraryScroll,
                        modifier = Modifier.fillMaxSize(),
                        onOpen = { libraryFolderId = it.id },
                        onLaunch = { if (it.key in kabirDrawerKeys) onKabirApp(it) else onLaunch(it) },
                        onHold = { if (it.key in kabirDrawerKeys) onKabirHold(it) else onHold(it) })
                } else if (target == LIBRARY_HIDDEN && hiddenBioRequired && !hiddenUnlocked) {
                    HiddenAppsLocked(onUnlock = {
                        a.authenticateHiddenApps { success ->
                            if (success && libraryFolderId == LIBRARY_HIDDEN) hiddenUnlocked = true
                            else if (!success) a.message(uiString(R.string.hidden_apps_stayed_locked))
                        }
                    })
                } else if (folder != null || target == LIBRARY_HIDDEN) {
                    Column(Modifier.fillMaxSize().testTag("app_library_open_folder")) {
                        val title = folder?.localizedLibraryTitle() ?: uiString(R.string.hidden_apps)
                        Text(title, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold,
                            color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val entries = folder?.apps ?: hiddenApps
                        DrawerAppList(
                            apps = entries.filterNot { it.key in kabirDrawerKeys },
                            kabirApps = entries.filter { it.key in kabirDrawerKeys },
                            onKabirLaunch = onKabirApp, onKabirHold = onKabirHold,
                            config = when (target) {
                                LIBRARY_SUGGESTIONS -> config.copy(sortMode = DrawerSortMode.CUSTOM, customOrder = entries.map { it.key })
                                LIBRARY_RECENT_INSTALLS -> config.copy(sortMode = DrawerSortMode.NEWEST)
                                else -> config
                            },
                            labels = a::appLabel, installTimes = installTimes, usageTimes = usageTimes,
                            title = "", emptyText = if (target == LIBRARY_HIDDEN) "No hidden apps." else "No apps in this category yet.",
                            showShelves = false, showKabirHeading = false,
                            selecting = false, selectedApps = emptySet(), onToggleSelection = {},
                            onLaunch = onLaunch, onHold = onHold, isSearching = true, isOpen = true, reducedMotion = a.reducedMotion
                        )
                    }
                }
            }
        } else {
            HorizontalPager(
                state = pager,
                beyondViewportPageCount = 1,
                modifier = Modifier.weight(1f).fillMaxWidth().testTag("drawer_pages"),
                userScrollEnabled = !selecting && !showCategoryManager && !categoryPicker,
                key = { page ->
                    val p = unifiedPages.getOrNull(page)
                    if (p != null) "${p.category.id}_${p.pageInCategory}" else "drawer_page_$page"
                }
            ) { page ->
                val pageData = unifiedPages.getOrNull(page) ?: return@HorizontalPager
                when {
                    pageData.isHiddenLocked -> HiddenAppsLocked(onUnlock = {
                        a.authenticateHiddenApps { success ->
                            if (success) hiddenUnlocked = true
                            else a.message(uiString(R.string.hidden_apps_stayed_locked))
                        }
                    })
                    pageData.isListMode -> DrawerAppList(
                        apps = if (pageData.category.id == "hidden") installedApps.filter { it.key in a.hiddenApps && it.key !in kabirDrawerKeys }
                        else sortedAppsForCategory(pageData.category.id, "", allApps, config, installTimes, usageTimes, a),
                        kabirApps = if (pageData.category.id == "hidden") kabirDrawerApps.filter { it.key in a.hiddenApps }
                        else if (!selecting) kabirDrawerApps.filter { it.key !in a.hiddenApps && (pageData.category.id == "all" || AppDrawerStore.categoryIdFor(config, it) == pageData.category.id) }
                        else emptyList(),
                        onKabirLaunch = onKabirApp,
                        onKabirHold = onKabirHold,
                        config = config,
                        labels = labels,
                        installTimes = installTimes,
                        usageTimes = usageTimes,
                        title = if (pageData.category.id == "hidden") (if (compactDrawerText) "Hidden apps" else "Hidden apps stay out of your regular app list.") else "",
                        emptyText = if (pageData.category.id == "hidden") "No hidden apps." else "No apps in this category yet.",
                        showShelves = false,
                        showKabirHeading = pageData.category.id == "all",
                        showKabirAfterRegular = pageData.category.id == "all",
                        mostUsed = mostUsedApps,
                        usageEnabled = config.showMostUsed,
                        usageAccess = a.hasUsageAccess(),
                        usageReady = usageReady,
                        selecting = selecting,
                        selectedApps = selectedApps,
                        onToggleSelection = { key -> selectedApps = if (key in selectedApps) selectedApps - key else selectedApps + key },
                        onEnableUsage = { a.open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                        onLaunch = { app -> if (selecting) selectedApps = if (app.key in selectedApps) selectedApps - app.key else selectedApps + app.key else onLaunch(app) },
                        onHold = { app -> if (!selecting) onHold(app) },
                        isSearching = false,
                        isActivePage = page == pager.currentPage,
                        isOpen = isOpen,
                        onAlphabetIndex = if (!selecting) { index -> listAlphabetIndex.value = index } else null,
                        reducedMotion = a.reducedMotion,
                        onDrawerDrag = onDrawerDrag,
                        onDrawerDragEnd = onDrawerDragEnd
                    )
                    else -> {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .testTag("drawer_grid")
                                .pointerInput(onDrawerDrag, onDrawerDragEnd) {
                                    var verticalDragActive = false
                                    detectVerticalDragGestures(
                                        onDragStart = { verticalDragActive = true },
                                        onVerticalDrag = { change, amount ->
                                            change.consume()
                                            onDrawerDrag(amount)
                                        },
                                        onDragEnd = {
                                            if (verticalDragActive) {
                                                verticalDragActive = false
                                                onDrawerDragEnd()
                                            }
                                        },
                                        onDragCancel = {
                                            if (verticalDragActive) {
                                                verticalDragActive = false
                                                onDrawerDragEnd()
                                            }
                                        }
                                    )
                                }
                        ) {
                            if (pageData.items.isEmpty()) {
                                Box(
                                    Modifier.fillMaxSize().padding(horizontal = drawerGridGutter, vertical = drawerGridVerticalInset),
                                    contentAlignment = Alignment.Center
                                ) {
                                    DrawerEmptyState(if (pageData.category.id == "hidden") "No hidden apps." else "No apps in this category yet.")
                                }
                            } else {
                                Column(
                                    Modifier.fillMaxSize().padding(horizontal = drawerGridGutter, vertical = drawerGridVerticalInset),
                                    verticalArrangement = Arrangement.spacedBy(gridRowGap)
                                ) {
                                    repeat(rows) { row ->
                                        Row(
                                            Modifier.weight(1f).fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(drawerGridColumnGap)
                                        ) {
                                            repeat(columns) { col ->
                                                val entry = pageData.items.getOrNull(row * columns + col)
                                                if (entry != null) {
                                                    val (app, isKabir) = entry
                                                    DrawerAppTile(
                                                        app = app,
                                                        label = a.appLabel(app),
                                                        iconSize = iconSize,
                                                        selected = app.key in selectedApps,
                                                        selecting = selecting,
                                                        onLaunch = {
                                                            if (selecting) selectedApps = if (app.key in selectedApps) selectedApps - app.key else selectedApps + app.key
                                                            else if (isKabir) onKabirApp(app)
                                                            else onLaunch(app)
                                                        },
                                                        onHold = {
                                                            if (!selecting) {
                                                                if (isKabir) onKabirHold(app) else onHold(app)
                                                            }
                                                        },
                                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                                        fillCell = true
                                                    )
                                                } else {
                                                    Spacer(Modifier.weight(1f).fillMaxHeight())
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selecting) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PineGlassButton(onClick = { categoryPicker = true }, enabled = selectedApps.isNotEmpty(), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(uiString(R.string.move_to_category)) }
                PineGlassSecondaryButton(onClick = {
                    a.hiddenApps.addAll(selectedApps.filterNot { it in a.hiddenApps }); a.save()
                    selectedApps = emptySet(); selecting = false
                    a.message(uiString(R.string.selected_apps_hidden))
                }, enabled = selectedApps.isNotEmpty(), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(uiString(R.string.hide_selected)) }
            }
        } else {
            if (!useLibrary && query.isBlank() && !searchFocused) {
                val visiblePageCount = unifiedPages.count { it.category.id != "hidden" }.coerceAtLeast(1)
                val isHiddenPage = unifiedPages.getOrNull(pager.currentPage)?.category?.id == "hidden"
                KabirPageIndicators(
                    count = visiblePageCount,
                    selected = if (isHiddenPage) -1 else pager.currentPage.coerceIn(0, visiblePageCount - 1),
                    accent = Color.White,
                    onSelect = { pageIndex ->
                        scope.launch {
                            if (a.reducedMotion) pager.scrollToPage(pageIndex) else pager.animateScrollToPage(pageIndex)
                        }
                    },
                    reducedMotion = a.reducedMotion,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 4.dp).testTag("drawer_page_indicators"),
                    roundDots = true
                )
            }

            if (query.isNotBlank()) {
                PineGlassSecondaryButton(
                    onClick = ::submitSearch,
                    modifier = Modifier.align(Alignment.End).padding(horizontal = 16.dp).padding(bottom = 4.dp)
                        .heightIn(min = 48.dp).testTag("drawer_search_everything")
                ) { Text(uiString(R.string.search_everything), fontWeight = FontWeight.Medium) }
            }

            if (!useLibrary) Box(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
                contentAlignment = Alignment.Center
            ) { searchField() }
        }
    }

    }

    if (categoryPicker) {
        AlertDialog(
            onDismissRequest = { categoryPicker = false },
            title = { Text(uiFormat(R.string.drawer_move_apps_count, "count" to selectedApps.size)) },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    AppDrawerStore.categories(config).filter { it.id != "all" }.forEach { row ->
                        TextButton(onClick = {
                            a.drawerConfigChanged { AppDrawerStore.assign(it, selectedApps, row.id) }
                            categoryPicker = false; selecting = false; selectedApps = emptySet()
                            a.message(uiFormat(R.string.drawer_apps_moved_to_category, "name" to row.localizedTitle()))
                        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(row.localizedTitle(), modifier = Modifier.fillMaxWidth()) }
                    }
                    TextButton(onClick = {
                        a.drawerConfigChanged { AppDrawerStore.assign(it, selectedApps, null) }
                        categoryPicker = false; selecting = false; selectedApps = emptySet()
                        a.message(uiString(R.string.apps_returned_to_their_automatic_categories))
                    }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(uiString(R.string.automatic_category), modifier = Modifier.fillMaxWidth()) }
                }
            },
            confirmButton = { PineGlassButton(onClick = { categoryPicker = false }) { Text(uiString(R.string.cancel)) } }
        )
    }
    if (showCategoryManager) DrawerCategoryManager(a, onClose = { showCategoryManager = false })
}

@Composable
private fun DrawerCategoryGlyph(categoryId: String, color: Color) {
    val iconMod = Modifier.size(16.dp)
    when (categoryId) {
        "all" -> IconAllAppsCategory(color = color, modifier = iconMod)
        "communication" -> IconChatCategory(color = color, modifier = iconMod)
        "media" -> IconMediaCategory(color = color, modifier = iconMod)
        "games" -> IconGamesCategory(color = color, modifier = iconMod)
        "utilities" -> IconUtilsCategory(color = color, modifier = iconMod)
        "hidden" -> IconEyeHidden(color = color, isHidden = true, modifier = iconMod)
    }
}

private fun sortedAppsForCategory(
    categoryId: String,
    query: String,
    apps: List<DeviceApp>,
    config: AppDrawerConfig,
    installTimes: Map<String, Long>,
    usageTimes: Map<String, Long>,
    a: MainActivity
): List<DeviceApp> {
    val visible = if (categoryId == "all") apps else apps.filter { AppDrawerStore.categoryIdFor(config, it) == categoryId }
    val matching = if (query.isBlank()) visible else visible.filter { it.label.contains(query, true) || a.appLabel(it).contains(query, true) }
    val mode = if (config.sortMode == DrawerSortMode.MOST_USED && (!config.showMostUsed || !a.hasUsageAccess())) DrawerSortMode.NAME else config.sortMode
    return AppDrawerStore.sortApps(matching, mode, a::appLabel, installTimes, usageTimes, config.customOrder)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerAppList(
    apps: List<DeviceApp>, config: AppDrawerConfig, labels: (DeviceApp) -> String,
    installTimes: Map<String, Long>, usageTimes: Map<String, Long>, title: String,
    emptyText: String = "No apps match this search.",
    showShelves: Boolean, mostUsed: List<DeviceApp> = emptyList(),
    usageEnabled: Boolean = false, usageAccess: Boolean = false, usageReady: Boolean = true,
    selecting: Boolean, reordering: Boolean = false, selectedApps: Set<String>, onToggleSelection: (String) -> Unit,
    onEnableUsage: () -> Unit = {}, onLaunch: (DeviceApp) -> Unit, onHold: (DeviceApp) -> Unit,
    kabirApps: List<DeviceApp> = emptyList(),
    showKabirHeading: Boolean = true,
    showKabirAfterRegular: Boolean = false,
    onKabirLaunch: (DeviceApp) -> Unit = onLaunch,
    onKabirHold: (DeviceApp) -> Unit = onHold,
    onCommitOrder: (List<String>) -> Unit = {},
    isSearching: Boolean = false,
    isActivePage: Boolean = true,
    isOpen: Boolean = true,
    reducedMotion: Boolean = false,
    onDrawerDrag: (Float) -> Unit = {},
    onDrawerDragEnd: () -> Unit = {},
    onAlphabetIndex: ((DrawerAlphabetIndex) -> Unit)? = null,
    onPagedStateChanged: (currentPage: Int, pageCount: Int, onSelectPage: (Int) -> Unit) -> Unit = { _, _, _ -> }
) {
    val largeTouchTargets = (androidx.activity.compose.LocalActivity.current as? MainActivity)?.largeTouchTargets == true
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    val iconSize = when (config.density) { DrawerDensity.COMPACT -> 42.dp; DrawerDensity.COMFORTABLE -> 50.dp; DrawerDensity.LARGE -> 56.dp }
    val isList = config.viewMode == DrawerViewMode.LIST
    val sorted = remember(apps, config.sortMode, config.customOrder, labels, installTimes, usageTimes) {
        AppDrawerStore.sortApps(apps, config.sortMode, labels, installTimes, usageTimes, config.customOrder)
    }

    val kabirHeadingVisible = showKabirHeading && kabirApps.isNotEmpty()
    val kabirItemsBeforeRegular = if (showKabirAfterRegular) 0 else kabirApps.size + (if (kabirHeadingVisible) 1 else 0)
    val firstAppIndex = (if (showShelves && usageEnabled) 1 else 0) + kabirItemsBeforeRegular +
        (if (title.isNotBlank()) 1 else 0)
    val scope = rememberCoroutineScope()

    if (isList) {
        if (onAlphabetIndex != null && !isSearching && isActivePage && isOpen) {
            val targets = remember(sorted, labels, firstAppIndex) {
                drawerAlphabetTargets(sorted.asSequence().mapIndexed { index, app -> labels(app) to (firstAppIndex + index) })
            }
            val letters = remember(targets) { targets.keys.toList() }
            var lastJump by remember(targets) { mutableStateOf<DrawerListLetterJump?>(null) }
            val visibleLetter by remember(sorted, labels, targets, firstAppIndex) {
                derivedStateOf {
                    val firstVisibleIndex = listState.firstVisibleItemIndex
                    lastJump?.takeIf {
                        firstVisibleIndex == it.firstVisibleIndex && listState.firstVisibleItemScrollOffset == it.scrollOffset
                    }?.letter ?: sorted.getOrNull((firstVisibleIndex - firstAppIndex).coerceAtLeast(0))
                        ?.let { drawerAlphabetLetter(labels(it)) }
                }
            }
            LaunchedEffect(lastJump) {
                val jump = lastJump ?: return@LaunchedEffect
                snapshotFlow {
                    listState.firstVisibleItemIndex != jump.firstVisibleIndex ||
                        listState.firstVisibleItemScrollOffset != jump.scrollOffset
                }.first { moved -> moved }
                if (lastJump === jump) lastJump = null
            }
            val onSelect: (Char) -> Unit = key(targets, reducedMotion) {
                val jumpScope = rememberCoroutineScope()
                remember {
                    { letter: Char ->
                        targets[letter]?.let { target ->
                            lastJump = null
                            jumpScope.launch {
                                if (reducedMotion) listState.scrollToItem(target)
                                else listState.animateScrollToItem(target)
                                // The last few rows can be visible without reaching the top.
                                lastJump = DrawerListLetterJump(
                                    letter, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset
                                )
                            }
                        }
                    }
                }
            }
            val alphabetIndex = DrawerAlphabetIndex(letters, visibleLetter, onSelect)
            SideEffect {
                onAlphabetIndex(alphabetIndex)
            }
        }
        Box(Modifier.fillMaxSize().padding(horizontal = drawerGridGutter)) {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize().testTag("drawer_list"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (showShelves && usageEnabled) item(key = "shelf_used") {
                    if (!usageAccess) DrawerUsagePrompt(onEnableUsage)
                    else if (!usageReady) DrawerShelfLoading("Most used apps")
                    else if (mostUsed.isNotEmpty()) DrawerShelf("Most used", mostUsed, labels, iconSize, onLaunch, onHold, selecting, selectedApps, onToggleSelection)
                }
                fun LazyListScope.kabirSection() {
                    if (kabirHeadingVisible) item(key = "kabirui_apps_heading") { DrawerSectionHeading(uiString(R.string.kabirui_apps_2)) }
                    items(kabirApps, key = { "kabirui_${it.key}" }) { app ->
                        DrawerAppRow(app, labels(app), iconSize, app.key in selectedApps, selecting, { if (selecting) onToggleSelection(app.key) else onKabirLaunch(app) }, { if (selecting) onToggleSelection(app.key) else onKabirHold(app) })
                    }
                }
                if (!showKabirAfterRegular) kabirSection()
                if (title.isNotBlank()) item(key = "app_list_title") { Text(uiText(title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp)) }
                if (sorted.isEmpty() && kabirApps.isEmpty()) item(key = "empty_drawer") { DrawerEmptyState(emptyText) }
                items(sorted, key = { it.key }) { app ->
                    DrawerAppRow(app, labels(app), iconSize, app.key in selectedApps, selecting, { if (selecting) onToggleSelection(app.key) else onLaunch(app) }, { if (selecting) onToggleSelection(app.key) else onHold(app) })
                }
                if (showKabirAfterRegular) kabirSection()
            }
        }
    } else if (isSearching) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            state = gridState,
            verticalArrangement = Arrangement.spacedBy(drawerGridComfortableRowGap),
            horizontalArrangement = Arrangement.spacedBy(drawerGridColumnGap),
            modifier = Modifier.fillMaxSize().padding(horizontal = drawerGridGutter).testTag("drawer_grid")
        ) {
            if (kabirHeadingVisible) item(key = "kabirui_apps_heading", span = { GridItemSpan(maxLineSpan) }) { DrawerSectionHeading(uiString(R.string.kabirui_apps_2)) }
            gridItemsIndexed(kabirApps, key = { _, app -> "kabirui_${app.key}" }, contentType = { _, _ -> "drawer-app" }) { _, app ->
                DrawerAppTile(app, labels(app), iconSize, app.key in selectedApps, selecting, onLaunch = { if (selecting) onToggleSelection(app.key) else onKabirLaunch(app) }, onHold = { if (selecting) onToggleSelection(app.key) else onKabirHold(app) })
            }
            if (title.isNotBlank()) item(key = "app_grid_title", span = { GridItemSpan(maxLineSpan) }) { Text(uiText(title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 6.dp)) }
            if (sorted.isEmpty() && kabirApps.isEmpty()) item(key = "empty_drawer", span = { GridItemSpan(maxLineSpan) }) { DrawerEmptyState(emptyText) }
            gridItemsIndexed(sorted, key = { _, app -> app.key }, contentType = { _, _ -> "drawer-app" }) { _, app ->
                DrawerAppTile(app, labels(app), iconSize, app.key in selectedApps, selecting, onLaunch = { if (selecting) onToggleSelection(app.key) else onLaunch(app) }, onHold = { if (selecting) onToggleSelection(app.key) else onHold(app) })
            }
        }
    } else {
        val columns = 4
        val compactHeight = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 450
        val rows = if (compactHeight) 3 else 5
        val gridRowGap = drawerGridRowGap(compactHeight, largeTouchTargets)
        val pageSize = columns * rows
        val baseItems = remember(kabirApps, sorted, config.sortMode, config.customOrder) {
            val combined = kabirApps.map { it to true } + sorted.map { it to false }
            if (config.sortMode == DrawerSortMode.CUSTOM && config.customOrder.isNotEmpty()) {
                val rank = config.customOrder.withIndex().associate { it.value to it.index }
                combined.sortedWith(
                    compareBy<Pair<DeviceApp, Boolean>> { rank[it.first.key] ?: Int.MAX_VALUE }
                        .thenBy { labels(it.first).trim().lowercase(Locale.ROOT) }
                        .thenBy { it.first.key }
                )
            } else combined
        }
        var workingItems by remember(baseItems, reordering) { mutableStateOf(baseItems) }
        val pages = remember(workingItems, pageSize) {
            workingItems.chunked(pageSize).ifEmpty { listOf(emptyList()) }
        }
        val appPager = rememberPagerState(initialPage = 0, pageCount = { pages.size })
        val density = LocalDensity.current
        val haptic = LocalHapticFeedback.current
        var pagerSize by remember { mutableStateOf(IntSize.Zero) }
        var draggedEntry by remember { mutableStateOf<Pair<DeviceApp, Boolean>?>(null) }
        var dragPointer by remember { mutableStateOf(Offset.Zero) }
        var edgeFlipJob by remember { mutableStateOf<Job?>(null) }
        var edgeDir by remember { mutableIntStateOf(0) }

        val padX = with(density) { drawerGridGutter.toPx() }
        val padY = with(density) { drawerGridVerticalInset.toPx() }
        val gapX = with(density) { drawerGridColumnGap.toPx() }
        val gapY = with(density) { gridRowGap.toPx() }
        val cellStrideX = ((pagerSize.width - padX * 2f + gapX) / columns).coerceAtLeast(1f)
        val cellStrideY = ((pagerSize.height - padY * 2f + gapY) / rows).coerceAtLeast(1f)

        fun moveDraggedTo(pointerInPager: Offset) {
            val active = draggedEntry ?: return
            if (pagerSize.width <= 0 || pagerSize.height <= 0 || workingItems.isEmpty()) return
            // Split the gutters in half so drag reorder follows the cells the user sees.
            val col = ((pointerInPager.x - padX + gapX / 2f) / cellStrideX).toInt().coerceIn(0, columns - 1)
            val row = ((pointerInPager.y - padY + gapY / 2f) / cellStrideY).toInt().coerceIn(0, rows - 1)
            val targetIdx = (appPager.currentPage * pageSize + row * columns + col).coerceIn(0, workingItems.size - 1)
            val currentIdx = workingItems.indexOfFirst { it.first.key == active.first.key }
            if (currentIdx >= 0 && currentIdx != targetIdx) {
                val mutable = workingItems.toMutableList()
                val removed = mutable.removeAt(currentIdx)
                mutable.add(targetIdx, removed)
                workingItems = mutable
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            val edgePx = with(density) { 36.dp.toPx() }
            val nextDir = when {
                pointerInPager.x < edgePx && appPager.currentPage > 0 -> -1
                pointerInPager.x > pagerSize.width - edgePx && appPager.currentPage < pages.size - 1 -> 1
                else -> 0
            }
            if (nextDir != edgeDir) {
                edgeDir = nextDir
                edgeFlipJob?.cancel()
                edgeFlipJob = if (nextDir != 0) {
                    scope.launch {
                        while (draggedEntry != null && edgeDir != 0) {
                            delay(420)
                            val targetPage = (appPager.currentPage + edgeDir).coerceIn(0, (pages.size - 1).coerceAtLeast(0))
                            if (targetPage != appPager.currentPage) {
                                if (reducedMotion) appPager.scrollToPage(targetPage)
                                else appPager.animateScrollToPage(targetPage)
                            } else break
                        }
                    }
                } else null
            }
        }

        LaunchedEffect(pages.size) {
            if (appPager.currentPage >= pages.size) {
                appPager.scrollToPage((pages.size - 1).coerceAtLeast(0))
            }
        }
        LaunchedEffect(isOpen) {
            if (!isOpen && appPager.currentPage != 0) {
                appPager.scrollToPage(0)
            }
        }
        LaunchedEffect(isActivePage, appPager.currentPage, pages.size, reducedMotion) {
            if (isActivePage) {
                onPagedStateChanged(appPager.currentPage, pages.size) { targetPage ->
                    val clamped = targetPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
                    scope.launch {
                        if (reducedMotion) appPager.scrollToPage(clamped)
                        else appPager.animateScrollToPage(clamped)
                    }
                }
            }
        }
        Column(Modifier.fillMaxSize()) {
            if (showShelves && usageEnabled) {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    if (!usageAccess) DrawerUsagePrompt(onEnableUsage)
                    else if (!usageReady) DrawerShelfLoading("Most used apps")
                    else if (mostUsed.isNotEmpty()) DrawerShelf("Most used", mostUsed, labels, iconSize, onLaunch, onHold, selecting, selectedApps, onToggleSelection)
                }
            }
            if (title.isNotBlank()) {
                Text(
                    uiText(title),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onSizeChanged { pagerSize = it }
            ) {
                HorizontalPager(
                    state = appPager,
                    userScrollEnabled = !selecting && draggedEntry == null,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("drawer_grid")
                        .then(
                            if (reordering) Modifier else Modifier.pointerInput(onDrawerDrag, onDrawerDragEnd) {
                                var verticalDragActive = false
                                detectVerticalDragGestures(
                                    onDragStart = { verticalDragActive = true },
                                    onVerticalDrag = { change, amount ->
                                        change.consume()
                                        onDrawerDrag(amount)
                                    },
                                    onDragEnd = {
                                        if (verticalDragActive) {
                                            verticalDragActive = false
                                            onDrawerDragEnd()
                                        }
                                    },
                                    onDragCancel = {
                                        if (verticalDragActive) {
                                            verticalDragActive = false
                                            onDrawerDragEnd()
                                        }
                                    }
                                )
                            }
                        )
                ) { pageIndex ->
                    val pageItems = pages.getOrElse(pageIndex) { emptyList() }
                    if (pageItems.isEmpty()) {
                        Box(
                            Modifier.fillMaxSize().padding(horizontal = drawerGridGutter, vertical = drawerGridVerticalInset),
                            contentAlignment = Alignment.Center
                        ) {
                            DrawerEmptyState(emptyText)
                        }
                    } else {
                        Column(
                            Modifier.fillMaxSize().padding(horizontal = drawerGridGutter, vertical = drawerGridVerticalInset),
                            verticalArrangement = Arrangement.spacedBy(gridRowGap)
                        ) {
                            repeat(rows) { row ->
                                Row(
                                    Modifier.weight(1f).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(drawerGridColumnGap)
                                ) {
                                    repeat(columns) { col ->
                                        val entry = pageItems.getOrNull(row * columns + col)
                                        if (entry != null) {
                                            val (app, isKabir) = entry
                                            val isBeingDragged = draggedEntry?.first?.key == app.key

                                            val dragMod = if (reordering) {
                                                Modifier.pointerInput(app.key, reordering, pagerSize, gridRowGap) {
                                                    detectDragGestures(
                                                        onDragStart = { localOffset ->
                                                            draggedEntry = entry
                                                            dragPointer = Offset(
                                                                padX + col * cellStrideX + localOffset.x,
                                                                padY + row * cellStrideY + localOffset.y
                                                            )
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        },
                                                        onDrag = { change, dragAmount ->
                                                            change.consume()
                                                            dragPointer += dragAmount
                                                            moveDraggedTo(dragPointer)
                                                        },
                                                        onDragEnd = {
                                                            edgeFlipJob?.cancel()
                                                            edgeFlipJob = null
                                                            edgeDir = 0
                                                            draggedEntry = null
                                                            onCommitOrder(workingItems.map { it.first.key })
                                                        },
                                                        onDragCancel = {
                                                            edgeFlipJob?.cancel()
                                                            edgeFlipJob = null
                                                            edgeDir = 0
                                                            draggedEntry = null
                                                        }
                                                    )
                                                }
                                            } else Modifier
                                            DrawerAppTile(
                                                app = app,
                                                label = labels(app),
                                                iconSize = iconSize,
                                                selected = app.key in selectedApps,
                                                selecting = selecting,
                                                reordering = reordering,
                                                onLaunch = {
                                                    if (reordering) Unit
                                                    else if (selecting) onToggleSelection(app.key)
                                                    else if (isKabir) onKabirLaunch(app)
                                                    else onLaunch(app)
                                                },
                                                onHold = {
                                                    if (!selecting && !reordering) {
                                                        if (isKabir) onKabirHold(app) else onHold(app)
                                                    }
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                                    .graphicsLayer { alpha = if (isBeingDragged) 0.18f else 1f }
                                                    .then(dragMod),
                                                fillCell = true
                                            )
                                        } else {
                                            Spacer(Modifier.weight(1f).fillMaxHeight())
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                val floating = draggedEntry
                if (floating != null && pagerSize.width > 0 && pagerSize.height > 0) {
                    val tileW = with(density) { ((pagerSize.width - 28.dp.toPx()) / columns).toDp() }
                    val tileH = with(density) { ((pagerSize.height - 8.dp.toPx()) / rows).toDp() }
                    val halfW = with(density) { tileW.toPx() / 2f }
                    val halfH = with(density) { tileH.toPx() / 2f }
                    Box(
                        Modifier
                            .offset { IntOffset((dragPointer.x - halfW).roundToInt(), (dragPointer.y - halfH).roundToInt()) }
                            .size(tileW, tileH)
                            .graphicsLayer {
                                scaleX = 1.14f
                                scaleY = 1.14f
                            }
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                    ) {
                        DrawerAppTile(
                            app = floating.first,
                            label = labels(floating.first),
                            iconSize = iconSize,
                            selected = false,
                            selecting = false,
                            reordering = false,
                            onLaunch = {},
                            onHold = {},
                            modifier = Modifier.fillMaxSize(),
                            fillCell = true
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerSectionHeading(title: String, modifier: Modifier = Modifier) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.fillMaxWidth().padding(vertical = 6.dp)
    )
}

@Composable
private fun DrawerAppTile(
    app: DeviceApp,
    label: String,
    iconSize: androidx.compose.ui.unit.Dp,
    selected: Boolean,
    selecting: Boolean,
    reordering: Boolean = false,
    onLaunch: () -> Unit,
    onHold: () -> Unit,
    modifier: Modifier = Modifier,
    fillCell: Boolean = false,
    isOpen: Boolean = true,
    reducedMotion: Boolean = false,
    staggerIndex: Int = 0
) {
    val a = androidx.activity.compose.LocalActivity.current as? MainActivity
    var anchor by remember { mutableStateOf(Rect.Zero) }
    val iconAnchor = remember(app.key) { LaunchIconAnchor() }
    val labelScale = (a?.iconConfig?.textScale ?: 1f).coerceIn(0.85f, 1.3f)
    val cellSizing = if (fillCell) Modifier else Modifier.fillMaxWidth().heightIn(min = if (KabirUiFeatureModules.isVirtualAppKey(app.key)) 86.dp else if (a?.largeTouchTargets == true) 96.dp else 86.dp)

    val animProgress = remember { Animatable(if (reducedMotion || !isOpen) 1f else 0f) }
    LaunchedEffect(isOpen) {
        if (reducedMotion) {
            animProgress.snapTo(1f)
            return@LaunchedEffect
        }
        if (isOpen) {
            val delayMs = (staggerIndex * 24).coerceAtMost(300)
            if (delayMs > 0) delay(delayMs.toLong())
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
            )
        } else {
            animProgress.snapTo(0f)
        }
    }

    Column(
        modifier.then(cellSizing)
            .then(if (reordering) Modifier.clip(RoundedCornerShape(16.dp)).border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp)) else Modifier)
            .graphicsLayer {
                if (!reducedMotion) {
                    alpha = animProgress.value
                    scaleX = 0.85f + 0.15f * animProgress.value
                    scaleY = 0.85f + 0.15f * animProgress.value
                }
            }
            .onGloballyPositioned { anchor = it.boundsInWindow() }
            .combinedClickable(
                onClick = { if(!selecting && !reordering)iconAnchor.capture(a);onLaunch() },
                onLongClickLabel = if (KabirUiFeatureModules.isVirtualAppKey(app.key)) uiFormat(R.string.manage_label, "label" to label) else uiFormat(R.string.app_options_for_label, "label" to label),
                onLongClick = { a?.appMenuAnchor = anchor; onHold() }
            )
            .semantics {
                contentDescription = when {
                    selecting -> label
                    KabirUiFeatureModules.isVirtualAppKey(app.key) -> uiFormat(R.string.label_hold_to_manage, "label" to label)
                    else -> label
                }
                if (selecting) this.selected = selected
                role = Role.Button
            }
            .testTag("drawer_app_${app.key}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            AppIcon(app, a?.round ?: true, Modifier.size(iconSize).onGloballyPositioned{iconAnchor.coordinates=it})
            if (selecting) {
                Surface(
                    Modifier.size(19.dp),
                    shape = CircleShape,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
                ) {
                    if (selected) Box(contentAlignment = Alignment.Center) {
                        CheckmarkIcon(color = MaterialTheme.colorScheme.onPrimary, size = 11.dp)
                    }
                }
            }
        }
        Text(
            label,
            maxLines = if (LocalDensity.current.fontScale >= 1.5f) 2 else 1,
            overflow = TextOverflow.Ellipsis,
            lineHeight = (15f * labelScale).sp,
            fontSize = (12f * labelScale).sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 5.dp, bottom = 2.dp)
        )
    }
}

@Composable
private fun DrawerAppRow(
    app: DeviceApp,
    label: String,
    iconSize: androidx.compose.ui.unit.Dp,
    selected: Boolean,
    selecting: Boolean,
    onLaunch: () -> Unit,
    onHold: () -> Unit,
    isOpen: Boolean = true,
    reducedMotion: Boolean = false,
    staggerIndex: Int = 0
) {
    val a = androidx.activity.compose.LocalActivity.current as? MainActivity
    var anchor by remember { mutableStateOf(Rect.Zero) }
    val iconAnchor = remember(app.key) { LaunchIconAnchor() }

    val animProgress = remember { Animatable(if (reducedMotion || !isOpen) 1f else 0f) }
    LaunchedEffect(isOpen) {
        if (reducedMotion) {
            animProgress.snapTo(1f)
            return@LaunchedEffect
        }
        if (isOpen) {
            val delayMs = (staggerIndex * 18).coerceAtMost(250)
            if (delayMs > 0) delay(delayMs.toLong())
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
            )
        } else {
            animProgress.snapTo(0f)
        }
    }

    Surface(
        Modifier.fillMaxWidth().heightIn(min = if (a?.largeTouchTargets == true) 72.dp else 60.dp)
            .graphicsLayer {
                if (!reducedMotion) {
                    alpha = animProgress.value
                    translationX = (1f - animProgress.value) * -20f
                }
            }
            .onGloballyPositioned { anchor = it.boundsInWindow() }
            .combinedClickable(onClick = { if(!selecting)iconAnchor.capture(a);onLaunch() }, onLongClick = { a?.appMenuAnchor = anchor; onHold() })
            .semantics { contentDescription = label; if (selecting) this.selected = selected; role = Role.Button }
            .testTag("drawer_app_${app.key}"),
        shape = KabirDesign.shape(KabirDesign.Radii.md),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (a?.highContrast == true) .08f else .04f)
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app, a?.round ?: true, Modifier.size(iconSize).onGloballyPositioned{iconAnchor.coordinates=it})
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
            }
            if (selecting) Checkbox(selected, onCheckedChange = { onLaunch() })
        }
    }
}

@Composable
private fun DrawerShelf(title: String, apps: List<DeviceApp>, labels: (DeviceApp) -> String, iconSize: androidx.compose.ui.unit.Dp, onLaunch: (DeviceApp) -> Unit, onHold: (DeviceApp) -> Unit, selecting: Boolean, selected: Set<String>, onToggleSelection: (String) -> Unit) {
    val a = androidx.activity.compose.LocalActivity.current as? MainActivity
    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Text(uiText(title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 7.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            apps.forEach { app ->
                var anchor by remember(app.key) { mutableStateOf(Rect.Zero) }
                val iconAnchor=remember(app.key){LaunchIconAnchor()}
                Column(
                    Modifier.width(70.dp).heightIn(min = 72.dp)
                        .onGloballyPositioned { anchor = it.boundsInWindow() }
                        .combinedClickable(
                            onClick = { if (selecting) onToggleSelection(app.key) else { iconAnchor.capture(a);onLaunch(app) } },
                            onLongClick = { if (selecting) onToggleSelection(app.key) else { a?.appMenuAnchor = anchor; onHold(app) } }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    AppIcon(app, true, Modifier.size(iconSize.coerceAtMost(46.dp)).onGloballyPositioned{iconAnchor.coordinates=it})
                    Text(labels(app), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .9f), modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun DrawerUsagePrompt(onEnable: () -> Unit) {
    Surface(Modifier.fillMaxWidth().padding(vertical = 6.dp), shape = KabirDesign.shape(KabirDesign.Radii.md), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(uiString(R.string.most_used_stays_on_this_phone), style = MaterialTheme.typography.labelLarge)
                Text(uiString(R.string.turn_on_usage_access_to_rank_apps_from_the_last_seven_days), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onEnable, modifier = Modifier.heightIn(min = 48.dp)) { Text(uiString(R.string.settings)) }
        }
    }
}

@Composable
private fun DrawerShelfLoading(title: String) {
    Text(
        uiFormat(R.string.loading_title, "title" to title),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

@Composable
private fun DrawerEmptyState(text: String) {
    Surface(Modifier.fillMaxWidth().padding(vertical = 14.dp), shape = KabirDesign.shape(KabirDesign.Radii.md), color = MaterialTheme.colorScheme.onSurface.copy(alpha = .04f)) {
        Text(uiText(text), color = MaterialTheme.colorScheme.onSurface.copy(alpha = .72f), modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun DrawerAlphabetNavigator(index: DrawerAlphabetIndex) {
    var expanded by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val current = index.currentLetter
    TextButton(
        onClick = { expanded = true },
        modifier = Modifier.sizeIn(minWidth = 48.dp, maxWidth = 136.dp, minHeight = 48.dp)
            .testTag("drawer_alphabet")
            .semantics {
                contentDescription = uiString(R.string.jump_to_letter)
                if (current != null) stateDescription = current.toString()
            },
        colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurface),
        contentPadding = PaddingValues(horizontal = 8.dp)
    ) {
        Row(
            modifier = Modifier.clip(CircleShape).background(colors.surfaceVariant)
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                uiString(R.string.a_z),
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (current != null) {
                Box(
                    Modifier.sizeIn(minWidth = 22.dp, minHeight = 22.dp)
                        .clip(CircleShape).background(colors.primaryContainer).padding(horizontal = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(current.toString(), style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold, color = colors.onPrimaryContainer, maxLines = 1)
                }
            }
        }
    }
    if (expanded) {
        val largeText = LocalDensity.current.fontScale >= 1.5f
        AlertDialog(
            onDismissRequest = { expanded = false },
            title = { Text(uiString(R.string.jump_to_letter), Modifier.semantics { heading() }) },
            text = {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(if (largeText) 60.dp else 48.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 285.dp).testTag("drawer_alphabet_choices"),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    gridItemsIndexed(index.letters, key = { _, letter -> letter.toString() }) { _, letter ->
                        val selectedLetter = letter == current
                        Box(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selectedLetter) colors.primaryContainer else colors.surfaceVariant)
                                .selectable(
                                    selected = selectedLetter,
                                    role = Role.Button,
                                    onClick = {
                                        expanded = false
                                        index.onSelect(letter)
                                    }
                                )
                                .semantics {
                                    contentDescription = alphabetJumpAccessibilityLabel(uiString(R.string.jump_to_letter_apps), letter)
                                }
                                .testTag("drawer_alphabet_letter_$letter"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(letter.toString(), modifier = Modifier.clearAndSetSemantics {},
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (selectedLetter) FontWeight.Bold else FontWeight.Medium,
                                color = if (selectedLetter) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                maxLines = 1)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { expanded = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(uiString(R.string.close))
                }
            }
        )
    }
}

@Composable
private fun HiddenAppsLocked(onUnlock: () -> Unit) {
    val compact = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 450 || androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.6f
    if (compact) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(uiString(R.string.hidden_apps_are_locked), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(uiString(R.string.unlock_to_view), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PineGlassButton(onClick = onUnlock, modifier = Modifier.heightIn(min = 40.dp).testTag("unlock_hidden_apps"), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) { Text(uiString(R.string.unlock_hidden_apps), fontSize = 12.sp) }
        }
    } else {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(uiString(R.string.hidden_apps_are_locked), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(uiString(R.string.unlock_to_view_hidden_apps_in_kabirui), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp, bottom = 16.dp))
            PineGlassButton(onClick = onUnlock, modifier = Modifier.heightIn(min = 48.dp).testTag("unlock_hidden_apps")) { Text(uiString(R.string.unlock_hidden_apps)) }
        }
    }
}

@Composable
internal fun DrawerCategoryManager(a: MainActivity, onClose: () -> Unit) {
    val config = a.drawerConfig
    var editingId by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deletingId by remember { mutableStateOf(null as String?) }
    var categoryName by remember { mutableStateOf("") }
    val deleting = deletingId?.let { id -> config.customCategories.firstOrNull { it.id == id } }

    fun closeSubDialog() {
        editingId = null
        deletingId = null
        creating = false
        categoryName = ""
    }

    fun dismiss() {
        if (creating || editingId != null || deletingId != null) closeSubDialog() else onClose()
    }

    AlertDialog(
        onDismissRequest = ::dismiss,
        title = {
            Text(when {
                creating -> uiString(R.string.new_category)
                editingId != null -> uiString(R.string.rename_category)
                deleting != null -> uiFormat(R.string.delete_named_category_question, "name" to deleting.name)
                else -> uiString(R.string.app_categories)
            })
        },
        text = {
            when {
                creating || editingId != null -> {
                    OutlinedTextField(
                        value = categoryName,
                        onValueChange = { categoryName = it.take(AppDrawerStore.MAX_CATEGORY_NAME_LENGTH) },
                        label = { Text(uiString(R.string.category_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("category_name_input")
                    )
                }
                deleting != null -> Text(uiString(R.string.apps_in_this_category_will_return_to_their_default_categorie))
                else -> Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()).testTag("drawer_category_manager_list")) {
                    Text(uiString(R.string.reorder_or_manage_categories), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 10.dp))
                    AppDrawerStore.categories(config).drop(1).forEachIndexed { index, row ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 50.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(row.localizedTitle(), Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            PineGlassIconButton(onClick = { a.drawerConfigChanged { AppDrawerStore.moveCategory(it, row.id, index - 1) } }, enabled = index > 0, modifier = Modifier.semantics { contentDescription = uiFormat(R.string.move_named_category_earlier, "name" to row.localizedTitle()) }) {
                                ArrowGlyph(up = true, color = if (index > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
                            }
                            val canMoveLater = index < AppDrawerStore.categories(config).size - 2
                            PineGlassIconButton(onClick = { a.drawerConfigChanged { AppDrawerStore.moveCategory(it, row.id, index + 1) } }, enabled = canMoveLater, modifier = Modifier.semantics { contentDescription = uiFormat(R.string.move_named_category_later, "name" to row.localizedTitle()) }) {
                                ArrowGlyph(up = false, color = if (canMoveLater) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
                            }
                            if (!row.builtIn) {
                                PineGlassIconButton(onClick = {
                                    val category = config.customCategories.firstOrNull { it.id == row.id }
                                    if (category != null) { categoryName = category.name; editingId = category.id }
                                }, modifier = Modifier.semantics { contentDescription = uiFormat(R.string.rename_named_category, "name" to row.localizedTitle()) }) {
                                    EditGlyph(color = MaterialTheme.colorScheme.onSurface)
                                }
                            PineGlassIconButton(onClick = { deletingId = row.id }, modifier = Modifier.semantics { contentDescription = uiFormat(R.string.delete_named_category, "name" to row.localizedTitle()) }) {
                                    CloseGlyph(color = MaterialTheme.colorScheme.onSurface, size = 14.dp)
                                }
                            }
                        }
                    }
                    PineGlassSecondaryButton(
                        onClick = { categoryName = ""; creating = true },
                        enabled = config.customCategories.size < AppDrawerStore.MAX_CUSTOM_CATEGORIES,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 8.dp)
                    ) { Text(uiString(R.string.create_category)) }
                }
            }
        },
        confirmButton = {
            when {
                creating || editingId != null -> TextButton(onClick = {
                    val result = runCatching {
                        a.drawerConfigChanged { current ->
                            if (creating) AppDrawerStore.createCategory(current, categoryName)
                            else AppDrawerStore.renameCategory(current, editingId ?: error("The category is no longer available."), categoryName)
                        }
                    }
                    result.onSuccess { closeSubDialog() }.onFailure { a.message(uiText(it.message ?: "Couldn’t save that category.")) }
                }, enabled = categoryName.isNotBlank()) { Text(uiString(R.string.save)) }
                deleting != null -> TextButton(onClick = {
                    val result = runCatching { a.drawerConfigChanged { AppDrawerStore.deleteCategory(it, deleting.id) } }
                    result.onSuccess { closeSubDialog() }.onFailure { a.message(uiText(it.message ?: "Couldn’t delete that category.")) }
                }) { Text(uiString(R.string.delete)) }
                else -> TextButton(onClick = onClose) { Text(uiString(R.string.done)) }
            }
        },
        dismissButton = {
            if (creating || editingId != null || deletingId != null) {
                TextButton(onClick = ::closeSubDialog) { Text(uiString(R.string.cancel)) }
            }
        }
    )
}

@Composable
internal fun DrawerSettingsContent(a: MainActivity) {
    val config = a.drawerConfig
    val usageAccess = remember(a.accessVersion) { a.hasUsageAccess() }
    var showCategoryManager by remember { mutableStateOf(false) }
    // SettingsScreen already owns the page's vertical scroll container. A second
    // unbounded scrollable here crashes when Compose measures this nested page.
    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(uiString(R.string.drawer_layout_and_categories_description), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(uiString(R.string.layout), style = MaterialTheme.typography.titleMedium)
        DrawerLayoutOptions(config.viewMode) { mode -> a.drawerConfigChanged { it.copy(viewMode = mode) } }
        Text(uiString(R.string.icon_size), style = MaterialTheme.typography.bodyLarge)
        DrawerIconSizeOptions(config.density) { density -> a.drawerConfigChanged { it.copy(density = density) } }
        Text(uiString(R.string.sort_apps), style = MaterialTheme.typography.bodyLarge)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            DrawerRadio("Custom order", config.sortMode == DrawerSortMode.CUSTOM) { a.drawerConfigChanged { it.copy(sortMode = DrawerSortMode.CUSTOM) } }
            DrawerRadio("Name (A to Z)", config.sortMode == DrawerSortMode.NAME) { a.drawerConfigChanged { it.copy(sortMode = DrawerSortMode.NAME) } }
            DrawerRadio("Recently added", config.sortMode == DrawerSortMode.NEWEST) { a.drawerConfigChanged { it.copy(sortMode = DrawerSortMode.NEWEST) } }
            DrawerRadio("Most used", config.sortMode == DrawerSortMode.MOST_USED, enabled = config.showMostUsed && usageAccess) { a.drawerConfigChanged { it.copy(sortMode = DrawerSortMode.MOST_USED) } }
        }
        DrawerToggleRow("Most used row", "Show your most used apps from the past week. Data stays on your device.", config.showMostUsed) { enabled ->
            a.drawerConfigChanged { it.copy(showMostUsed = enabled, sortMode = if (!enabled && it.sortMode == DrawerSortMode.MOST_USED) DrawerSortMode.NAME else it.sortMode) }
        }
        DrawerToggleRow(
            uiString(if (config.viewMode == DrawerViewMode.LIBRARY) R.string.app_library_categories else R.string.drawer_category_buttons),
            uiString(if (config.viewMode == DrawerViewMode.LIBRARY) R.string.app_library_categories_description else R.string.drawer_category_buttons_sub),
            config.showCategoryButtons,
        ) { enabled ->
            a.drawerConfigChanged { it.copy(showCategoryButtons = enabled) }
        }
        if (config.showMostUsed) {
            Text(if (usageAccess) uiString(R.string.usage_access_is_active) else uiString(R.string.enable_usage_access_in_android_settings_to_show_40436ffe), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PineGlassSecondaryButton(onClick = { a.open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(if (usageAccess) uiString(R.string.manage_usage_access) else uiString(R.string.enable_usage_access)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrawerLayoutOptions(selected: DrawerViewMode, onSelect: (DrawerViewMode) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DrawerViewMode.entries.forEach { mode ->
            FilterChip(selected == mode, { onSelect(mode) }, label = { Text(uiString(mode.labelRes)) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DrawerIconSizeOptions(selected: DrawerDensity, onSelect: (DrawerDensity) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(
            DrawerDensity.COMPACT to R.string.compact,
            DrawerDensity.COMFORTABLE to R.string.comfortable,
            DrawerDensity.LARGE to R.string.large,
        ).forEach { (density, label) ->
            FilterChip(selected = selected == density, onClick = { onSelect(density) }, label = { Text(uiString(label)) })
        }
    }
}

@Composable
private fun DrawerRadio(title: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    SelectionCard(title = title, selected = selected, onClick = onClick, enabled = enabled)
}

@Composable
private fun DrawerToggleRow(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    FocusToggle(title = title, value = checked, description = description, onChange = onChange)
}
