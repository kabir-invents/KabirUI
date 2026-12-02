package com.kabirinvents.kabirlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicWidgetModelTest {
    @Test fun musicWidgetSettingsRoundTripPerInstanceValues() {
        val original=MusicWidgetSettings("com.example.player",showArtwork=false,showProgress=true,glassStrength=.72f)
        val decoded=MusicWidgetSettings.fromJson(original.toJson().toString())
        assertEquals(original,decoded)
    }

    @Test fun malformedMusicSettingsFallBackToSafeDefaults() {
        assertEquals(MusicWidgetSettings(),MusicWidgetSettings.fromJson("not-json"))
    }

    @Test fun playingPositionAdvancesAndClampsToDuration() {
        val session=MusicSessionSnapshot("com.example.player","Track","Artist","Album",null,10_000,2_000,2f,true,true,true,true,sampledAtMs=1_000)
        assertEquals(8_000,session.currentPosition(4_000))
        assertEquals(10_000,session.currentPosition(10_000))
        assertFalse(session.copy(playing=false).playing)
        assertTrue(session.copy(playing=true).playing)
    }

    @Test fun sixReferenceAspectRatiosSelectSixAdaptiveLayouts() {
        assertEquals(MusicLayout.NARROW,musicLayoutFor(70f,230f))
        assertEquals(MusicLayout.MINI,musicLayoutFor(200f,55f))
        assertEquals(MusicLayout.COMPACT,musicLayoutFor(150f,150f))
        assertEquals(MusicLayout.WIDE,musicLayoutFor(240f,150f))
        assertEquals(MusicLayout.PORTRAIT,musicLayoutFor(150f,220f))
        assertEquals(MusicLayout.HERO,musicLayoutFor(240f,240f))
    }

    @Test fun savedGridSizeWinsOverMisleadingRenderedAspectRatio() {
        val twoByOne=HomeItem("music","music",w=2,h=1)
        assertEquals(MusicLayout.MINI,musicLayoutForItem(twoByOne,167f,96f))
        assertEquals(MusicLayout.NARROW,musicLayoutForItem(HomeItem("tall-small","music",w=1,h=2),74f,176f))
        assertEquals(MusicLayout.NARROW,musicLayoutForItem(HomeItem("narrow","music",w=1,h=3),84f,245f))
        assertEquals(MusicLayout.COMPACT,musicLayoutForItem(HomeItem("square","music",w=2,h=2),170f,190f))
        assertEquals(MusicLayout.WIDE,musicLayoutForItem(HomeItem("wide","music",w=3,h=2),260f,180f))
        assertEquals(MusicLayout.PORTRAIT,musicLayoutForItem(HomeItem("portrait","music",w=2,h=3),170f,280f))
        assertEquals(MusicLayout.HERO,musicLayoutForItem(HomeItem("hero","music",w=3,h=3),260f,280f))
    }
}
