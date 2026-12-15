package com.kabirinvents.kabirlauncher

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test

class KabirDesignTest {
    private fun contrast(a:Color,b:Color):Float {
        val x=a.luminance();val y=b.luminance()
        return (maxOf(x,y)+.05f)/(minOf(x,y)+.05f)
    }
    @Test fun contentColorsMeetNormalTextContrastAcrossAllChromeSurfaces(){
        listOf(false,true).forEach { high ->
            val c=KabirDesign.colors(darkColorScheme(),high)
            listOf(c.background,c.surface,c.surfaceVariant,c.surfaceContainerHighest).forEach { surface ->
                assertTrue("Primary text must meet 4.5:1",contrast(c.onSurface,surface)>=4.5f)
                assertTrue("Helper text must meet 4.5:1",contrast(c.onSurfaceVariant,surface)>=4.5f)
            }
        }
    }
    @Test fun allAppearancesHaveReadableContentAndActions(){
        listOf(false,true).forEach { dark -> listOf(false,true).forEach { high ->
            val c=KabirDesign.colors(darkColorScheme(primary=Color(0xFFD5E8BE)),high,dark)
            listOf(c.background,c.surface,c.surfaceVariant,c.surfaceContainerHighest,c.primaryContainer).forEach { bg ->
                assertTrue("Text contrast dark=$dark high=$high",contrast(c.onSurface,bg)>=4.5f)
                assertTrue("Helper contrast dark=$dark high=$high",contrast(c.onSurfaceVariant,bg)>=4.5f)
            }
            assertTrue(contrast(c.primary,c.onPrimary)>=4.5f)
            assertTrue(contrast(c.error,c.surface)>=4.5f)
            if(!dark)assertTrue(contrast(c.primary,c.surfaceVariant)>=4.5f)
        } }
    }
    @Test fun wallpaperAccentDoesNotColorSharedChrome(){
        val accent=Color(0xFFBCDFF2)
        val c=KabirDesign.colors(darkColorScheme(primary=accent),false)
        assertEquals(KabirDesign.chromeAccent,c.primary)
        val light=KabirDesign.colors(darkColorScheme(primary=accent),false,dark=false)
        assertEquals(Color(0xFF171717),light.primary)
    }
    @Test fun typeScaleMaintainsHierarchyAndReadableUtilityText(){
        val t=KabirDesign.typography
        assertTrue(t.headlineLarge.fontSize.value>t.titleMedium.fontSize.value)
        assertTrue(t.titleMedium.fontSize.value>=17f)
        assertTrue(t.bodySmall.fontSize.value>=13f)
        assertTrue(t.labelSmall.fontSize.value>=11f)
        assertTrue(t.bodyLarge.lineHeight.value>t.bodyLarge.fontSize.value)
    }
}
