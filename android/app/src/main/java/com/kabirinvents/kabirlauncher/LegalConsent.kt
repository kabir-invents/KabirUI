package com.kabirinvents.kabirlauncher

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal const val LEGAL_CONSENT_REVISION = "2026-10-12"
private const val PRIVACY_POLICY_URL = "https://kabirui.kabirinvents.com/privacy.html"
private const val TERMS_URL = "https://kabirui.kabirinvents.com/terms.html"

@Composable
internal fun LegalConsentScreen(activity: MainActivity, onAccept: () -> Unit, embedded: Boolean = false) {
    var privacyAccepted by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var termsAccepted by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }

    FocusedTheme(activity) {
        Surface(Modifier.fillMaxSize(), color = Color.Black) {
            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                Column(
                    if (embedded) Modifier.fillMaxSize().padding(vertical = 4.dp)
                    else Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    Text(
                        "KabirUI",
                        fontFamily = IntroGeistSans,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = IntroSecondaryGrey
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            uiString(R.string.before_you_continue),
                            fontFamily = IntroGeistSans,
                            fontSize = 30.sp,
                            lineHeight = 36.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            uiString(R.string.legal_review_copy),
                            fontFamily = IntroGeistSans,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = IntroSecondaryGrey
                        )
                    }
                    ConsentDocumentCard(
                        title = uiString(R.string.privacy_policy),
                        description = uiString(R.string.legal_privacy_desc),
                        checked = privacyAccepted,
                        onCheckedChange = { privacyAccepted = it },
                        onRead = { activity.openLegalDocument(PRIVACY_POLICY_URL) }
                    )
                    ConsentDocumentCard(
                        title = uiString(R.string.terms_of_use),
                        description = uiString(R.string.legal_terms_desc),
                        checked = termsAccepted,
                        onCheckedChange = { termsAccepted = it },
                        onRead = { activity.openLegalDocument(TERMS_URL) }
                    )
                    Text(
                        uiString(R.string.legal_website_note),
                        fontFamily = IntroGeistSans,
                        fontSize = 13.sp,
                        color = IntroSecondaryGrey
                    )
                }
                Surface(
                    onClick = onAccept,
                    enabled = privacyAccepted && termsAccepted,
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp).heightIn(min = 52.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0A0A0A),
                    border = BorderStroke(
                        1.dp,
                        Color.White.copy(alpha = if (privacyAccepted && termsAccepted) 0.85f else 0.18f)
                    )
                ) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 15.dp), contentAlignment = Alignment.Center) {
                        Text(
                            uiString(R.string.agree_and_continue),
                            fontFamily = IntroGeistSans,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            color = Color.White.copy(alpha = if (privacyAccepted && termsAccepted) 1f else 0.35f)
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun ConsentDocumentCard(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onRead: () -> Unit
) {
    val localizedTitle = uiText(title)
    val localizedDescription = uiText(description)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = .045f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = .10f))
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.semantics {
                    contentDescription = uiFormat(R.string.agree_to_the_title, "title" to localizedTitle)
                },
            )
            Column(
                Modifier
                    .weight(1f)
                    .clickable { onCheckedChange(!checked) },
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    uiFormat(R.string.i_agree_to_the_title, "title" to localizedTitle),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(localizedDescription, fontSize = 13.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onRead, modifier = Modifier.align(Alignment.Start)) {
                    Text(uiFormat(R.string.read_title, "title" to localizedTitle))
                }
            }
        }
    }
}

private fun MainActivity.openLegalDocument(url: String) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}
