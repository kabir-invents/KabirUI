package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class IntroReleaseRow(val area: Int, val before: Int, val after: Int)

// The six rows from the website's release comparison, available offline during setup.
private val releaseChanges = listOf(
    IntroReleaseRow(R.string.intro_change_stability, R.string.intro_old_stability, R.string.intro_new_stability),
    IntroReleaseRow(R.string.intro_change_setup, R.string.intro_old_setup, R.string.intro_new_setup),
    IntroReleaseRow(R.string.intro_change_widgets, R.string.intro_old_widgets, R.string.intro_new_widgets),
    IntroReleaseRow(R.string.intro_change_search, R.string.intro_old_search, R.string.intro_new_search),
    IntroReleaseRow(R.string.intro_change_drawer, R.string.intro_old_drawer, R.string.intro_new_drawer),
    IntroReleaseRow(R.string.intro_change_tools, R.string.intro_old_tools, R.string.intro_new_tools)
)

@Composable
internal fun WhatsNewInSix() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("intro_whats_new")) {
        IntroLabel("KABIRUI 6")
        IntroTitle(uiString(R.string.intro_whats_new))
        IntroCopy(uiString(R.string.intro_whats_new_copy))
        Spacer(Modifier.height(18.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFF141618))) {
            Row(Modifier.fillMaxWidth().background(Color(0xFF20272C)).padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("5.2.0", Modifier.weight(1f), color = IntroSecondaryGrey, fontWeight = FontWeight.SemiBold)
                Text("6.0.0", Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Bold)
            }
            releaseChanges.forEach { change ->
                HorizontalDivider(color = Color.White.copy(alpha = .11f))
                Column(Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                    Text(uiString(change.area), color = Color(0xFFA8DBD1), fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth().padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(uiString(change.before), Modifier.weight(1f), color = IntroSecondaryGrey, fontSize = 13.sp, lineHeight = 18.sp)
                        Text(uiString(change.after), Modifier.weight(1f), color = Color.White, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}
