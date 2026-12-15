package com.kabirinvents.kabirlauncher

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

/** Returns an accessory group only for devices the widget currently documents. */
internal fun batteryTrioTarget(deviceName: String): String? = when {
    deviceName.contains("watch ultra", ignoreCase = true) || deviceName.equals("SM-L705F", ignoreCase = true) -> "watch"
    deviceName.contains("nothing ear (a)", ignoreCase = true) -> "earbuds"
    else -> null
}

internal fun freshAccessoryCharge(level: Int, updatedAtMillis: Long, nowMillis: Long): Int? =
    level.takeIf { it in 0..100 && updatedAtMillis > 0L && nowMillis >= updatedAtMillis && nowMillis - updatedAtMillis <= 60 * 60 * 1000L }

@Composable
internal fun BatteryTrioWidget(
    a: MainActivity,
    modifier: Modifier = Modifier,
    preview: Boolean = false
) {
    val context = LocalContext.current
    var phoneLevel by remember { mutableIntStateOf(-1) }
    var charging by remember { mutableStateOf(false) }
    DisposableEffect(context) {
        fun read(intent: Intent?) {
            if (intent == null) return
            val rawLevel = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
            val status = batteryStatusFromExtras(rawLevel, scale, plugged)
            phoneLevel = status.percent
            charging = status.charging
        }
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) = read(intent)
        }
        val sticky = ContextCompat.registerReceiver(
            context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED
        )
        read(sticky)
        onDispose { context.unregisterReceiver(receiver) }
    }
    val surface = if (preview) Color(0xFF1B1C1E) else MaterialTheme.colorScheme.surfaceVariant
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = surface,
        tonalElevation = 1.dp
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            BatteryTrioRing(uiText("Phone"), phoneLevel.takeIf { it in 0..100 }, charging, 76.dp)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                BatteryTrioRing(uiText("Watch Ultra"), null, false, 62.dp)
                BatteryTrioRing(uiText("Earbuds"), null, false, 62.dp)
            }
        }
    }
}

@Composable
private fun BatteryTrioRing(label: String, level: Int?, charging: Boolean, diameter: androidx.compose.ui.unit.Dp) {
    val accent = if (charging) Color(0xFF9ADBB4) else MaterialTheme.colorScheme.primary
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(
            Modifier.size(diameter).semantics {
                contentDescription = uiFormat(R.string.battery_trio_description, "label" to uiText(label), "level" to (level?.let { "$it ${uiString(R.string.percent)}" } ?: uiString(R.string.battery_trio_unavailable)))
            },
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 6.dp.toPx()
                drawArc(Color.White.copy(alpha = .13f), 0f, 360f, false, style = Stroke(stroke))
                if (level != null) drawArc(accent, -90f, level.coerceIn(0, 100) * 3.6f, false, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            Text(level?.let { "$it%" } ?: "—", fontSize = if (diameter > 70.dp) 16.sp else 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        }
        Text(label, fontSize = if (diameter > 70.dp) 12.sp else 10.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
internal fun BatteryTrioSettingsScreen(a: MainActivity, back: () -> Unit) {
    FocusedTheme(a) {
        FocusedPage("Device battery trio", "Phone, watch, and earbuds together.", onBack = back) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                WidgetSettingsPreview { BatteryTrioWidget(a, Modifier.fillMaxSize(), preview = true) }
                Text(uiString(R.string.phone_charge_updates_from_android_a_watch_or_earbuds_level_a), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                PremiumButton(uiString(R.string.open_nothing_x), {
                    val launch = a.packageManager.getLaunchIntentForPackage("com.nothing.smartcenter")
                        ?: Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.nothing.smartcenter"))
                    a.startActivity(launch)
                }, secondary = true)
            }
        }
    }
}
