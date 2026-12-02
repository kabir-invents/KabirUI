package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceOptimizationScoreTest {
    private val profile = DeviceProfile(
        brand = "Test",
        model = "Test phone",
        ramBytes = 6L * 1024 * 1024 * 1024,
        cores = 8,
        width = 1080,
        height = 2400,
        refresh = 120f,
        lowRam = false,
        chip = "Test chip",
    )

    @Test
    fun scoreMapsAcrossFullRangeAndKeepsExactSliderValue() {
        val cases = listOf(
            1 to KabirExperienceTier.LOW,
            320 to KabirExperienceTier.LOW,
            321 to KabirExperienceTier.MED,
            700 to KabirExperienceTier.MED,
            701 to KabirExperienceTier.HIGH,
            1000 to KabirExperienceTier.HIGH,
        )

        cases.forEach { (score, expectedTier) ->
            val plan = profile.planForScore(score)
            assertEquals(score, plan.score)
            assertEquals(expectedTier, plan.tier)
        }
    }

    @Test
    fun outOfRangeScoresClampToSliderEndpoints() {
        assertEquals(PerformanceScore.MIN, profile.planForScore(Int.MIN_VALUE).score)
        assertEquals(PerformanceScore.MAX, profile.planForScore(Int.MAX_VALUE).score)
    }
}
