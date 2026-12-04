package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionPresetCatalogTest {
    @Test fun catalogHasTenDistinctPresetsWithUsefulExamples() {
        assertEquals(10, MotionPresetCatalog.presets.size)
        assertEquals(10, MotionPresetCatalog.presets.map { it.id }.distinct().size)
        assertTrue(MotionPresetCatalog.presets.all { it.name.isNotBlank() && it.description.isNotBlank() && it.example.isNotBlank() })
        assertEquals(MotionPresetCatalog.DEFAULT_ID, MotionPresetCatalog.normalize("unknown"))
    }

    @Test fun balancedPresetUsesTheCurrentPerformanceScale() {
        assertEquals(55, MotionPresetCatalog.duration(100, "balanced", 500, false))
        assertEquals(.5f, MotionPresetCatalog.effectiveIntensity("balanced", 500, false), .001f)
    }

    @Test fun presetsChangeRealTransitionTimingAndMotionAmount() {
        assertNotEquals(MotionPresetCatalog.duration(300, "quick", 800, false), MotionPresetCatalog.duration(300, "float", 800, false))
        assertNotEquals(MotionPresetCatalog.effectiveIntensity("focus", 800, false), MotionPresetCatalog.effectiveIntensity("bold", 800, false))
        assertTrue(MotionPresetCatalog.duration(300, "quick", 800, false) < MotionPresetCatalog.duration(300, "balanced", 800, false))
    }

    @Test fun quietAndSystemReducedMotionAlwaysWin() {
        assertTrue(MotionPresetCatalog.isReduced("quiet", 1000, false))
        assertEquals(0, MotionPresetCatalog.duration(300, "quiet", 1000, false))
        assertEquals(0f, MotionPresetCatalog.effectiveIntensity("quiet", 1000, false), .001f)
        assertTrue(MotionPresetCatalog.isReduced("bold", 1000, true))
        assertEquals(0, MotionPresetCatalog.duration(300, "bold", 1000, true))
        assertEquals(0f, MotionPresetCatalog.effectiveIntensity("bold", 1000, true), .001f)
    }

    @Test fun performanceLevelStillCapsMotion() {
        assertFalse(MotionPresetCatalog.isReduced("bold", 300, false))
        assertEquals(.30f, MotionPresetCatalog.effectiveIntensity("bold", 300, false), .001f)
        assertTrue(MotionPresetCatalog.effectiveIntensity("bold", 800, false) <= .80f)
        assertEquals(0, MotionPresetCatalog.duration(300, "balanced", 1, false))
    }

    @Test fun tuningAdjustsDurationAndMovementWithinSafeBounds() {
        assertEquals(160, MotionPresetCatalog.tunedDuration(100, "balanced", 1000, false, 1f))
        assertEquals(240, MotionPresetCatalog.tunedDuration(100, "balanced", 1000, false, 1.5f))
        assertEquals(80, MotionPresetCatalog.tunedDuration(100, "balanced", 1000, false, 0f))
        assertEquals(.252f, MotionPresetCatalog.tunedIntensity("focus", 500, false, 1.5f), .001f)
        assertEquals(.2625f, MotionPresetCatalog.tunedIntensity("balanced", 500, false, .5f), .001f)
        assertEquals(.5f, MotionPresetCatalog.tunedIntensity("balanced", 500, false, 3f), .001f)
    }

    @Test fun drawerAndSearchHonorBothTuningSliders() {
        for (type in MotionOverlay.entries) {
            val short = MotionPresetCatalog.overlay(type, "balanced", 500, false, .5f, .25f)
            val normal = MotionPresetCatalog.overlay(type, "balanced", 500, false, 1f, 1f)
            val long = MotionPresetCatalog.overlay(type, "balanced", 500, false, 1.5f, 1.5f)
            assertTrue(short.settleDuration(0f, 1f) < normal.settleDuration(0f, 1f))
            assertTrue(normal.settleDuration(0f, 1f) < long.settleDuration(0f, 1f))
            assertEquals(long.settleDuration(1f, 0f), long.settleDuration(0f, 1f))
            assertTrue(long.settleDuration(.7f, 1f) < long.settleDuration(0f, 1f))
            assertTrue(short.offset(.25f, 100f) < normal.offset(.25f, 100f))
            assertTrue(normal.offset(.25f, 100f) < long.offset(.25f, 100f))
            assertTrue(normal.scale(.25f) > long.scale(.25f))
            assertEquals(0f, long.offset(1f, 100f), .001f)
            assertEquals(1f, long.scale(1f), .001f)
        }
    }

    @Test fun overlayTravelRespectsReducedMotionAndPerformanceCeiling() {
        for (type in MotionOverlay.entries) {
            for (motion in listOf(
                MotionPresetCatalog.overlay(type, "quiet", 1000, false, 1.5f, 1.5f),
                MotionPresetCatalog.overlay(type, "bold", 1000, true, 1.5f, 1.5f),
                MotionPresetCatalog.overlay(type, "bold", 1, false, 1.5f, 1.5f)
            )) {
                assertEquals(0, motion.settleDuration(0f, 1f))
                assertEquals(0f, motion.offset(0f, 100f), .001f)
                assertEquals(1f, motion.scale(0f), .001f)
            }
            val motion = MotionPresetCatalog.overlay(type, "bold", 500, false, 1.5f, 1.5f)
            assertEquals(50f, motion.offset(0f, 100f), .001f)
        }
    }


    @Test fun tuningCannotOverrideQuietModeOrSystemReducedMotion() {
        assertEquals(0, MotionPresetCatalog.tunedDuration(300, "quiet", 1000, false, 1.5f))
        assertEquals(0f, MotionPresetCatalog.tunedIntensity("quiet", 1000, false, 1.5f), .001f)
        assertEquals(0, MotionPresetCatalog.tunedDuration(300, "bold", 1000, true, 1.5f))
        assertEquals(0f, MotionPresetCatalog.tunedIntensity("bold", 1000, true, 1.5f), .001f)
    }
}
