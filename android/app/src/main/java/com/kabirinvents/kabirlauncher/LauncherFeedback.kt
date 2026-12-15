package com.kabirinvents.kabirlauncher

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

internal const val KABIRUI_CONTACT_EMAIL = "kabirinvents@kabirinvents.com"

internal enum class ContactEmailKind {
    SUPPORT,
    BUG,
    FEEDBACK,
}

internal enum class ContactEmailError {
    SUPPORT_MESSAGE_REQUIRED,
    BUG_DESCRIPTION_REQUIRED,
    FEEDBACK_REQUIRED,
    MESSAGE_TOO_LONG,
    STEPS_TOO_LONG,
    TOPIC_TOO_LONG,
}

internal data class ContactEmailDraft(
    val to: String = KABIRUI_CONTACT_EMAIL,
    val subject: String,
    val body: String,
)

internal data class ContactDeviceInfo(
    val appVersion: String,
    val androidVersion: String,
    val apiLevel: Int,
    val deviceModel: String,
    val locale: String,
)

internal fun validateContactEmailInput(
    kind: ContactEmailKind,
    topic: String,
    message: String,
    steps: String,
    rating: Int?,
): ContactEmailError? = when (kind) {
    ContactEmailKind.SUPPORT -> when {
        topic.trim().length > 100 -> ContactEmailError.TOPIC_TOO_LONG
        message.isBlank() -> ContactEmailError.SUPPORT_MESSAGE_REQUIRED
        message.length > 2000 -> ContactEmailError.MESSAGE_TOO_LONG
        else -> null
    }
    ContactEmailKind.BUG -> when {
        message.isBlank() -> ContactEmailError.BUG_DESCRIPTION_REQUIRED
        message.length > 2000 -> ContactEmailError.MESSAGE_TOO_LONG
        steps.length > 2000 -> ContactEmailError.STEPS_TOO_LONG
        else -> null
    }
    ContactEmailKind.FEEDBACK -> when {
        (rating == null || rating !in 1..5) && message.isBlank() -> ContactEmailError.FEEDBACK_REQUIRED
        message.length > 1200 -> ContactEmailError.MESSAGE_TOO_LONG
        else -> null
    }
}

internal fun buildContactEmail(
    kind: ContactEmailKind,
    topic: String = "",
    message: String = "",
    steps: String = "",
    rating: Int? = null,
    info: ContactDeviceInfo,
): ContactEmailDraft {
    val cleanTopic = topic.trim()
    val cleanMessage = message.trim()
    val cleanSteps = steps.trim()
    val validRating = rating?.takeIf { it in 1..5 }

    return when (kind) {
        ContactEmailKind.SUPPORT -> {
            val subject = if (cleanTopic.isNotEmpty()) "[KabirUI Support] $cleanTopic"
            else "[KabirUI Support] Help request"
            val body = buildString {
                appendLine("Support Request")
                appendLine()
                if (cleanTopic.isNotEmpty()) {
                    appendLine("Topic: $cleanTopic")
                    appendLine()
                }
                appendLine("Message:")
                appendLine(cleanMessage)
                appendLine()
                appendLine("---")
                appendLine("App: KabirUI ${info.appVersion}")
                appendLine("Android: ${info.androidVersion} (API ${info.apiLevel})")
                appendLine("Device: ${info.deviceModel}")
                append("Language: ${info.locale}")
            }
            ContactEmailDraft(subject = subject, body = body)
        }
        ContactEmailKind.BUG -> {
            val summary = cleanMessage.lineSequence().firstOrNull()?.trim().orEmpty().take(60)
            val subject = if (summary.isNotEmpty()) "[KabirUI Bug] $summary"
            else "[KabirUI Bug] Bug report"
            val body = buildString {
                appendLine("Bug Report")
                appendLine()
                appendLine("What happened:")
                appendLine(cleanMessage)
                if (cleanSteps.isNotEmpty()) {
                    appendLine()
                    appendLine("Steps to reproduce:")
                    appendLine(cleanSteps)
                }
                appendLine()
                appendLine("---")
                appendLine("App: KabirUI ${info.appVersion}")
                appendLine("Android: ${info.androidVersion} (API ${info.apiLevel})")
                appendLine("Device: ${info.deviceModel}")
                append("Language: ${info.locale}")
            }
            ContactEmailDraft(subject = subject, body = body)
        }
        ContactEmailKind.FEEDBACK -> {
            val subject = if (validRating != null) "[KabirUI Feedback] $validRating/5"
            else "[KabirUI Feedback] App feedback"
            val body = buildString {
                appendLine("Feedback")
                appendLine()
                if (validRating != null) {
                    appendLine("Rating: $validRating / 5")
                }
                if (cleanMessage.isNotEmpty()) {
                    if (validRating != null) appendLine()
                    appendLine("Message:")
                    appendLine(cleanMessage)
                }
                appendLine()
                appendLine("---")
                appendLine("App: KabirUI ${info.appVersion}")
                append("Language: ${info.locale}")
            }
            ContactEmailDraft(subject = subject, body = body)
        }
    }
}

internal fun buildMailtoUriString(draft: ContactEmailDraft): String {
    fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")
    return "mailto:${draft.to}?subject=${encode(draft.subject)}&body=${encode(draft.body)}"
}

internal object LauncherFeedbackClient {
    fun deviceInfo(context: Context, versionName: String): ContactDeviceInfo {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val device = when {
            manufacturer.isBlank() -> model.ifBlank { "Android" }
            model.startsWith(manufacturer, ignoreCase = true) -> model
            else -> "$manufacturer $model".trim()
        }
        return ContactDeviceInfo(
            appVersion = versionName.ifBlank { appVersion(context) }.take(32),
            androidVersion = Build.VERSION.RELEASE.orEmpty().ifBlank { "Unknown" },
            apiLevel = Build.VERSION.SDK_INT,
            deviceModel = device,
            locale = locale(context),
        )
    }

    fun appVersion(context: Context): String =
        runCatching {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, 0)
            }
            info.versionName
        }
            .getOrNull()
            ?.take(32)
            .orEmpty()
            .ifBlank { KabirUIChangelog.VERSION_NAME }

    fun locale(context: Context): String {
        val selected = runCatching { KabirLanguages.activeLanguageTags(context) }
            .getOrNull()
            ?.substringBefore(',')
            .orEmpty()
        return selected.ifBlank {
            runCatching { context.resources.configuration.locales[0]?.toLanguageTag() }
                .getOrNull()
                ?.takeIf(String::isNotBlank)
                ?: Locale.getDefault().toLanguageTag()
        }.take(64)
    }
}

@Composable
internal fun LauncherFeedbackSection(versionName: String) {
    var activeKind by remember { mutableStateOf<ContactEmailKind?>(null) }
    var fallbackDraft by remember { mutableStateOf<ContactEmailDraft?>(null) }
    val context = LocalContext.current

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.testTag("launcher_feedback_section"),
    ) {
        Text(
            uiString(R.string.contact_section_title),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            uiString(R.string.contact_section_copy),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        OutlinedButton(
            onClick = { activeKind = ContactEmailKind.SUPPORT },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("contact_email_support"),
        ) {
            Text(uiString(R.string.contact_email_support))
        }
        OutlinedButton(
            onClick = { activeKind = ContactEmailKind.BUG },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("contact_email_bug"),
        ) {
            Text(uiString(R.string.contact_email_bug))
        }
        OutlinedButton(
            onClick = { activeKind = ContactEmailKind.FEEDBACK },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("contact_email_feedback"),
        ) {
            Text(uiString(R.string.contact_email_feedback))
        }
        OutlinedButton(
            onClick = {
                val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/kabir-invents/KabirUI/issues/new/choose"))
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("contact_github_issues"),
        ) {
            Text("Report on GitHub Issues")
        }
    }

    activeKind?.let { kind ->
        ContactEmailComposerDialog(
            kind = kind,
            versionName = versionName,
            onDismiss = { activeKind = null },
            onOpenEmail = { draft ->
                activeKind = null
                if (!openMailtoDraft(context, draft)) {
                    fallbackDraft = draft
                }
            },
        )
    }

    fallbackDraft?.let { draft ->
        AlertDialog(
            onDismissRequest = { fallbackDraft = null },
            title = { Text(uiString(R.string.contact_no_email_app_title)) },
            text = {
                Text(
                    uiFormat(R.string.contact_no_email_app_body, "email" to draft.to),
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        copyDraftToClipboard(context, draft)
                        fallbackDraft = null
                    },
                    modifier = Modifier.testTag("contact_copy_draft"),
                ) {
                    Text(uiString(R.string.contact_copy_email))
                }
            },
            dismissButton = {
                TextButton(onClick = { fallbackDraft = null }) {
                    Text(uiString(R.string.cancel))
                }
            },
            modifier = Modifier.testTag("contact_no_email_dialog"),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContactEmailComposerDialog(
    kind: ContactEmailKind,
    versionName: String,
    onDismiss: () -> Unit,
    onOpenEmail: (ContactEmailDraft) -> Unit,
) {
    var topic by remember(kind) { mutableStateOf("") }
    var message by remember(kind) { mutableStateOf("") }
    var steps by remember(kind) { mutableStateOf("") }
    var rating by remember(kind) { mutableIntStateOf(0) }
    var inputError by remember(kind) { mutableStateOf<ContactEmailError?>(null) }
    val context = LocalContext.current

    fun composeAndOpen() {
        val error = validateContactEmailInput(
            kind = kind,
            topic = topic,
            message = message,
            steps = steps,
            rating = rating.takeIf { it in 1..5 },
        )
        inputError = error
        if (error != null) return
        val draft = buildContactEmail(
            kind = kind,
            topic = topic,
            message = message,
            steps = steps,
            rating = rating.takeIf { it in 1..5 },
            info = LauncherFeedbackClient.deviceInfo(context, versionName),
        )
        onOpenEmail(draft)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                uiString(
                    when (kind) {
                        ContactEmailKind.SUPPORT -> R.string.contact_email_support
                        ContactEmailKind.BUG -> R.string.contact_email_bug
                        ContactEmailKind.FEEDBACK -> R.string.contact_email_feedback
                    },
                ),
            )
        },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (kind) {
                    ContactEmailKind.SUPPORT -> {
                        OutlinedTextField(
                            value = topic,
                            onValueChange = { topic = it.take(100); inputError = null },
                            label = { Text(uiString(R.string.contact_topic_optional)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("contact_support_topic"),
                        )
                        OutlinedTextField(
                            value = message,
                            onValueChange = { message = it.take(2000); inputError = null },
                            label = { Text(uiString(R.string.contact_support_message_label)) },
                            minLines = 4,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth().testTag("contact_support_message"),
                        )
                    }
                    ContactEmailKind.BUG -> {
                        OutlinedTextField(
                            value = message,
                            onValueChange = { message = it.take(2000); inputError = null },
                            label = { Text(uiString(R.string.feedback_bug_description_label)) },
                            minLines = 4,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth().testTag("feedback_bug_description"),
                        )
                        OutlinedTextField(
                            value = steps,
                            onValueChange = { steps = it.take(2000); inputError = null },
                            label = { Text(uiString(R.string.feedback_bug_steps_label)) },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth().testTag("feedback_bug_steps"),
                        )
                    }
                    ContactEmailKind.FEEDBACK -> {
                        Text(
                            kabirBrandStyledText(uiString(R.string.feedback_rating_prompt)),
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            (1..5).forEach { star ->
                                TextButton(
                                    onClick = {
                                        rating = star
                                        inputError = null
                                    },
                                    modifier = Modifier
                                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .semantics {
                                            contentDescription = uiString(R.string.feedback_star_description, star)
                                            role = Role.RadioButton
                                            selected = rating == star
                                        }
                                        .testTag("feedback_star_$star"),
                                ) {
                                    Text(
                                        if (star <= rating) "★" else "☆",
                                        fontSize = 30.sp,
                                        color = if (star <= rating) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = message,
                            onValueChange = { message = it.take(1200); inputError = null },
                            label = { Text(uiString(R.string.feedback_comment_label)) },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth().testTag("feedback_rating_comment"),
                        )
                    }
                }
                Text(
                    uiFormat(R.string.contact_opens_email_note, "email" to KABIRUI_CONTACT_EMAIL),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                inputErrorText(inputError)?.let { errorRes ->
                    Text(
                        uiString(errorRes),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("feedback_error"),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = ::composeAndOpen,
                modifier = Modifier.testTag("feedback_submit"),
            ) {
                Text(uiString(R.string.contact_open_email_app))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(uiString(R.string.cancel))
            }
        },
        modifier = Modifier.testTag("feedback_form_dialog"),
    )
}

private fun inputErrorText(error: ContactEmailError?): Int? = when (error) {
    ContactEmailError.SUPPORT_MESSAGE_REQUIRED -> R.string.contact_support_required_error
    ContactEmailError.BUG_DESCRIPTION_REQUIRED -> R.string.feedback_empty_bug_error
    ContactEmailError.FEEDBACK_REQUIRED -> R.string.contact_feedback_required_error
    ContactEmailError.MESSAGE_TOO_LONG -> R.string.feedback_too_long_description
    ContactEmailError.STEPS_TOO_LONG -> R.string.feedback_too_long_steps
    ContactEmailError.TOPIC_TOO_LONG -> R.string.contact_topic_too_long
    null -> null
}

private fun openMailtoDraft(context: Context, draft: ContactEmailDraft): Boolean {
    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse(buildMailtoUriString(draft))).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

private fun copyDraftToClipboard(context: Context, draft: ContactEmailDraft) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    val text = "To: ${draft.to}\nSubject: ${draft.subject}\n\n${draft.body}"
    clipboard.setPrimaryClip(ClipData.newPlainText("KabirUI email", text))
}
