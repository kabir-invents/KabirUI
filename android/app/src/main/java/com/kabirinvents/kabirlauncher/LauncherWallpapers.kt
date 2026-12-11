package com.kabirinvents.kabirlauncher

import android.app.WallpaperManager
import android.content.Context
import android.graphics.*
import java.io.File

internal object LauncherWallpapers {
    // Setup choice only. Never passed to Android or persisted as a wallpaper style.
    const val APP_AURORA = -3

    data class MarketItem(val id: Int, val name: String, val category: String, val subtitle: String)

    // IDs are contiguous because they are also persisted as wallpaper_style.
    private val legacyItems = listOf(
        MarketItem(0, "Dusk", "Color", "Soft blue hour"),
        MarketItem(1, "Sage", "Color", "Quiet garden tones"),
        MarketItem(2, "Ocean", "Color", "Deep sea blue"),
        MarketItem(3, "Rose", "Color", "Muted rose dusk"),
        MarketItem(4, "Sand", "Color", "Warm neutral curves"),
        MarketItem(5, "Midnight", "AMOLED", "Low light abstract"),
        MarketItem(6, "Orbit", "AMOLED", "Near-black orbital lines"),
        MarketItem(7, "Halo", "AMOLED", "Minimal luminous halo"),
        MarketItem(8, "Contour", "AMOLED", "Black contour curves"),
        MarketItem(9, "Aurora", "Nature", "Original mountain aurora"),
        MarketItem(10, "Dune", "Nature", "Blue-hour desert"),
        MarketItem(11, "Botanical", "AMOLED", "Moonlit leaves on black"),
        MarketItem(12, "Glass Tide", "Abstract", "Flowing teal glass"),
        MarketItem(13, "Nebula", "Space", "Indigo and plum clouds"),
        MarketItem(14, "Moonlit", "Space", "Quiet lunar sky")
    )
    val names = legacyItems.map { it.name }
    fun name(id: Int) = when (id) {
        PersonalWallpaper.STYLE -> "Your photo"
        else -> RemoteWallpapers.entries.firstOrNull { it.id == id }?.name ?: names.getOrNull(id) ?: "Wallpaper"
    }
    val marketItems get() = listOf(legacyItems.first()) + RemoteWallpapers.entries.map { MarketItem(it.id, it.name, it.category, it.subtitle) }

    private val palettes = listOf(
        intArrayOf(0xFF666D8B.toInt(), 0xFF24234C.toInt(), 0xFF979CC2.toInt()),
        intArrayOf(0xFF8C9C89.toInt(), 0xFF263A32.toInt(), 0xFFBCC8A8.toInt()),
        intArrayOf(0xFF528EAC.toInt(), 0xFF10253E.toInt(), 0xFF8FD3D8.toInt()),
        intArrayOf(0xFFA37589.toInt(), 0xFF3E233F.toInt(), 0xFFE5B9BC.toInt()),
        intArrayOf(0xFFC2AA87.toInt(), 0xFF66503E.toInt(), 0xFFE5D8BD.toInt()),
        intArrayOf(0xFF333D55.toInt(), 0xFF0B101C.toInt(), 0xFF536A86.toInt())
    )

    private var auroraTexture: Bitmap? = null

    @Synchronized fun bundledAurora(context: Context): Bitmap =
        auroraTexture ?: context.assets.open("wallpapers/aurora.webp").use {
            checkNotNull(BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 4 }))
        }.also { auroraTexture = it }

    fun bitmap(context: Context, index: Int, width: Int, height: Int): Bitmap =
        loadBitmap(context, index, width, height, includePendingPhoto = true)
            ?: checkNotNull(loadBitmap(context, if (index == PersonalWallpaper.STYLE || index > 8) 0 else 5, width, height, includePendingPhoto = false))

    // Unlike general previews, this must not substitute another wallpaper for a missing
    // local source or show a photo that has only been staged, not yet applied.
    fun selectedPreview(context: Context, index: Int, width: Int, height: Int): Bitmap? =
        loadBitmap(context, index, width, height, includePendingPhoto = false)

    private fun loadBitmap(context: Context, index: Int, width: Int, height: Int, includePendingPhoto: Boolean): Bitmap? {
        val activeId = context.getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE)
            .getString(HomeModeRepository.KEY_ACTIVE, HomeModeRepository.EVERYDAY_ID) ?: HomeModeRepository.EVERYDAY_ID
        val isPrivateActive = PrivateModeWallpapers.isUnlocked(activeId)
        if (index == PersonalWallpaper.STYLE) {
            val source = if (isPrivateActive) {
                runCatching {
                    val sourceBytes = if (includePendingPhoto) PrivateModeWallpapers.readPendingOrWallpaper(context, activeId)
                    else PrivateModeWallpapers.readWallpaper(context, activeId)
                    sourceBytes?.let(PersonalWallpaper::decodePreviewBytes)
                }.getOrNull()
            } else {
                val file = PersonalWallpaper.pendingFile(context, activeId).takeIf { includePendingPhoto && it.isFile }
                    ?: HomeModeRepository.modeWallpaperFile(context, activeId)
                if (file.isFile) PersonalWallpaper.decodePreview(file) else null
            } ?: return null
            return centerCrop(source, width, height)
        }
        if (index in 6..8) return amoledBitmap(index, width, height)
        if (index > 8) {
            val source = if (isPrivateActive) {
                runCatching {
                    PrivateModeWallpapers.readWallpaper(context, activeId)
                        ?.let { decodeSampledBytes(it, width, height) }
                }.getOrNull()
            } else {
                val sourceFile = File(context.filesDir, "wallpapers/current.webp")
                if (sourceFile.isFile) decodeSampledFile(sourceFile.absolutePath, width, height) else null
            } ?: return null
            return centerCrop(source, width, height)
        }
        if (index !in 0..5) return null

        val colors = palettes[index.coerceIn(0, 5)]
        val result = Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val w = result.width.toFloat()
        val h = result.height.toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, 0f, w, h, colors[0], colors[1], Shader.TileMode.CLAMP) }
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = RadialGradient(w * .9f, h * .25f, w * .85f, colors[2], Color.TRANSPARENT, Shader.TileMode.CLAMP)
        paint.alpha = 90
        canvas.drawCircle(w * .9f, h * .25f, w * .85f, paint)
        paint.shader = LinearGradient(0f, h * .4f, w, h, colors[2], colors[1], Shader.TileMode.CLAMP)
        paint.alpha = 80
        val wave = Path().apply {
            moveTo(0f, h * .68f)
            cubicTo(w * .35f, h * .58f, w * .55f, h * .35f, w, h * .46f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        canvas.drawPath(wave, paint)
        return result
    }

    // Record only the system identity, not an extra copy of the image. If the
    // wallpaper changes outside KabirUI, the controls use their own bundled Aurora surface.
    private fun recordHomeLensWallpaper(context: Context, id: Int) {
        context.getSharedPreferences("home_lens_wallpaper", Context.MODE_PRIVATE).edit().putInt("id", id).apply()
    }

    fun ownsHomeLensWallpaper(context: Context, systemId: Int): Boolean =
        systemId > 0 && context.getSharedPreferences("home_lens_wallpaper", Context.MODE_PRIVATE)
            .getInt("id", -1) == systemId

    fun apply(context: Context, index: Int, width: Int = 1080, height: Int = 1920) {
        val activeId = context.getSharedPreferences(HomeModeRepository.PREFERENCES, Context.MODE_PRIVATE)
            .getString(HomeModeRepository.KEY_ACTIVE, HomeModeRepository.EVERYDAY_ID) ?: HomeModeRepository.EVERYDAY_ID
        val isPrivateActive = PrivateModeWallpapers.isUnlocked(activeId)
        val image = if (index == PersonalWallpaper.STYLE) {
            if (isPrivateActive) {
                val bytes = PrivateModeWallpapers.readPendingOrWallpaper(context, activeId)
                    ?: throw java.io.IOException("Your selected photo is missing")
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: throw java.io.IOException("Your selected photo is missing")
            } else {
                val file = PersonalWallpaper.pendingFile(context, activeId).takeIf { it.isFile }
                    ?: HomeModeRepository.modeWallpaperFile(context, activeId)
                BitmapFactory.decodeFile(file.absolutePath) ?: throw java.io.IOException("Your selected photo is missing")
            }
        } else if (index > 0) {
            if (isPrivateActive) {
                val bytes = PrivateModeWallpapers.readWallpaper(context, activeId)
                    ?: throw java.io.IOException("Downloaded wallpaper is missing")
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: throw java.io.IOException("Downloaded wallpaper is missing")
            } else {
                val sourceFile = File(context.filesDir, "wallpapers/current.webp")
                BitmapFactory.decodeFile(sourceFile.absolutePath) ?: throw java.io.IOException("Downloaded wallpaper is missing")
            }
        } else bitmap(context, index, width, height)
        try {
            recordHomeLensWallpaper(context,
                WallpaperManager.getInstance(context).setBitmap(image, null, true, WallpaperManager.FLAG_SYSTEM))
        } finally {
            image.recycle()
        }
    }

    fun applyDownloadedFile(context: Context, file: File) {
        val image = BitmapFactory.decodeFile(file.absolutePath)
            ?: throw java.io.IOException("Downloaded wallpaper could not be decoded")
        try {
            recordHomeLensWallpaper(context,
                WallpaperManager.getInstance(context).setBitmap(image, null, true, WallpaperManager.FLAG_SYSTEM))
        } finally { image.recycle() }
    }

    fun applyBytes(context: Context, bytes: ByteArray) {
        val image = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: throw java.io.IOException("Wallpaper image could not be decoded")
        try {
            recordHomeLensWallpaper(context,
                WallpaperManager.getInstance(context).setBitmap(image, null, true, WallpaperManager.FLAG_SYSTEM))
        } finally { image.recycle() }
    }

    private fun decodeSampledFile(path: String, reqW: Int, reqH: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val opts = BitmapFactory.Options().apply { inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, reqW, reqH) }
        return BitmapFactory.decodeFile(path, opts)
    }

    private fun decodeSampledBytes(bytes: ByteArray, reqW: Int, reqH: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val opts = BitmapFactory.Options().apply { inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, reqW, reqH) }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun computeSampleSize(outW: Int, outH: Int, reqW: Int, reqH: Int): Int {
        var sample = 1
        val targetW = reqW.coerceAtLeast(1)
        val targetH = reqH.coerceAtLeast(1)
        if (outH > targetH || outW > targetW) {
            val halfH = outH / 2
            val halfW = outW / 2
            while (halfH / sample >= targetH && halfW / sample >= targetW) sample *= 2
        }
        return sample
    }

    private fun centerCrop(source: Bitmap, width: Int, height: Int): Bitmap {
        val targetWidth = width.coerceAtLeast(1)
        val targetHeight = height.coerceAtLeast(1)
        val scale = maxOf(targetWidth.toFloat() / source.width, targetHeight.toFloat() / source.height)
        val cropWidth = (targetWidth / scale).toInt().coerceIn(1, source.width)
        val cropHeight = (targetHeight / scale).toInt().coerceIn(1, source.height)
        val cropped = Bitmap.createBitmap(source, (source.width - cropWidth) / 2, (source.height - cropHeight) / 2, cropWidth, cropHeight)
        val result = Bitmap.createScaledBitmap(cropped, targetWidth, targetHeight, true)
        if (cropped !== source && cropped !== result) cropped.recycle()
        if (source !== result) source.recycle()
        return result
    }

    private fun amoledBitmap(index: Int, width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.BLACK)
        when (index) {
            6 -> {
                paint.color = Color.rgb(19, 38, 43); paint.style = Paint.Style.STROKE; paint.strokeWidth = w * .006f
                for (i in 0..10) canvas.drawCircle(w * .72f, h * .46f, w * (.18f + i * .085f), paint)
            }
            7 -> {
                paint.style = Paint.Style.STROKE; paint.strokeWidth = w * .014f; paint.color = Color.rgb(21, 48, 58)
                canvas.drawCircle(w * .5f, h * .38f, w * .26f, paint)
                paint.strokeWidth = w * .004f; paint.color = Color.rgb(28, 59, 66); canvas.drawCircle(w * .5f, h * .38f, w * .34f, paint)
                paint.color = Color.rgb(21, 32, 40); canvas.drawCircle(w * .5f, h * .38f, w * .42f, paint)
            }
            else -> {
                paint.style = Paint.Style.STROKE; paint.strokeWidth = w * .004f; paint.color = Color.rgb(19, 29, 33)
                for (i in 0..12) {
                    val y = h * (.45f + i * .045f)
                    val path = Path().apply { moveTo(-w * .1f, y); cubicTo(w * .24f, y - h * .12f, w * .65f, y + h * .13f, w * 1.1f, y - h * .03f) }
                    canvas.drawPath(path, paint)
                }
            }
        }
        return bitmap
    }
}
