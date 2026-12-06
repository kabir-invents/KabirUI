package com.kabirinvents.kabirlauncher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import java.net.URLEncoder

internal enum class LauncherSearchEngine(val id: String, val label: String, private val endpoint: String) {
    GOOGLE("google", "Google", "https://www.google.com/search"),
    DUCKDUCKGO("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/"),
    BING("bing", "Bing", "https://www.bing.com/search");

    fun urlFor(query: String): String = endpoint + "?q=" + URLEncoder.encode(query, "UTF-8")

    companion object {
        fun fromId(id: String?): LauncherSearchEngine = entries.firstOrNull { it.id == id } ?: GOOGLE
    }
}

@Composable
internal fun SearchProviderMark(engine: LauncherSearchEngine? = null) {
    Canvas(Modifier.size(24.dp)) {
        val u = size.minDimension / 24f
        fun at(x: Float, y: Float) = Offset(x * u, y * u)
        fun polygon(color: Long, vararg xy: Float) {
            val path = Path().apply {
                moveTo(xy[0] * u, xy[1] * u)
                for (i in 2 until xy.size step 2) lineTo(xy[i] * u, xy[i + 1] * u)
                close()
            }
            drawPath(path, Color(color))
        }
        when (engine) {
            LauncherSearchEngine.GOOGLE -> {
                fun arc(color: Long, start: Float, sweep: Float) = drawArc(
                    color = Color(color), startAngle = start, sweepAngle = sweep, useCenter = false,
                    topLeft = at(4f, 4f), size = Size(16f * u, 16f * u), style = Stroke(3.6f * u)
                )
                arc(0xFF4285F4, 349f, 56f)
                arc(0xFF34A853, 44f, 110f)
                arc(0xFFFBBC05, 153f, 54f)
                arc(0xFFEA4335, 206f, 112f)
                drawLine(Color(0xFF4285F4), at(12f, 12f), at(21.7f, 12f), strokeWidth = 3.6f * u)
            }
            LauncherSearchEngine.DUCKDUCKGO -> {
                drawCircle(Color(0xFFDE5833), 11f * u, at(12f, 12f))
                drawOval(Color.White, at(8f, 5f), Size(9f * u, 12f * u))
                drawRoundRect(Color.White, at(9.6f, 12f), Size(5.5f * u, 8f * u))
                drawCircle(Color(0xFF202124), .75f * u, at(14.4f, 9f))
                drawOval(Color(0xFFF7A824), at(13f, 10.1f), Size(6.2f * u, 2.7f * u))
                polygon(0xFF65B845, 7.6f, 15.7f, 12.2f, 17.4f, 16.2f, 15.6f, 16.2f, 19.1f, 12.2f, 17.9f, 7.6f, 19.2f)
            }
            LauncherSearchEngine.BING -> {
                polygon(0xFF38C0B0, 5f, 1f, 10f, 3f, 10f, 16.3f, 5f, 19.8f)
                polygon(0xFF57D8C6, 11.5f, 8f, 20f, 11.8f, 20f, 16.7f, 13.8f, 13.8f)
                polygon(0xFF21A89E, 20f, 11.8f, 20f, 17f, 10f, 23f, 5f, 19.8f)
            }
            null -> {
                polygon(0xFF22B2FE, 4f, 2.2f, 13.9f, 12f, 4f, 21.8f)
                polygon(0xFF00D880, 4f, 2.2f, 17f, 9.4f, 13.9f, 12f)
                polygon(0xFFFFC400, 17f, 9.4f, 21.4f, 12f, 17f, 14.6f, 13.9f, 12f)
                polygon(0xFFFF4C55, 13.9f, 12f, 17f, 14.6f, 4f, 21.8f)
            }
        }
    }
}
