package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertEquals
import org.junit.Test

class BatteryStatusTest {
    @Test fun scalesBatteryLevelToPercent() {
        assertEquals(BatteryStatus(100, false), batteryStatusFromExtras(100, 100, 0))
        assertEquals(BatteryStatus(75, true), batteryStatusFromExtras(3, 4, 1))
        assertEquals(BatteryStatus(0, false), batteryStatusFromExtras(0, 100, 0))
    }

    @Test fun invalidBatteryExtrasRemainUnknown() {
        assertEquals(BatteryStatus(), batteryStatusFromExtras(-1, 100, 0))
        assertEquals(BatteryStatus(), batteryStatusFromExtras(50, 0, 0))
        assertEquals(BatteryStatus(), batteryStatusFromExtras(101, 100, 0))
    }

    @Test fun capacityPropertyRecoversIncompleteBroadcastExtras() {
        assertEquals(BatteryStatus(88, false), batteryStatusFromExtras(-1, -1, 0, 88))
        assertEquals(BatteryStatus(42, true), batteryStatusFromExtras(9, 0, 1, 42))
        assertEquals(BatteryStatus(50, false), batteryStatusFromExtras(1, 2, 0, 90))
    }

    @Test fun unsupportedOrOutOfRangeCapacityFallbackRemainsUnknown() {
        assertEquals(BatteryStatus(), batteryStatusFromExtras(-1, -1, 0, Int.MIN_VALUE))
        assertEquals(BatteryStatus(), batteryStatusFromExtras(-1, -1, 0, -1))
        assertEquals(BatteryStatus(), batteryStatusFromExtras(-1, -1, 0, 101))
    }

    @Test fun chargingStateTracksWhetherPowerIsConnected() {
        assertEquals(BatteryStatus(100, true), batteryStatusFromExtras(100, 100, 2))
        assertEquals(BatteryStatus(100, false), batteryStatusFromExtras(100, 100, 0))
    }
}
