package com.kabirinvents.kabirlauncher

import android.util.Xml
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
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

private val googleNewsCard = KabirDesign.chromeRaised
private val googleNewsChip = Color(0xFF202020)
private val googleNewsText = KabirDesign.chromeText
private val googleNewsSecondary = KabirDesign.chromeSecondary
private val googleNewsMuted = Color(0xFF737373)
private val googleNewsBorder = KabirDesign.chromeOutline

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
                color = if (selected) googleNewsText else googleNewsSecondary)
        }
        Spacer(Modifier.fillMaxWidth().height(2.dp).background(if (selected) googleNewsText else Color.Transparent))
    }
}
private const val GOOGLE_NEWS_WEB_URL = "https://news.google.com"

@Composable
internal fun GoogleFeedPage(
    activity: MainActivity,
    preview: Boolean = false,
    onOpenNewsSettings: () -> Unit = {},
) {
    val categories = googleNewsTopics
    var selected by remember(activity.todayNewsTopic) {
        mutableStateOf(activity.todayNewsTopic.takeIf { it in categories } ?: categories.first())
    }
    var stories by remember { mutableStateOf<List<FeedStory>>(emptyList()) }
    var loading by remember { mutableStateOf(!preview) }
    var failed by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    val contrast = activity.highContrast
    val googleNewsAccent = MaterialTheme.colorScheme.primary

    LaunchedEffect(preview, selected, refresh, activity.todayNewsInterests) {
        if (preview) {
            stories = listOf(
                FeedStory("Markets steady as tech leads gains", "Reuters", "https://news.google.com/preview/markets", "Tue, 06 Nov 2026 08:00:00 GMT"),
                FeedStory("A quieter way to catch up on the day", "KabirUI", "https://news.google.com/preview/quiet", "Tue, 06 Nov 2026 07:30:00 GMT"),
                FeedStory("Science briefs you can skim in a minute", "AP", "https://news.google.com/preview/science", "Tue, 06 Nov 2026 07:00:00 GMT")
            )
            loading = false
            failed = false
            return@LaunchedEffect
        }
        loading = true
        failed = false
        stories = if (selected == "For you") {
            GoogleNewsFeed.loadForYou(activity.todayNewsInterests)
        } else {
            GoogleNewsFeed.load(selected)
        }
        failed = stories.isEmpty()
        loading = false
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = googleNewsBackground,
        contentColor = googleNewsText,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag(if (preview) "market_today_page_example" else "today_page"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item("feed_header") {
                Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    Text(
                        uiString(R.string.google_news),
                        modifier = Modifier.fillMaxWidth(),
                        fontSize = 40.sp, lineHeight = 44.sp, letterSpacing = (-1.5).sp,
                        fontWeight = FontWeight.Medium,
                        color = googleNewsText,
                    )
                    if (!preview) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextButton(
                            onClick = { activity.searchWeb(if (selected == "For you") "news" else selected) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                        ) { Text(uiString(R.string.search), color = googleNewsSecondary, fontSize = 12.sp) }
                        TextButton(
                            onClick = { activity.openHttpUrl(GOOGLE_NEWS_WEB_URL, from = "news") },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                        ) { Text(uiString(R.string.news_open_google_news), color = googleNewsAccent, fontSize = 12.sp) }
                    }
                }
            }
            item("feed_categories") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.forEach { category ->
                        val isSelected = selected == category
                        NewsTopicChip(googleNewsTopicLabel(category), selected = isSelected, enabled = !preview) {
                            selected = category
                            activity.saveGoogleNewsTopic(category)
                        }
                    }
                }
            }
            if (!preview && selected == "For you") {
                item("feed_topic_settings") {
                    TextButton(onClick = onOpenNewsSettings) {
                        Text(uiString(R.string.news_for_you_topics), color = googleNewsAccent)
                    }
                }
            }
            if (loading) item("feed_loading") {
                Column(Modifier.fillMaxWidth().padding(top = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = googleNewsAccent, modifier = Modifier.size(26.dp), strokeWidth = 2.dp)
                    Text(uiString(R.string.loading_stories), color = googleNewsSecondary, modifier = Modifier.padding(top = 12.dp), fontSize = 13.sp)
                }
            } else if (failed) item("feed_empty") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = googleNewsCard,
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (contrast) googleNewsSecondary else googleNewsBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(uiString(R.string.your_feed_is_unavailable), color = googleNewsText, fontWeight = FontWeight.Medium)
                        Text(uiString(R.string.check_your_connection_and_try_again), color = googleNewsSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp))
                        TextButton(onClick = { refresh++ }, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)) {
                            Text(uiString(R.string.try_again), color = googleNewsAccent)
                        }
                    }
                }
            } else items(stories, key = { "${it.url}\u0000${it.title}" }) { story ->
                val lead = story == stories.firstOrNull()
                val headlineColor = googleNewsText
                val metadataColor = googleNewsSecondary
                val relativeTime = remember(story.time) { GoogleNewsFeed.formatRelativeTime(story.time) }
                Surface(
                    shape = RoundedCornerShape(if (lead) 18.dp else 0.dp),
                    color = if (lead) googleNewsCard else googleNewsBackground,
                    
                    modifier = Modifier.fillMaxWidth().clickable(enabled = !preview) {
                        activity.openHttpUrl(story.url, from = "news")
                    },
                ) {
                    Column(Modifier.padding(horizontal = if (lead) 20.dp else 0.dp, vertical = if (lead) 24.dp else 6.dp)) {
                        if (!lead) HorizontalDivider(Modifier.padding(bottom = 14.dp), color = if (contrast) googleNewsSecondary else googleNewsBorder)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(story.source, color = metadataColor, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (relativeTime.isNotBlank()) {
                                Text("·", color = metadataColor, fontSize = 12.sp)
                                Text(relativeTime, color = metadataColor, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Text(
                            story.title,
                            color = headlineColor,
                            fontSize = if (lead) 29.sp else 20.sp,
                            lineHeight = if (lead) 34.sp else 26.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(top = 8.dp),
                            maxLines = if (lead) Int.MAX_VALUE else 5,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

        }
    }
}
