package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertEquals
import org.junit.Test

class GoogleNewsFeedTest {
    @Test
    fun forYouAggregationUsesSelectedTopicsAndKeepsNewestDuplicate() {
        val sharedUrl = "https://news.example/shared"
        val olderStory = FeedStory(
            title = "Older technology headline",
            source = "Technology source",
            url = sharedUrl,
            time = "Tue, 17 Nov 2026 08:00:00 GMT",
        )
        val newerDuplicate = FeedStory(
            title = "Newer world headline",
            source = "World source",
            url = sharedUrl,
            time = "Wed, 18 Nov 2026 08:00:00 GMT",
        )
        val newestStory = FeedStory(
            title = "Latest world headline",
            source = "World source",
            url = "https://news.example/latest",
            time = "Wed, 18 Nov 2026 09:00:00 GMT",
        )
        val unselectedStory = FeedStory(
            title = "Unselected business headline",
            source = "Business source",
            url = "https://news.example/business",
            time = "Thu, 19 Nov 2026 09:00:00 GMT",
        )

        val result = aggregateForYouStories(
            storiesByTopic = mapOf(
                "Technology" to listOf(olderStory),
                "World" to listOf(newerDuplicate, newestStory),
                "Business" to listOf(unselectedStory),
            ),
            selectedTopics = setOf("Technology", "World"),
        )

        assertEquals(listOf(newestStory, newerDuplicate), result)
    }

    @Test
    fun interestNormalizationRejectsForYouAndUnknownTopics() {
        assertEquals(
            setOf("Technology", "World"),
            normalizeGoogleNewsInterests(listOf("For you", "Technology", "World", "Unknown")),
        )
    }

    @Test
    fun forYouAggregationRespectsResultLimit() {
        val stories = (1..3).map { index ->
            FeedStory(
                title = "Headline $index",
                source = "Technology source",
                url = "https://news.example/$index",
                time = "Wed, 18 Nov 2026 0${index}:00:00 GMT",
            )
        }

        assertEquals(
            listOf(stories[2]),
            aggregateForYouStories(mapOf("Technology" to stories), setOf("Technology"), limit = 1),
        )
    }
}
