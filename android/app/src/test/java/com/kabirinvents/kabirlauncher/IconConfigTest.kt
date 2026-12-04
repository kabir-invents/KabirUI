package com.kabirinvents.kabirlauncher

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class IconConfigTest {
    @Test fun freshHomeAndSetupSeedSquircle() {
        assertEquals(2, IconConfig().shape)
        val freshPreferences = IconConfig.fromJson(JSONObject())
        assertEquals(2, freshPreferences.shape)
        val setupDraft = IconConfig.fromJson(JSONObject(freshPreferences.toJson().toString()))
        assertEquals(2, setupDraft.shape)
    }

    @Test fun loadingAndSavingKeepEachExistingShape() {
        for (savedShape in 0..5) {
            val stored = JSONObject().put("shape", savedShape)
            val config = IconConfig.fromJson(stored)
            assertEquals(savedShape, config.shape)
            assertEquals(savedShape, IconConfig.fromJson(config.toJson()).shape)
        }
    }
}
