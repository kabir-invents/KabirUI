package com.kabirinvents.kabirlauncher

import android.app.NotificationManager
import android.media.AudioManager
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class ActionSoundsTest {
    @Test fun onlyNormalAudibleTouchFeedbackIsAllowed() {
        val normal = AudioManager.RINGER_MODE_NORMAL
        val all = NotificationManager.INTERRUPTION_FILTER_ALL
        assertTrue(soundPolicy(true, normal, all, false))
        assertFalse(soundPolicy(false, normal, all, false))
        assertFalse(soundPolicy(true, normal, all, true))
        for (mode in listOf(AudioManager.RINGER_MODE_SILENT, AudioManager.RINGER_MODE_VIBRATE))
            assertFalse(soundPolicy(true, mode, all, false))
        for (filter in listOf(NotificationManager.INTERRUPTION_FILTER_UNKNOWN,
            NotificationManager.INTERRUPTION_FILTER_ALARMS, NotificationManager.INTERRUPTION_FILTER_NONE,
            NotificationManager.INTERRUPTION_FILTER_PRIORITY))
            assertFalse(soundPolicy(true, normal, filter, false))
    }

    @Test fun generatedCuesAreShortDistinctAndFadeToSilence() {
        for (cue in ActionCue.entries) {
            val data = cueSamples(cue)
            assertEquals(cue.millis * CUE_RATE / 1000, data.size)
            assertEquals(0, data.first().toInt())
            assertEquals(0, data.last().toInt())
            assertTrue(data.maxOf { abs(it.toInt()) } in 1000..7500)
            if (cue == ActionCue.ALL_SET) assertTrue(data.drop(CUE_RATE / 10).any { it > 1000 })
        }
        assertTrue(ActionCue.CLICK.millis < 60 && ActionCue.ALL_SET.millis < 400)
    }

    @Test fun neverQueueOrReplayMutedActionsAndStopOnPauseAndOptOut() {
        var permitted = true
        val saved = mutableListOf<Boolean>()
        val played = mutableListOf<ActionCue>()
        var stops = 0
        val sounds = ActionSounds(false, { saved += it }, { permitted }, object : CueOutput {
            override fun play(cue: ActionCue) { played += cue }
            override fun stop() { stops++ }
        })
        sounds.foreground(true)
        sounds.play(ActionCue.CLICK)
        sounds.change(true)
        sounds.change(true)
        assertTrue(played.isEmpty())
        sounds.play(ActionCue.CLICK)
        permitted = false
        sounds.play(ActionCue.ALL_SET)
        permitted = true
        sounds.foreground(false)
        sounds.play(ActionCue.CLICK)
        sounds.foreground(true)
        sounds.play(ActionCue.ALL_SET)
        sounds.change(false)
        sounds.play(ActionCue.CLICK)
        assertEquals(listOf(true, false), saved)
        assertEquals(listOf(ActionCue.CLICK, ActionCue.ALL_SET), played)
        assertEquals(2, stops)
    }
}
