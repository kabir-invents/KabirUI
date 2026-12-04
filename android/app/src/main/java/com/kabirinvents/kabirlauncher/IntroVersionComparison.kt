package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
        Spacer(Modifier.height(20.dp))
        val fontScale = LocalDensity.current.fontScale
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val stackVersions = maxWidth < 310.dp || fontScale > 1.15f
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                releaseChanges.forEach { change ->
                    ReleaseChangeCard(change, stackVersions)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ReleaseChangeCard(change: IntroReleaseRow, stackVersions: Boolean) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth()
            .clip(shape)
            .background(Color(0xFF141414))
            .border(1.dp, Color(0xFF2C2C2C), shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Text(
            text = uiString(change.area),
            modifier = Modifier.semantics { heading() },
            color = Color.White,
            fontFamily = IntroGeistSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 21.sp
        )
        if (stackVersions) {
            ReleaseVersion("5.2.0", change.before, isCurrent = false)
            ReleaseVersion("6.0.0", change.after, isCurrent = true)
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ReleaseVersion("5.2.0", change.before, isCurrent = false, modifier = Modifier.weight(1f))
                ReleaseVersion("6.0.0", change.after, isCurrent = true, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ReleaseVersion(version: String, copy: Int, isCurrent: Boolean, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        val labelShape = RoundedCornerShape(6.dp)
        Text(
            text = version,
            modifier = Modifier.clip(labelShape)
                .background(Color(if (isCurrent) 0xFFEDEDED else 0xFF272727))
                .padding(horizontal = 7.dp, vertical = 3.dp),
            color = if (isCurrent) Color.Black else Color(0xFFD6D6D6),
            fontFamily = IntroGeistSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            lineHeight = 16.sp
        )
        Text(
            text = uiString(copy),
            color = if (isCurrent) Color(0xFFF2F2F2) else Color(0xFFBBBBBB),
            fontFamily = IntroGeistSans,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
    }
}
