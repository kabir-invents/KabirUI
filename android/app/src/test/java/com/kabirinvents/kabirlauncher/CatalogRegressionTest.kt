package com.kabirinvents.kabirlauncher
import org.junit.Assert.*
import org.junit.Test
class CatalogRegressionTest {
 @Test fun mapsAreUtilitiesAndFirefoxIsNotSocial(){
  assertEquals(AppCategory.UTILITIES,DeviceApp("com.maps/.Main","Maps",6).appCategory())
  assertEquals(AppCategory.UTILITIES,DeviceApp("org.mozilla.firefox/.Main","Firefox").appCategory())
  assertEquals(AppCategory.COMMUNICATION,DeviceApp("com.twitter.android/.Main","X").appCategory())
  assertEquals(AppCategory.MEDIA,DeviceApp("com.player/.Main","Video player").appCategory())
 }
 @Test fun settingsQueriesKeepTheirTarget(){
  assertEquals("Wi-Fi",matchDeviceSettings("wifi password").single().name)
  assertEquals("Bluetooth",matchDeviceSettings("open bluetooth headphones").single().name)
  assertEquals("Display",matchDeviceSettings("settings brightness").single().name)
 }
}
