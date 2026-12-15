package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun WhatsNewInSix() {
    Column(
        Modifier.fillMaxSize().testTag("intro_whats_new").verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IntroTitle(uiString(R.string.release65_heading))
        KabirUIChangelog.localizedChanges().forEachIndexed { index, change ->

            Column(
                Modifier.fillMaxWidth().testTag("release_card_$index")
                    .background(Color(0xFF202226), RoundedCornerShape(18.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    change.title, modifier = Modifier.semantics { heading() }, color = Color.White,
                    fontFamily = IntroGeistSans, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 25.sp
                )
                Text(change.detail, color = Color(0xFFCCCCCC), fontFamily = IntroGeistSans, fontSize = 15.sp, lineHeight = 22.sp)
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}
