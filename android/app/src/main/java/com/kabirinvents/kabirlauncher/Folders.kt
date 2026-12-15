package com.kabirinvents.kabirlauncher

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch

@Composable internal fun FolderTile(a: MainActivity, folder: HomeItem, modifier: Modifier, onClick: () -> Unit) {
    val apps = remember(folder.children, a.apps) { folder.children.take(9).mapNotNull { key -> a.apps.find { it.key == key } } }
    val contrast = a.highContrast
    val badgeCount = if (a.badgeConfig.enabled) folder.children.map { it.substringBefore('/') }.distinct().sumOf { NotificationBadges.counts[it] ?: 0 } else 0
    Column(modifier.clickable(onClick = onClick).semantics { contentDescription = "${folder.title}, ${uiString(R.string.folder)}, ${uiFormat(R.string.folder_app_count, "count" to folder.children.size)}" }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        BoxWithConstraints(Modifier.weight(1f, false).padding(2.dp), contentAlignment = Alignment.Center) {
            val side = minOf(62.dp, maxWidth, maxHeight)
            // Continuous bubble folder — matches home icon corner language.
            val folderShape = continuousSquircleShape()
            Box(Modifier.size(side)) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = folderShape,
                    color = Color(0xFF16161C).copy(alpha = if (contrast) .92f else .54f),
                    border = BorderStroke(if (contrast) 1.5.dp else 1.dp, Color.White.copy(alpha = if (contrast) .34f else .14f))
                ) {
                    Box(Modifier.fillMaxSize().padding(7.dp)) {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            repeat(3) { row ->
                                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    repeat(3) { col ->
                                        Box(Modifier.weight(1f).fillMaxHeight()) {
                                            apps.getOrNull(row * 3 + col)?.let { AppIcon(it, a.round, Modifier.fillMaxSize().clearAndSetSemantics { }) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (badgeCount > 0) {
                    val badgeSide = minOf(20.dp, side * .4f) * a.badgeConfig.size
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .height(badgeSide)
                            .widthIn(min = badgeSide)
                            .background(Color(0xFFEF532D), CircleShape)
                            .border(1.dp, Color(0xFF1A1A1A), CircleShape)
                            .padding(horizontal = if (badgeCount > 9) 5.dp else 0.dp)
                            .semantics { contentDescription = uiFormat(R.string.count_active_notifications, "count" to badgeCount) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (badgeCount > 99) "99+" else "$badgeCount",
                            color = Color.White,
                            fontSize = (badgeSide.value * .55f / LocalDensity.current.fontScale).sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        if (a.labels) Text(folder.title.ifBlank { uiString(R.string.folder) }, fontSize = 11.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 5.dp))
    }
}

private val folderPageMemory = mutableMapOf<String, Int>()

@Composable internal fun FolderPanel(a: MainActivity, folder: HomeItem, onClose: () -> Unit, onEdit: () -> Unit) {
    val progress = remember { Animatable(if (a.reducedMotion) 1f else 0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    fun close(after: () -> Unit = onClose) {
        if (closing) return
        closing = true
        scope.launch { if (!a.reducedMotion) progress.animateTo(0f, spring(dampingRatio = 0.86f, stiffness = 920f)); after() }
    }
    LaunchedEffect(Unit) { if (!a.reducedMotion) progress.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 920f)) }
    val apps = remember(folder.children, a.apps, a.hiddenApps.toList()) {
        folder.children.take(36).mapNotNull { key -> a.apps.find { it.key == key && key !in a.hiddenApps } }
    }
    val pageCount = maxOf(1, (apps.size + 8) / 9)
    val initialFolderPage = (folderPageMemory[folder.id] ?: 0).coerceIn(0, (pageCount - 1).coerceAtLeast(0))
    val pager = rememberPagerState(initialPage = initialFolderPage, pageCount = { pageCount })
    LaunchedEffect(folder.id, pager.currentPage) { folderPageMemory[folder.id] = pager.currentPage }
    val gridHeight = (LocalConfiguration.current.screenHeightDp.dp * .44f).coerceIn(180.dp, 330.dp)
    Dialog(onDismissRequest = { close() }) {
        Surface(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().graphicsLayer {
                alpha = progress.value
                scaleX = 0.35f + 0.65f * progress.value
                scaleY = scaleX
            },
            shape = KabirDesign.shape(KabirDesign.Radii.sheet),
            color = KabirDesign.chromeSurface.copy(alpha = .96f),
            contentColor = KabirDesign.chromeText,
            border = KabirDesign.glassStroke,
            tonalElevation = 0.dp
        ) {
            Column(Modifier.heightIn(max=(LocalConfiguration.current.screenHeightDp-64).coerceAtLeast(48).dp).verticalScroll(rememberScrollState()).padding(20.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(start = 6.dp)) {
                        Text(folder.title.ifBlank { uiString(R.string.folder) }, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(uiFormat(R.string.folder_app_count, "count" to apps.size), fontSize = 13.sp, color = KabirDesign.chromeSecondary)
                    }
                    TextButton(onClick = { close() }) { Text(uiString(R.string.close)) }
                }
                Spacer(Modifier.height(8.dp))
                HorizontalPager(pager, modifier = Modifier.fillMaxWidth().height(gridHeight)) { page ->
                    Column(Modifier.fillMaxSize()) {
                        repeat(3) { row ->
                            Row(Modifier.weight(1f).fillMaxWidth()) {
                                repeat(3) { col ->
                                    Box(Modifier.weight(1f).fillMaxHeight()) {
                                        apps.getOrNull(page * 9 + row * 3 + col)?.let { app ->
                                            AppTile(app, true, a.round, Modifier.fillMaxSize(), onClick = { a.launch(app); close() },labelColor=KabirDesign.chromeText)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (apps.isEmpty()) Text(uiString(R.string.this_folder_is_empty_edit_it_to_add_apps), modifier = Modifier.padding(8.dp), color = KabirDesign.chromeSecondary)
                KabirPageIndicators(
                    count = pageCount,
                    selected = pager.currentPage,
                    accent = MaterialTheme.colorScheme.primary,
                    onSelect = { page -> scope.launch { if (a.reducedMotion) pager.scrollToPage(page) else pager.animateScrollToPage(page) } },
                    reducedMotion = a.reducedMotion,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )
                TextButton(onClick = { close(onEdit) }, modifier = Modifier.align(Alignment.CenterHorizontally), enabled = !a.locked) { Text(uiString(R.string.edit_folder)) }
            }
        }
    }
}

@Composable internal fun FolderEditor(a: MainActivity, folder: HomeItem?, page: Int, seedKeys: List<String> = emptyList(), onClose: () -> Unit) {
    var name by remember(folder?.id) { mutableStateOf(folder?.title ?: "Folder") }
    var searchQuery by remember { mutableStateOf("") }
    val chosen = remember(folder?.id, seedKeys) {
        mutableStateListOf<String>().apply {
            addAll((folder?.children ?: seedKeys).distinct().take(36))
        }
    }
    val filteredApps = remember(a.apps, searchQuery, chosen.toList(), a.appCustomizations.toMap()) {
        val q = searchQuery.trim()
        val matching = if (q.isBlank()) a.apps else a.apps.filter { it.label.contains(q, true) || a.appLabel(it).contains(q, true) }
        matching.sortedWith(compareByDescending<DeviceApp> { it.key in chosen }.thenBy { a.appLabel(it).lowercase() })
    }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (folder == null) uiString(R.string.new_folder_title) else uiString(R.string.edit_folder)) },
        text = {
            Column(Modifier.heightIn(max=(LocalConfiguration.current.screenHeightDp*.55f).dp).verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, singleLine = true, label = { Text(uiString(R.string.folder_name)) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it.take(60) },
                    singleLine = true,
                    placeholder = { Text(uiString(R.string.filter_apps)) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) PineGlassIconButton(onClick = { searchQuery = "" },modifier=Modifier.semantics{contentDescription=uiString(R.string.clear_folder_search)}) { CloseGlyph(MaterialTheme.colorScheme.onSurface.copy(alpha = .75f), Modifier.size(14.dp)) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )
                Text(uiFormat(R.string.folder_selected_count, "count" to chosen.size), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 2.dp))
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                    items(filteredApps, key = { it.key }) { app ->
                        val checked = app.key in chosen
                        val enabled = checked || chosen.size < 36
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).toggleable(value=checked,enabled=enabled,role=Role.Checkbox) { if (it) chosen.add(app.key) else chosen.remove(app.key) }.padding(vertical = 8.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            AppIcon(app, a.round, Modifier.size(32.dp))
                            Text(a.appLabel(app), modifier = Modifier.weight(1f).padding(horizontal = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Checkbox(checked, onCheckedChange = null, enabled = enabled)
                        }
                    }
                }
            }
        },
        confirmButton = { PineGlassButton(enabled = chosen.isNotEmpty() && !a.locked, onClick = { if (a.saveFolder(folder?.id, name, chosen.toList(), page)) onClose() }) { Text(uiString(R.string.save)) } },
        dismissButton = { PineGlassSecondaryButton(onClick = onClose) { Text(uiString(R.string.cancel)) } }
    )
}
