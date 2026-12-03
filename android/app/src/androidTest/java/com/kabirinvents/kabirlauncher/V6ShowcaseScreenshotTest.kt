package com.kabirinvents.kabirlauncher

import android.app.WallpaperManager
import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar

@RunWith(AndroidJUnit4::class)
class V6ShowcaseScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun captureHomeWithThreeWidgetsAndEightApps() {
        val activity = compose.activity
        compose.waitUntil(15_000) { activity.apps.isNotEmpty() }

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 6)
            set(Calendar.MINUTE, 6)
            set(Calendar.SECOND, 0)
        }
        val fixedDate = cal.time

        val wallpaperBmp = runCatching {
            WallpaperManager.getInstance(activity).drawable?.toBitmap(1080, 2304)?.asImageBitmap()
        }.getOrNull()

        val pm = activity.packageManager
        val allApps = activity.apps
        val dockApps = allApps.take(4)
        val homeApps = allApps.drop(4).take(8).ifEmpty { allApps.take(8) }

        fun iconFor(pkgKey: String) = runCatching {
            pm.getApplicationIcon(pkgKey.substringBefore('/')).toBitmap(128, 128).asImageBitmap()
        }.getOrNull()

        val weatherReading = WeatherReading(
            celsius = 26.0,
            code = 2,
            updated = System.currentTimeMillis()
        )

        compose.runOnUiThread {
            activity.systemMotionDisabled = true
            activity.power = 0
            activity.setContent {
                FocusedTheme(activity) {
                    CompositionLocalProvider(LocalKabirFont provides FontFamily(Font(R.font.geist_sans_variable))) {
                        Box(
                            modifier = Modifier
                                .requiredSize(411.dp, 876.dp)
                                .testTag("v6_home_showcase")
                        ) {
                            if (wallpaperBmp != null) {
                                Image(
                                    bitmap = wallpaperBmp,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(Brush.verticalGradient(listOf(Color(0xFF0A1E2E), Color(0xFF061018), Color(0xFF03070B))))
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 20.dp, vertical = 24.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                    // Clock Widget (4x2) at 6:06
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(148.dp)
                                    ) {
                                        ClockStyleFace(
                                            style = 0,
                                            now = fixedDate,
                                            battery = 100,
                                            configOverride = ClockConfig()
                                        )
                                    }

                                    // Battery (2x1) + Weather (2x1)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(92.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                            BatteryStyleFace(0, 100, true, { 1f }, { Color(0xFF4ADE80) })
                                        }
                                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                            WeatherWidget(
                                                reading = weatherReading,
                                                settings = WeatherWidgetSettings(
                                                    place = WeatherPlace("Singapore", 1.3521, 103.8198),
                                                    source = "manual"
                                                ),
                                                stale = false,
                                                reducedMotion = true,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                }

                                // 8 Home Apps (2 rows x 4 columns)
                                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                    for (row in 0..1) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceEvenly
                                        ) {
                                            for (col in 0..3) {
                                                val app = homeApps.getOrNull(row * 4 + col)
                                                Column(
                                                    modifier = Modifier.width(78.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    val bmp = app?.let { iconFor(it.key) }
                                                    if (bmp != null) {
                                                        Image(
                                                            bitmap = bmp,
                                                            contentDescription = app.label,
                                                            modifier = Modifier
                                                                .size(54.dp)
                                                                .clip(CircleShape)
                                                        )
                                                    }
                                                    Spacer(Modifier.height(6.dp))
                                                    Text(
                                                        text = app?.label ?: "",
                                                        color = Color.White,
                                                        fontSize = 12.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        textAlign = TextAlign.Center
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Page indicator + 4-icon Dock
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(Modifier.size(width = 18.dp, height = 5.dp).clip(CircleShape).background(Color.White))
                                        repeat(3) {
                                            Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.35f)))
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(30.dp),
                                        color = Color.Black.copy(alpha = 0.42f),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            dockApps.forEach { app ->
                                                val bmp = iconFor(app.key)
                                                if (bmp != null) {
                                                    Image(
                                                        bitmap = bmp,
                                                        contentDescription = app.label,
                                                        modifier = Modifier
                                                            .size(54.dp)
                                                            .clip(CircleShape)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        compose.waitForIdle()
        Thread.sleep(600)

        val bmp = compose.onNodeWithTag("v6_home_showcase").captureToImage().asAndroidBitmap()
        val dir = File("/sdcard/Download/v6_screenshots")
        dir.mkdirs()
        FileOutputStream(File(dir, "launcher_real_home.png")).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }
}
