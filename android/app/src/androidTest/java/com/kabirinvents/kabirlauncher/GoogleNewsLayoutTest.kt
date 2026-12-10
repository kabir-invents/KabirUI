package com.kabirinvents.kabirlauncher

import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GoogleNewsLayoutTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun topicBarStaysPinnedAndChangesSelection() {
        compose.runOnUiThread {
            compose.activity.setContent {
                var topic by remember { mutableStateOf("For you") }
                GoogleNewsFeedContent(
                    selected = topic, stories = stories, loading = false,
                    onSelectTopic = { topic = it }, onCustomize = {}, onRetry = {},
                    onSearch = {}, onOpenGoogleNews = {}, onOpenStory = {},
                )
            }
        }

        val bar = compose.onNodeWithTag("news_topic_bar").assertIsDisplayed()
        val initialTop = bar.fetchSemanticsNode().boundsInRoot.top
        compose.onNodeWithTag("news_topic_for_you").assertIsSelected()
        compose.onNodeWithTag("today_page").performScrollToNode(hasText(stories.last().title))
        bar.assertIsDisplayed()
        assertEquals(initialTop, bar.fetchSemanticsNode().boundsInRoot.top, 0.5f)
        compose.onNodeWithTag("news_topic_technology").performClick().assertIsSelected()
        compose.onNodeWithTag("news_topic_for_you").assertIsNotSelected()
        compose.onNodeWithText(stories.first().title).assertIsDisplayed()
    }

    @Test fun customizeAndRetryStayAvailableOnEmptyFeed() {
        var customizeCount = 0
        var retryCount = 0
        compose.runOnUiThread {
            compose.activity.setContent {
                GoogleNewsFeedContent(
                    selected = "Business", stories = emptyList(), loading = false,
                    onSelectTopic = {}, onCustomize = { customizeCount++ }, onRetry = { retryCount++ },
                    onSearch = {}, onOpenGoogleNews = {}, onOpenStory = {},
                )
            }
        }

        val feed = compose.onNodeWithTag("today_page")
        val retryLabel = uiString(R.string.try_again)
        feed.performScrollToNode(hasText(retryLabel))
        compose.onNodeWithText(retryLabel).performClick()
        feed.performScrollToNode(hasTestTag("news_customize_feed"))
        compose.onNodeWithTag("news_customize_feed").performClick()
        compose.runOnIdle {
            assertEquals(1, retryCount)
            assertEquals(1, customizeCount)
        }
    }

    companion object {
        private val stories = List(16) { index ->
            FeedStory("Test headline ${index + 1}", "Test source", "https://example.com/news/${index + 1}", "")
        }
    }
}
