package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlGlassPolicyTest {
    @Test fun nativeRefractionRequiresAndroidThirteenAndEffectsEnabled() {
        assertFalse(useNativeControlGlass(32, false, false, true))
        assertTrue(useNativeControlGlass(33, false, false, true))
        assertFalse(useNativeControlGlass(35, false, false, false))
    }

    @Test fun powerSaverAndHighContrastKeepSolidControls() {
        assertFalse(useNativeControlGlass(35, false, true, true))
        assertFalse(useNativeControlGlass(35, true, false, true))
    }
}
