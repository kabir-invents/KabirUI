package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherFeedbackTest {
    private val sampleInfo = ContactDeviceInfo(
        appVersion = "6.0.0",
        androidVersion = "17",
        apiLevel = 37,
        deviceModel = "Samsung SM-A366B",
        locale = "en-US",
    )

    @Test
    fun validatesSupportBugFeedbackAndNewsletterInputs() {
        assertEquals(
            ContactEmailError.SUPPORT_MESSAGE_REQUIRED,
            validateContactEmailInput(ContactEmailKind.SUPPORT, "Widgets", "   ", "", null),
        )
        assertNull(validateContactEmailInput(ContactEmailKind.SUPPORT, "Widgets", "Need help with weather", "", null))

        assertEquals(
            ContactEmailError.BUG_DESCRIPTION_REQUIRED,
            validateContactEmailInput(ContactEmailKind.BUG, "", "  ", "", null),
        )
        assertNull(validateContactEmailInput(ContactEmailKind.BUG, "", "Widget is blank", "Open picker", null))

        assertEquals(
            ContactEmailError.FEEDBACK_REQUIRED,
            validateContactEmailInput(ContactEmailKind.FEEDBACK, "", "  ", "", null),
        )
        assertNull(validateContactEmailInput(ContactEmailKind.FEEDBACK, "", "", "", 5))
        assertNull(validateContactEmailInput(ContactEmailKind.FEEDBACK, "", "Great launcher", "", null))

        assertNull(validateContactEmailInput(ContactEmailKind.NEWSLETTER, "", "", "", null))
        assertEquals(
            ContactEmailError.TOPIC_TOO_LONG,
            validateContactEmailInput(ContactEmailKind.NEWSLETTER, "a".repeat(101), "", "", null),
        )
    }

    @Test
    fun buildsReadableSupportBugFeedbackAndNewsletterEmails() {
        val support = buildContactEmail(
            kind = ContactEmailKind.SUPPORT,
            topic = "Home Modes",
            message = "How do I add a second mode?",
            info = sampleInfo,
        )
        assertEquals(KABIRUI_CONTACT_EMAIL, support.to)
        assertEquals("[KabirUI Support] Home Modes", support.subject)
        assertTrue(support.body.contains("Support Request"))
        assertTrue(support.body.contains("Topic: Home Modes"))
        assertTrue(support.body.contains("How do I add a second mode?"))
        assertTrue(support.body.contains("App: KabirUI 6.0.0"))
        assertTrue(support.body.contains("Device: Samsung SM-A366B"))

        val bug = buildContactEmail(
            kind = ContactEmailKind.BUG,
            message = "Weather tile stays empty",
            steps = "Turn on auto location indoors",
            info = sampleInfo,
        )
        assertEquals("[KabirUI Bug] Weather tile stays empty", bug.subject)
        assertTrue(bug.body.contains("Steps to reproduce:"))
        assertTrue(bug.body.contains("Turn on auto location indoors"))

        val feedback = buildContactEmail(
            kind = ContactEmailKind.FEEDBACK,
            rating = 5,
            message = "Love the AMOLED look",
            info = sampleInfo,
        )
        assertEquals("[KabirUI Feedback] 5/5", feedback.subject)
        assertTrue(feedback.body.contains("Rating: 5 / 5"))
        assertTrue(feedback.body.contains("Love the AMOLED look"))

        val newsletter = buildContactEmail(
            kind = ContactEmailKind.NEWSLETTER,
            topic = "Kabir",
            newsletterTopics = listOf("New releases", "Wallpapers"),
            info = sampleInfo,
        )
        assertEquals("[KabirUI Newsletter] Subscribe", newsletter.subject)
        assertTrue(newsletter.body.contains("Name: Kabir"))
        assertTrue(newsletter.body.contains("Topics: New releases, Wallpapers"))
    }

    @Test
    fun encodesMailtoUriCleanly() {
        val draft = ContactEmailDraft(
            subject = "[KabirUI Support] Hello World",
            body = "Line 1\nLine 2",
        )
        val uri = buildMailtoUriString(draft)
        assertTrue(uri.startsWith("mailto:kabirinvents@kabirinvents.com?subject="))
        assertTrue(uri.contains("%20"))
        assertTrue(!uri.contains("+"))
    }
}
