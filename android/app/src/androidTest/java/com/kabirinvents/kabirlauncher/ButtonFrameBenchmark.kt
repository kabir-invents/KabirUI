package com.kabirinvents.kabirlauncher

import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.FrameMetrics
import android.view.Window
import android.view.InputDevice
import android.view.MotionEvent
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.ConcurrentHashMap
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.ceil

@RunWith(AndroidJUnit4::class)
class ButtonFrameBenchmark {
    @get:Rule val rule = ActivityScenarioRule(MainActivity::class.java)

    @Test fun repeatedButtonPresses() {
        check(android.os.Build.VERSION.SDK_INT >= 31)
        val inst = InstrumentationRegistry.getInstrumentation()
        val automation = inst.uiAutomation
        val points = ConcurrentHashMap<Int, Offset>()
        val clicks = AtomicInteger()
        fun target(index: Int) = Modifier.onGloballyPositioned { coords ->
            val position = coords.positionInWindow()
            points[index] = Offset(position.x + coords.size.width / 2f, position.y + coords.size.height / 2f)
        }
        val decorOffset = IntArray(2)
        rule.scenario.onActivity { activity ->
            activity.window.decorView.getLocationOnScreen(decorOffset)
            activity.systemMotionDisabled = false
            activity.power = 500
            activity.motionPresetId = MotionPresetCatalog.DEFAULT_ID
            activity.setContent {
                FocusedTheme(activity) {
                    Surface(Modifier.fillMaxSize()) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            PineGlassButton(onClick = { clicks.incrementAndGet() }, modifier = target(0)) {
                                Text("Apply changes")
                            }
                            PineGlassSecondaryButton(onClick = { clicks.incrementAndGet() }, modifier = target(1)) {
                                Text("Preview layout")
                            }
                            PineGlassIconButton(onClick = { clicks.incrementAndGet() }, modifier = target(2)) {
                                Text("×")
                            }
                        }
                    }
                }
            }
        }
        val timeout = SystemClock.uptimeMillis() + 10_000
        while (points.size < 3 && SystemClock.uptimeMillis() < timeout) SystemClock.sleep(50)
        check(points.size == 3) { "Button fixture did not lay out" }
        fun press(index: Int) {
            val point = checkNotNull(points[index % 3])
            val downTime = SystemClock.uptimeMillis()
            fun inject(action: Int) {
                val event = MotionEvent.obtain(
                    downTime, SystemClock.uptimeMillis(), action,
                    point.x + decorOffset[0], point.y + decorOffset[1], 0,
                )
                event.source = InputDevice.SOURCE_TOUCHSCREEN
                try { check(automation.injectInputEvent(event, true)) }
                finally { event.recycle() }
            }
            inject(MotionEvent.ACTION_DOWN)
            SystemClock.sleep(175)
            inject(MotionEvent.ACTION_UP)
            SystemClock.sleep(175)
        }
        repeat(9, ::press)
        rule.scenario.onActivity { check(!it.reducedMotion) { "Motion unexpectedly disabled" } }
        val worker = HandlerThread("button-frame-metrics").apply { start() }
        val durations = mutableListOf<Long>()
        var late = 0
        var lost = 0
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, dropped ->
            val ns = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
            val budget = metrics.getMetric(FrameMetrics.DEADLINE)
            synchronized(durations) {
                lost += dropped
                if (ns > 0 && budget > 0 && metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) != 1L) {
                    durations.add(ns)
                    if (ns > budget) late++
                }
            }
        }
        rule.scenario.onActivity { it.window.addOnFrameMetricsAvailableListener(listener, Handler(worker.looper)) }
        val samples = 24
        try {
            repeat(samples, ::press)
            inst.waitForIdleSync()
            SystemClock.sleep(250)
        } finally {
            rule.scenario.onActivity { it.window.removeOnFrameMetricsAvailableListener(listener) }
            worker.quitSafely()
            worker.join()
        }
        assertEquals(9 + samples, clicks.get())
        val sorted = durations.sorted()
        check(sorted.size >= samples) { "Only ${sorted.size} recorded frames for $samples presses" }
        check(lost == 0) { "Frame metrics callback dropped $lost reports" }
        fun ms(p: Double) = String.format(Locale.US, "%.3f", sorted[ceil(sorted.size * p).toInt() - 1] / 1e6)
        Log.i("KabirButtonAB", "presses=$samples frames=${sorted.size} late=$late p50_ms=${ms(.50)} p95_ms=${ms(.95)}")
    }
}
