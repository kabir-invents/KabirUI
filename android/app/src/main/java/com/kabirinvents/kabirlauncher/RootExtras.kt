package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal object RootShell {
    fun isRootAvailable(): Boolean = runCatching {
        val proc = ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start()
        val out = proc.inputStream.bufferedReader().readText()
        proc.waitFor() == 0 && out.contains("uid=0")
    }.getOrDefault(false)

    fun run(cmd: String): Boolean = runCatching {
        val proc = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
        proc.waitFor() == 0
    }.getOrDefault(false)
}

@Composable
internal fun RootExtrasSection(a: MainActivity) {
    val scope = rememberCoroutineScope()
    var rootChecking by remember { mutableStateOf(true) }
    var hasRoot by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        hasRoot = withContext(Dispatchers.IO) { RootShell.isRootAvailable() }
        rootChecking = false
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Root extras", fontSize = 16.sp, fontWeight = FontWeight.Medium)
        when {
            rootChecking -> {
                RootFlatCard("Checking root (su)", "Verifying local superuser access...")
            }
            !hasRoot -> {
                RootFlatCard(
                    "Root extras unavailable",
                    "Root access (su) was not detected on this device. Root tools stay hidden."
                )
            }
            else -> {
                RootFlatActionRow(
                    title = "RAM boost",
                    subtitle = "Drop kernel page caches and kill background apps",
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            val ok = RootShell.run("sync; echo 3 > /proc/sys/vm/drop_caches; am kill-all")
                            withContext(Dispatchers.Main) {
                                a.message(if (ok) "RAM boost completed" else "RAM boost failed")
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun RootFlatCard(title: String, subtitle: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0A0A0A))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color.White)
        Text(subtitle, fontSize = 12.sp, color = Color.White.copy(alpha = 0.65f))
    }
}

@Composable
private fun RootFlatActionRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0A0A0A))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color.White)
            Text(subtitle, fontSize = 12.sp, color = Color.White.copy(alpha = 0.65f))
        }
        Text("Run", fontSize = 12.sp, color = Color.White.copy(alpha = 0.85f))
    }
}
