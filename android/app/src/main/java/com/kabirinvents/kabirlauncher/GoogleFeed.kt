package com.kabirinvents.kabirlauncher

import android.util.Xml
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.xmlpull.v1.XmlPullParser
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

internal data class FeedStory(val title: String, val source: String, val url: String, val time: String)

internal val googleNewsTopics = listOf("For you", "Technology", "World", "Business", "Science", "Entertainment")
internal val googleNewsInterestTopics = googleNewsTopics.drop(1)
internal val googleNewsBackground = KabirDesign.chromeBackground


internal fun normalizeGoogleNewsInterests(topics: Collection<String>): Set<String> =
    googleNewsInterestTopics.filter { it in topics }.toSet()

@Composable
private fun googleNewsTopicLabel(topic: String): String = uiString(
    when (topic) {
        "Technology" -> R.string.news_topic_technology
        "World" -> R.string.news_topic_world
        "Business" -> R.string.news_topic_business
        "Science" -> R.string.news_topic_science
        "Entertainment" -> R.string.news_topic_entertainment
        else -> R.string.news_topic_for_you
    }
)

internal object GoogleNewsFeed {
    suspend fun load(category: String): List<FeedStory> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val path = when (category) {
                "Technology" -> "/headlines/section/topic/TECHNOLOGY"
                "World" -> "/headlines/section/topic/WORLD"
                "Business" -> "/headlines/section/topic/BUSINESS"
                "Science" -> "/headlines/section/topic/SCIENCE"
                "Entertainment" -> "/headlines/section/topic/ENTERTAINMENT"
                else -> ""
            }
            val connection = (URL("https://news.google.com/rss$path?hl=en&gl=US&ceid=US:en").openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "KabirUI/1.0 (Android)")
            }
            try {
                val parser = Xml.newPullParser()
                parser.setInput(connection.inputStream, "UTF-8")
                val stories = mutableListOf<FeedStory>()
                var event = parser.eventType
                var inItem = false
                var title = ""
                var link = ""
                var source = "Google News"
                var time = ""
                while (event != XmlPullParser.END_DOCUMENT && stories.size < 20) {
                    when (event) {
                        XmlPullParser.START_TAG -> when (parser.name) {
                            "item" -> {
                                inItem = true; title = ""; link = ""; source = "Google News"; time = ""
                            }
                            "title" -> if (inItem) title = parser.nextText().trim()
                            "link" -> if (inItem) link = parser.nextText().trim()
                            "source" -> if (inItem) source = parser.nextText().trim()
                            "pubDate" -> if (inItem) time = parser.nextText().trim()
                        }
                        XmlPullParser.END_TAG -> if (parser.name == "item" && inItem) {
                            if (title.isNotBlank() && link.startsWith("https://")) stories += FeedStory(title, source, link, time)
                            inItem = false
                        }
                    }
                    event = parser.next()
                }
                stories.distinctBy { it.url }
            } finally {
                connection.disconnect()
            }
        }.getOrDefault(emptyList())
    }

    suspend fun loadForYou(selectedTopics: Set<String>): List<FeedStory> {
        val topics = normalizeGoogleNewsInterests(selectedTopics)
        if (topics.isEmpty()) return load("For you")
        val storiesByTopic = coroutineScope {
            topics.map { topic -> async { topic to load(topic) } }.awaitAll().toMap()
        }
        return aggregateForYouStories(storiesByTopic, topics)
    }

    suspend fun loadRss(address: String): List<FeedStory> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val feed = URL(address.trim()); require(feed.protocol.equals("https", true))
            val connection = (feed.openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000; readTimeout = 5000; setRequestProperty("User-Agent", "KabirUI/3.1 (Android)")
            }
            try {
                val parser = Xml.newPullParser(); parser.setInput(connection.inputStream, "UTF-8")
                val rows = mutableListOf<FeedStory>(); var inside = false; var title = ""; var link = ""; var time = ""; var source = feed.host
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT && rows.size < 20) {
                    when (event) {
                        XmlPullParser.START_TAG -> when (parser.name.lowercase()) {
                            "item", "entry" -> {
                                inside = true; title = ""; link = ""; time = ""; source = feed.host
                            }
                            "title" -> if (inside) title = parser.nextText().trim()
                            "link" -> if (inside) {
                                link = parser.getAttributeValue(null, "href")?.trim().orEmpty().ifBlank { parser.nextText().trim() }
                            }
                            "guid", "id" -> if (inside && link.isBlank()) link = parser.nextText().trim()
                            "pubdate", "published", "updated" -> if (inside) time = parser.nextText().trim()
                        }
                        XmlPullParser.END_TAG -> if (parser.name.lowercase() in listOf("item", "entry") && inside) {
                            if (title.isNotBlank() && link.startsWith("https://")) rows += FeedStory(title, source, link, time)
                            inside = false
                        }
                    }
                    event = parser.next()
                }
                rows.distinctBy { it.url }
            } finally {
                connection.disconnect()
            }
        }.getOrDefault(emptyList())
    }

    fun formatRelativeTime(raw: String): String {
        if (raw.isBlank()) return ""
        val parsed = runCatching {
            java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", java.util.Locale.US).parse(raw)?.time
        }.getOrNull() ?: return raw
        val now = System.currentTimeMillis()
        val diffMinutes = ((now - parsed) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMinutes < 1L -> uiString(R.string.just_now)
            diffMinutes < 24L * 60L -> android.text.format.DateUtils.getRelativeTimeSpanString(parsed, now, android.text.format.DateUtils.MINUTE_IN_MILLIS).toString()
            diffMinutes < 48L * 60L -> uiString(R.string.yesterday)
            else -> android.text.format.DateUtils.getRelativeTimeSpanString(parsed, now, android.text.format.DateUtils.MINUTE_IN_MILLIS).toString()
        }
    }
}

internal fun aggregateForYouStories(
    storiesByTopic: Map<String, List<FeedStory>>,
    selectedTopics: Set<String>,
    limit: Int = 20,
): List<FeedStory> {
    if (limit <= 0) return emptyList()
    return normalizeGoogleNewsInterests(selectedTopics)
        .flatMap { storiesByTopic[it].orEmpty() }
        .sortedByDescending { story ->
            runCatching {
                java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", java.util.Locale.US)
                    .parse(story.time)?.time ?: 0L
            }.getOrDefault(0L)
        }
        .distinctBy { it.url }
        .take(limit)
}

/** Settings for the installable Google News left page. */
@Composable
internal fun GoogleNewsSetupContent(
    topic: String,
    interestTopics: Set<String>,
    onTopic: (String) -> Unit,
    onInterestTopicsChange: (Set<String>) -> Unit,
    enabled: Boolean = true,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(uiString(R.string.default_topic), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(uiString(R.string.opens_on_this_topic_when_you_swipe_to_google_news), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            googleNewsTopics.forEach { value ->
                NewsTopicChip(googleNewsTopicLabel(value), selected = topic == value, enabled = enabled) { onTopic(value) }
            }
        }

        Text(uiString(R.string.news_for_you_topics), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(uiString(R.string.news_for_you_local_feed_note), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            googleNewsInterestTopics.forEach { value ->
                NewsTopicChip(googleNewsTopicLabel(value), selected = value in interestTopics, enabled = enabled) {
                    val updated = if (value in interestTopics) interestTopics - value else interestTopics + value
                    onInterestTopicsChange(normalizeGoogleNewsInterests(updated))
                }
            }
        }
        Text(uiString(R.string.stories_open_in_your_browser_content_comes_from_google_news), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun NewsTopicChip(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .semantics { this.selected = selected }
            .clickable(enabled = enabled, onClick = onClick)
            .width(IntrinsicSize.Max),
    ) {
        Box(Modifier.heightIn(min = 46.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            Text(label, fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.fillMaxWidth().height(2.dp).background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent))
    }
}
private const val GOOGLE_NEWS_WEB_URL = "https://news.google.com"

@Composable
internal fun GoogleFeedPage(
    activity: MainActivity,
    preview: Boolean = false,
    onOpenNewsSettings: () -> Unit = {},
) {
    val selected = activity.todayNewsTopic.takeIf { it in googleNewsTopics } ?: googleNewsTopics.first()
    val interests = if (selected == googleNewsTopics.first()) activity.todayNewsInterests else emptySet()
    var refresh by remember { mutableIntStateOf(0) }
    var stories by remember(preview, selected, interests, refresh) {
        mutableStateOf(if (preview) newsPreviewStories else emptyList())
    }
    var loading by remember(preview, selected, interests, refresh) { mutableStateOf(!preview) }

    LaunchedEffect(preview, selected, refresh, interests) {
        if (preview) return@LaunchedEffect
        stories = if (selected == googleNewsTopics.first()) {
            GoogleNewsFeed.loadForYou(interests)
        } else {
            GoogleNewsFeed.load(selected)
        }
        loading = false
    }

    GoogleNewsFeedContent(
        selected = selected,
        stories = stories,
        loading = loading,
        contrast = activity.highContrast,
        preview = preview,
        onSelectTopic = activity::saveGoogleNewsTopic,
        onCustomize = onOpenNewsSettings,
        onRetry = { refresh++ },
        onSearch = { activity.searchWeb(if (selected == googleNewsTopics.first()) "news" else selected) },
        onOpenGoogleNews = { activity.openHttpUrl(GOOGLE_NEWS_WEB_URL, from = "news") },
        onOpenStory = { story -> activity.openHttpUrl(story.url, from = "news") },
    )
}

private val newsPreviewStories = listOf(
    FeedStory("Markets steady as tech leads gains", "Reuters", "https://news.google.com/preview/markets", "Tue, 06 Nov 2026 08:00:00 GMT"),
    FeedStory("A quieter way to catch up on the day", "KabirUI", "https://news.google.com/preview/quiet", "Tue, 06 Nov 2026 07:30:00 GMT"),
    FeedStory("Science briefs you can skim in a minute", "AP", "https://news.google.com/preview/science", "Tue, 06 Nov 2026 07:00:00 GMT"),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GoogleNewsFeedContent(
    selected: String,
    stories: List<FeedStory>,
    loading: Boolean,
    contrast: Boolean = false,
    preview: Boolean = false,
    onSelectTopic: (String) -> Unit,
    onCustomize: () -> Unit,
    onRetry: () -> Unit,
    onSearch: () -> Unit,
    onOpenGoogleNews: () -> Unit,
    onOpenStory: (FeedStory) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    LaunchedEffect(selected) { listState.scrollToItem(0) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colors.background,
        contentColor = colors.onBackground,
    ) {
        Column(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth().testTag(if (preview) "market_today_page_example" else "today_page"),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                item("feed_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            uiString(R.string.news_feed_top_stories),
                            modifier = Modifier.semantics { heading() },
                            fontSize = 36.sp, lineHeight = 40.sp, letterSpacing = (-1.3).sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            uiString(R.string.news_feed_attribution),
                            color = colors.onSurfaceVariant,
                            fontSize = 13.sp,
                        )
                        if (!preview) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = onSearch, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                                Text(uiString(R.string.search))
                            }
                            TextButton(onClick = onOpenGoogleNews, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                                Text(uiString(R.string.news_open_google_news))
                            }
                        }
                    }
                }

                val lead = stories.firstOrNull()
                when {
                    loading -> item("feed_loading") {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 28.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.dp)
                            Text(uiString(R.string.loading_stories), color = colors.onSurfaceVariant, fontSize = 13.sp)
                        }
                    }
                    lead == null -> item("feed_empty") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, if (contrast) colors.onSurfaceVariant else colors.outline),
                            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(uiString(R.string.your_feed_is_unavailable), fontWeight = FontWeight.SemiBold)
                                Text(uiString(R.string.check_your_connection_and_try_again), color = colors.onSurfaceVariant, fontSize = 13.sp)
                                TextButton(onClick = onRetry) { Text(uiString(R.string.try_again)) }
                            }
                        }
                    }
                    else -> item("feed_lead") {
                        NewsStoryItem(lead, featured = true, enabled = !preview) { onOpenStory(lead) }
                    }
                }
                item("feed_customize") {
                    NewsCustomizeCard(enabled = !preview, contrast = contrast, onClick = onCustomize)
                }
                if (!loading) {
                    items(stories.drop(1), key = { it.url }) { story ->
                        Column {
                            HorizontalDivider(color = if (contrast) colors.onSurfaceVariant else colors.outline)
                            NewsStoryItem(story, featured = false, enabled = !preview) { onOpenStory(story) }
                        }
                    }
                }
            }
            NewsTopicBar(
                selected = selected,
                enabled = !preview,
                contrast = contrast,
                onSelect = onSelectTopic,
            )
        }
    }
}

@Composable
private fun NewsTopicBar(
    selected: String,
    enabled: Boolean,
    contrast: Boolean,
    onSelect: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val initialTopicIndex = googleNewsTopics.indexOf(selected).coerceAtLeast(0)
    val state = rememberLazyListState(initialFirstVisibleItemIndex = initialTopicIndex)
    LaunchedEffect(selected) {
        if (state.layoutInfo.visibleItemsInfo.none { it.index == initialTopicIndex }) {
            state.scrollToItem(initialTopicIndex)
        }
    }
    Surface(
        color = colors.surface,
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.dp, if (contrast) colors.onSurfaceVariant else colors.outline),
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 10.dp)
            .fillMaxWidth().testTag("news_topic_bar"),
    ) {
        LazyRow(
            modifier = Modifier.selectableGroup(),
            state = state,
            contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
            items(googleNewsTopics, key = { it }) { topic ->
                val isSelected = topic == selected
                Column(
                    Modifier.width(IntrinsicSize.Max)
                        .testTag("news_topic_${topic.lowercase(java.util.Locale.ROOT).replace(' ', '_')}")
                        .selectable(
                            selected = isSelected,
                            enabled = enabled,
                            role = Role.Tab,
                            onClick = { onSelect(topic) },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            googleNewsTopicLabel(topic),
                            color = if (isSelected) colors.onSurface else colors.onSurfaceVariant,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = 13.sp,
                            maxLines = 1,
                        )
                    }
                    Spacer(
                        Modifier.width(24.dp).height(3.dp).clip(RoundedCornerShape(50))
                            .background(if (isSelected) colors.primary else Color.Transparent),
                    )
                }
            }
        }
    }
}

@Composable
private fun NewsCustomizeCard(enabled: Boolean, contrast: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, if (contrast) colors.onSurfaceVariant else colors.outline),
        modifier = Modifier.fillMaxWidth().testTag("news_customize_feed")
            .clip(RoundedCornerShape(16.dp)).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(uiString(R.string.news_feed_customize), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(uiString(R.string.news_feed_customize_description), color = colors.onSurfaceVariant, fontSize = 13.sp)
            }
            val accent = colors.primary
            val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
            Canvas(Modifier.size(24.dp)) {
                val direction = if (rtl) -1f else 1f
                val center = Offset(size.width / 2, size.height / 2)
                val tip = center + Offset(direction * 7.dp.toPx(), 0f)
                val stroke = 1.8.dp.toPx()
                drawLine(accent, center - Offset(direction * 7.dp.toPx(), 0f), tip, stroke)
                drawLine(accent, tip, tip + Offset(-direction * 5.dp.toPx(), -5.dp.toPx()), stroke)
                drawLine(accent, tip, tip + Offset(-direction * 5.dp.toPx(), 5.dp.toPx()), stroke)
            }
        }
    }
}

@Composable
private fun NewsStoryItem(story: FeedStory, featured: Boolean, enabled: Boolean, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val relativeTime = remember(story.time) { GoogleNewsFeed.formatRelativeTime(story.time) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onOpen)
            .padding(bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (featured) NewsLeadArtwork() else Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                story.source,
                modifier = Modifier.weight(1f),
                color = colors.onSurfaceVariant,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (relativeTime.isNotBlank()) {
                Text(relativeTime, modifier = Modifier.widthIn(max = 140.dp), color = colors.onSurfaceVariant,
                    fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Text(
            story.title,
            modifier = if (featured) Modifier.semantics { heading() } else Modifier,
            fontSize = if (featured) 25.sp else 18.sp,
            lineHeight = if (featured) 30.sp else 24.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Decorative on-device cover, not a photograph of the story. RSS does not reliably supply one. */
@Composable
private fun NewsLeadArtwork() {
    val colors = MaterialTheme.colorScheme
    val accent = colors.primary
    Canvas(
        Modifier.fillMaxWidth().heightIn(max = 240.dp).aspectRatio(1.9f)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(colors.surface, colors.surfaceVariant, colors.surface))),
    ) {
        val radius = size.minDimension
        val rightEdge = Offset(size.width * .72f, size.height * .42f)
        repeat(5) { ring ->
            drawCircle(accent.copy(alpha = .20f - ring * .022f), radius * (.24f + ring * .14f),
                rightEdge, style = Stroke(1.dp.toPx()))
        }
        val start = Offset(size.width * .10f, size.height * .62f)
        repeat(3) { index ->
            val offset = Offset(0f, index * size.height * .085f)
            drawLine(
                accent.copy(alpha = .60f - .12f * index), start + offset,
                start + offset + Offset(size.width * (.28f - index * .04f), 0f),
                strokeWidth = 2.dp.toPx(),
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            )
        }
    }
}
