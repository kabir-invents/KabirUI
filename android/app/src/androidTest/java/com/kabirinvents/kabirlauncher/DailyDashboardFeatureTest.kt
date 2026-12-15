package com.kabirinvents.kabirlauncher

import android.app.WallpaperManager
import android.graphics.Color
import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Smoke tests for the wallpaper market and its offline bundle. */
@RunWith(AndroidJUnit4::class)
class WallpaperFeatureTest {
    @Test fun supportedPortraitResolutionsAreConsistent() {
        assertEquals(listOf(720 to 1280, 1080 to 1920, 1440 to 2560, 2160 to 3840),
            wallpaperResolutions.map { it.width to it.height })
        assertEquals(listOf("720p", "1080p", "2K", "4K"), wallpaperResolutions.map { it.label })
    }

    @Test fun bundledDuskAndAmoledDesignsRenderAtRequestedSizes() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        (0..8).forEach { id ->
            val bitmap = LauncherWallpapers.bitmap(context, id, 180, 320)
            try {
                assertEquals("${LauncherWallpapers.name(id)} width", 180, bitmap.width)
                assertEquals("${LauncherWallpapers.name(id)} height", 320, bitmap.height)
                assertTrue("${LauncherWallpapers.name(id)} is opaque", Color.alpha(bitmap.getPixel(90, 160)) > 0)
            } finally { bitmap.recycle() }
        }
    }

    @Test fun fourPointOneSpaceWallpapersPreviewAndValidateAllOfflineResolutions() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        RemoteWallpapers.restoreCache(context)
        val entries = RemoteWallpapers.entries.filter { it.id in 83..92 }
        assertEquals((83..92).toList(), entries.map { it.id })
        val active = File(context.filesDir, "wallpapers/current.webp")
        val prior = active.takeIf { it.isFile }?.readBytes()
        try {
            entries.forEach { entry ->
                assertTrue("${entry.name} preview uses a bundled asset", entry.preview.startsWith("asset://wallpapers/"))
                val preview = RemoteWallpapers.preview(context, entry.id)
                assertEquals("${entry.name} preview width", 720, preview?.width)
                assertEquals("${entry.name} preview height", 1280, preview?.height)
                preview?.recycle()
                assertEquals(listOf("720p", "1080p", "2k", "4k"), entry.variants.map { it.quality })
                entry.variants.forEachIndexed { index, variant ->
                    assertTrue("${entry.name} ${variant.quality} is local", variant.url.startsWith("asset://wallpapers/"))
                    RemoteWallpapers.downloadAndApply(context, entry.id, index) { image ->
                        assertEquals(variant.bytes, image.length())
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(image.absolutePath, bounds)
                        assertEquals("${entry.name} ${variant.quality} width", variant.width, bounds.outWidth)
                        assertEquals("${entry.name} ${variant.quality} height", variant.height, bounds.outHeight)
                    }
                }
            }
        } finally {
            active.parentFile?.mkdirs()
            if (prior == null) active.delete() else active.writeBytes(prior)
        }
    }

    @Test fun applyingDuskUpdatesAndroidSystemWallpaper() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val manager = WallpaperManager.getInstance(context)
        val before = manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
        LauncherWallpapers.apply(context, 0, 720, 1280)
        assertNotEquals("Android accepted the selected local wallpaper", before, manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM))
    }
}
