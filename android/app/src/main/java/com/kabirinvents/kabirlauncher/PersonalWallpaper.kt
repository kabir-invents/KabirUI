package com.kabirinvents.kabirlauncher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import androidx.exifinterface.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.content.ContentResolver
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import org.json.JSONObject

internal data class WallpaperCropBounds(val left: Int, val top: Int, val width: Int, val height: Int)

internal data class WallpaperStudioSettings(
    val zoom: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val dim: Float = 0f,
    val tone: String = "natural"
) {
    fun normalized() = copy(
        zoom = zoom.coerceIn(1f, 2.5f),
        panX = panX.coerceIn(-1f, 1f),
        panY = panY.coerceIn(-1f, 1f),
        dim = dim.coerceIn(0f, .55f),
        tone = tone.takeIf { it in TONES } ?: "natural"
    )

    fun toJson() = JSONObject().put("zoom", zoom).put("pan_x", panX).put("pan_y", panY).put("dim", dim).put("tone", tone)

    companion object {
        fun fromJson(raw: String?) = runCatching {
            val json = JSONObject(raw ?: "{}")
            WallpaperStudioSettings(
                json.optDouble("zoom", 1.0).toFloat(),
                json.optDouble("pan_x", 0.0).toFloat(),
                json.optDouble("pan_y", 0.0).toFloat(),
                json.optDouble("dim", 0.0).toFloat(),
                json.optString("tone", "natural")
            ).normalized()
        }.getOrDefault(WallpaperStudioSettings())

        val TONES = setOf("natural", "warm", "cool", "mono")
    }
}

internal fun wallpaperToneMatrix(tone: String): FloatArray? = when (tone) {
    "warm" -> floatArrayOf(1.08f, 0f, 0f, 0f, 0f, 0f, 1.02f, 0f, 0f, 0f, 0f, 0f, .90f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)
    "cool" -> floatArrayOf(.92f, 0f, 0f, 0f, 0f, 0f, 1.01f, 0f, 0f, 0f, 0f, 0f, 1.10f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)
    "mono" -> floatArrayOf(.213f, .715f, .072f, 0f, 0f, .213f, .715f, .072f, 0f, 0f, .213f, .715f, .072f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)
    else -> null
}

internal fun wallpaperCropBounds(
    sourceWidth: Int,
    sourceHeight: Int,
    targetAspect: Float,
    settings: WallpaperStudioSettings
): WallpaperCropBounds {
    val width = sourceWidth.coerceAtLeast(1)
    val height = sourceHeight.coerceAtLeast(1)
    val aspect = targetAspect.takeIf { it.isFinite() && it in .2f..2f } ?: (9f / 19.5f)
    val adjusted = settings.normalized()
    val baseWidth: Float
    val baseHeight: Float
    if (width.toFloat() / height > aspect) {
        baseHeight = height.toFloat()
        baseWidth = baseHeight * aspect
    } else {
        baseWidth = width.toFloat()
        baseHeight = baseWidth / aspect
    }
    val cropWidth = (baseWidth / adjusted.zoom).toInt().coerceIn(1, width)
    val cropHeight = (baseHeight / adjusted.zoom).toInt().coerceIn(1, height)
    val availableX = width - cropWidth
    val availableY = height - cropHeight
    val left = (availableX * (.5f + adjusted.panX * .5f)).toInt().coerceIn(0, availableX)
    val top = (availableY * (.5f + adjusted.panY * .5f)).toInt().coerceIn(0, availableY)
    return WallpaperCropBounds(left, top, cropWidth, cropHeight)
}

internal object PersonalWallpaper {
    const val STYLE = -2

    fun pendingFile(context: Context, modeId: String): File =
        File(File(context.cacheDir, "wallpaper-picks"), "${safeId(modeId)}.webp")

    fun hasPending(context: Context, modeId: String): Boolean =
        if (PrivateModeWallpapers.isUnlocked(modeId)) PrivateModeWallpapers.hasPending(context, modeId)
        else pendingFile(context, modeId).isFile

    fun hasPendingOrSaved(context: Context, modeId: String): Boolean =
        if (PrivateModeWallpapers.isUnlocked(modeId)) PrivateModeWallpapers.hasPendingOrWallpaper(context, modeId)
        else pendingFile(context, modeId).isFile || HomeModeRepository.modeWallpaperFile(context, modeId).isFile

    fun clearPending(context: Context, modeId: String) {
        pendingFile(context, modeId).delete()
        PrivateModeWallpapers.deletePending(context, modeId)
    }

    fun clearAllPending(context: Context) { File(context.cacheDir, "wallpaper-picks").deleteRecursively() }

    fun sourceFile(context: Context, modeId: String): File =
        File(File(context.filesDir, "wallpapers/home_modes"), "${safeId(modeId)}-source.webp")

    fun decodePreview(file: File): Bitmap? {
        if (!file.isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > PREVIEW_MAX_EDGE || bounds.outHeight / sample > PREVIEW_MAX_EDGE ||
            (bounds.outWidth.toLong() / sample) * (bounds.outHeight.toLong() / sample) > PREVIEW_MAX_PIXELS
        ) sample *= 2
        return BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    fun decodePreviewBytes(bytes: ByteArray): Bitmap? {
        if (bytes.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > PREVIEW_MAX_EDGE || bounds.outHeight / sample > PREVIEW_MAX_EDGE ||
            (bounds.outWidth.toLong() / sample) * (bounds.outHeight.toLong() / sample) > PREVIEW_MAX_PIXELS
        ) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    fun decodePendingOrSavedPreview(context: Context, modeId: String): Bitmap? =
        if (PrivateModeWallpapers.isUnlocked(modeId)) {
            runCatching { PrivateModeWallpapers.readPendingOrWallpaper(context, modeId)?.let(::decodePreviewBytes) }.getOrNull()
        } else {
            val file = pendingFile(context, modeId).takeIf { it.isFile }
                ?: HomeModeRepository.modeWallpaperFile(context, modeId)
            decodePreview(file)
        }

    fun decodeStudioPreview(context: Context, modeId: String): Bitmap? =
        if (PrivateModeWallpapers.isUnlocked(modeId)) {
            runCatching { PrivateModeWallpapers.readPending(context, modeId)?.let(::decodePreviewBytes) }.getOrNull()
        } else {
            decodePreview(pendingFile(context, modeId))
        }

    private fun renderStudioBitmap(context: Context, source: Bitmap, settings: WallpaperStudioSettings): Bitmap {
        val display = context.resources.displayMetrics
        val aspect = display.widthPixels.coerceAtLeast(1).toFloat() / display.heightPixels.coerceAtLeast(1)
        val crop = wallpaperCropBounds(source.width, source.height, aspect, settings)
        val normalized = settings.normalized()
        val matrix = wallpaperToneMatrix(normalized.tone)
        return if (normalized.dim > 0f || matrix != null) {
            Bitmap.createBitmap(crop.width, crop.height, Bitmap.Config.ARGB_8888).also { output ->
                val canvas = Canvas(output)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    if (matrix != null) colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix(matrix))
                }
                val from = Rect(crop.left, crop.top, crop.left + crop.width, crop.top + crop.height)
                val to = Rect(0, 0, crop.width, crop.height)
                canvas.drawBitmap(source, from, to, paint)
                val alpha = (normalized.dim * 255f).toInt().coerceIn(0, 140)
                if (alpha > 0) canvas.drawColor(Color.argb(alpha, 0, 0, 0))
            }
        } else Bitmap.createBitmap(source, crop.left, crop.top, crop.width, crop.height)
    }

    /** Crops, positions, and dims the imported image before it becomes this mode's wallpaper. */
    fun renderStudio(context: Context, modeId: String, settings: WallpaperStudioSettings) {
        if (PrivateModeWallpapers.isUnlocked(modeId)) {
            val hasPending = PrivateModeWallpapers.hasPending(context, modeId)
            val inputBytes = PrivateModeWallpapers.readPendingOrWallpaper(context, modeId)
                ?: throw IOException("Choose a photo before applying it")
            val source = BitmapFactory.decodeByteArray(inputBytes, 0, inputBytes.size)
                ?: throw IOException("The selected photo could not be decoded")
            val result = renderStudioBitmap(context, source, settings)
            try {
                if (!PrivateModeWallpapers.sourceFile(context, modeId).isFile || hasPending) {
                    PrivateModeWallpapers.saveSource(context, modeId, inputBytes)
                }
                val output = ByteArrayOutputStream()
                if (!result.compress(Bitmap.CompressFormat.WEBP, 94, output)) {
                    throw IOException("Could not prepare the wallpaper")
                }
                val outputBytes = output.toByteArray()
                if (outputBytes.size <= 12 || outputBytes.size.toLong() > MAX_FILE_BYTES) {
                    throw IOException("Prepared wallpaper has an invalid size")
                }
                PrivateModeWallpapers.savePending(context, modeId, outputBytes)
            } finally {
                if (result !== source) result.recycle()
                source.recycle()
            }
            return
        }
        val pending = pendingFile(context, modeId)
        val inputFile = pending.takeIf { it.isFile } ?: HomeModeRepository.modeWallpaperFile(context, modeId)
        if (!inputFile.isFile) throw IOException("Choose a photo before applying it")
        val source = BitmapFactory.decodeFile(inputFile.absolutePath)
            ?: throw IOException("The selected photo could not be decoded")
        val result = renderStudioBitmap(context, source, settings)
        val temp = File(pending.parentFile, "${pending.name}.studio")
        try {
            // Keep the untouched source so users can reopen the studio and reframe it later.
            val sourceTarget = sourceFile(context, modeId)
            if (inputFile != sourceTarget) {
                sourceTarget.parentFile?.mkdirs()
                inputFile.copyTo(sourceTarget, overwrite = true)
            }
            temp.outputStream().use { output ->
                if (!result.compress(Bitmap.CompressFormat.WEBP, 94, output)) throw IOException("Could not prepare the wallpaper")
            }
            if (temp.length() <= 12L || temp.length() > MAX_FILE_BYTES) throw IOException("Prepared wallpaper has an invalid size")
            android.system.Os.rename(temp.absolutePath, pending.absolutePath)
        } finally {
            temp.delete()
            if (result !== source) result.recycle()
            source.recycle()
        }
    }

    fun restoreStudioSource(context: Context, modeId: String) {
        if (PrivateModeWallpapers.isUnlocked(modeId)) {
            if (PrivateModeWallpapers.hasPending(context, modeId)) return
            val bytes = PrivateModeWallpapers.readSource(context, modeId)
                ?: PrivateModeWallpapers.readWallpaper(context, modeId)
                ?: return
            PrivateModeWallpapers.savePending(context, modeId, bytes)
            return
        }
        val pending = pendingFile(context, modeId)
        if (pending.isFile) return
        val source = sourceFile(context, modeId).takeIf { it.isFile }
            ?: HomeModeRepository.modeWallpaperFile(context, modeId).takeIf { it.isFile }
            ?: return
        pending.parentFile?.mkdirs()
        source.copyTo(pending, overwrite = true)
    }

    fun stage(context: Context, uri: Uri, modeId: String): File {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = openPhotoStream(resolver, uri)
            ?: throw IOException("The selected photo could not be opened")
        // Bounds-only decoding intentionally returns null; dimensions are written to bounds.
        boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("The selected file is not an image")

        var sample = 1
        val maxEdge = 4096
        val maxPixels = 12_000_000L
        while (bounds.outWidth / sample > maxEdge || bounds.outHeight / sample > maxEdge ||
            (bounds.outWidth.toLong() / sample) * (bounds.outHeight.toLong() / sample) > maxPixels
        ) sample *= 2

        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = openPhotoStream(resolver, uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IOException("The selected photo could not be decoded")
        val orientation = runCatching {
            openPhotoStream(resolver, uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
                ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val bitmap = orient(decoded, orientation)
        if (PrivateModeWallpapers.isUnlocked(modeId)) {
            try {
                val output = ByteArrayOutputStream()
                if (!bitmap.compress(Bitmap.CompressFormat.WEBP, 92, output)) {
                    throw IOException("The selected photo could not be prepared")
                }
                val bytes = output.toByteArray()
                if (bytes.size <= 12) throw IOException("The selected photo is empty")
                if (bytes.size.toLong() > MAX_FILE_BYTES) throw IOException("The selected photo is too large to save as a wallpaper")
                PrivateModeWallpapers.savePending(context, modeId, bytes)
                pendingFile(context, modeId).delete()
                return PrivateModeWallpapers.pendingFile(context, modeId)
            } finally {
                if (bitmap !== decoded) bitmap.recycle()
                decoded.recycle()
            }
        }
        val target = pendingFile(context, modeId)
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, "${target.name}.next")
        try {
            temp.outputStream().use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.WEBP, 92, output)) throw IOException("The selected photo could not be prepared")
            }
            if (temp.length() <= 12L) throw IOException("The selected photo is empty")
            if (temp.length() > MAX_FILE_BYTES) throw IOException("The selected photo is too large to save as a wallpaper")
            android.system.Os.rename(temp.absolutePath, target.absolutePath)
            return target
        } finally {
            temp.delete()
            if (bitmap !== decoded) bitmap.recycle()
            decoded.recycle()
        }
    }

    /** Install the staged photo as this mode's cache; roll back the previous cache if Android rejects it. */
    fun commitAndApply(context: Context, modeId: String) {
        if (PrivateModeWallpapers.isUnlocked(modeId)) {
            val hadPending = PrivateModeWallpapers.hasPending(context, modeId)
            val bytes = PrivateModeWallpapers.readPendingOrWallpaper(context, modeId)
                ?: throw IOException("Choose a photo before applying it")
            val hadPrevious = PrivateModeWallpapers.hasWallpaper(context, modeId)
            val previousBytes = if (hadPending && hadPrevious) {
                PrivateModeWallpapers.readWallpaper(context, modeId)
            } else null
            try {
                if (hadPending) {
                    PrivateModeWallpapers.saveWallpaper(context, modeId, bytes)
                }
                LauncherWallpapers.applyBytes(context, bytes)
                PrivateModeWallpapers.deletePending(context, modeId)
                HomeModeRepository.modeWallpaperFile(context, modeId).delete()
            } catch (error: Exception) {
                if (hadPending) {
                    try {
                        if (previousBytes != null) {
                            PrivateModeWallpapers.saveWallpaper(context, modeId, previousBytes)
                        } else if (!hadPrevious) {
                            PrivateModeWallpapers.wallpaperFile(context, modeId).delete()
                        }
                    } catch (rollbackError: Exception) {
                        error.addSuppressed(rollbackError)
                    }
                }
                throw error
            }
            return
        }
        val staged = pendingFile(context, modeId)
        val target = HomeModeRepository.modeWallpaperFile(context, modeId)
        if (!staged.isFile && !target.isFile) throw IOException("Choose a photo before applying it")
        target.parentFile?.mkdirs()
        val backup = File(target.parentFile, "${target.name}.previous")
        val next = File(target.parentFile, "${target.name}.next")
        val hadPrevious = target.isFile
        var backupReady = false
        try {
            if (staged.isFile) {
                if (hadPrevious) {
                    target.copyTo(backup, overwrite = true)
                    backupReady = true
                }
                staged.copyTo(next, overwrite = true)
                android.system.Os.rename(next.absolutePath, target.absolutePath)
            }
            LauncherWallpapers.applyDownloadedFile(context, target)
            staged.delete()
            backup.delete()
        } catch (error: Exception) {
            if (backupReady && backup.isFile) {
                try {
                    android.system.Os.rename(backup.absolutePath, target.absolutePath)
                } catch (rollbackError: Exception) {
                    error.addSuppressed(rollbackError)
                }
            } else if (!hadPrevious) target.delete()
            throw error
        } finally {
            next.delete()
        }
    }

    private fun orient(source: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> { matrix.setRotate(180f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.setRotate(-90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
            else -> return source
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    /**
     * Photo Picker URIs are often backed by MediaProvider. On Android 16+, use
     * MediaStore's picker-aware typed-open API first; some provider-backed URIs
     * return null from ContentResolver.openInputStream even though they are valid.
     */
    private fun openPhotoStream(resolver: ContentResolver, uri: Uri): InputStream? {
        val isMediaStoreUri = uri.scheme == ContentResolver.SCHEME_CONTENT && uri.authority == MediaStore.AUTHORITY
        val openers = buildList<Pair<String, () -> InputStream?>> {
            if (Build.VERSION.SDK_INT >= 36 && isMediaStoreUri) {
                add("MediaStore typed" to {
                    MediaStore.openTypedAssetFileDescriptor(resolver, uri, "image/*", null, null)?.createInputStream()
                })
                add("MediaStore asset" to {
                    MediaStore.openAssetFileDescriptor(resolver, uri, "r", null)?.createInputStream()
                })
                add("MediaStore file" to {
                    MediaStore.openFileDescriptor(resolver, uri, "r", null)?.let { ParcelFileDescriptor.AutoCloseInputStream(it) }
                })
            }
            add("ContentResolver stream" to { resolver.openInputStream(uri) })
            if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
                add("ContentResolver typed" to {
                    resolver.openTypedAssetFileDescriptor(uri, "image/*", null)?.createInputStream()
                })
                add("ContentResolver file" to {
                    resolver.openFileDescriptor(uri, "r")?.let { ParcelFileDescriptor.AutoCloseInputStream(it) }
                })
            }
        }
        var failure: Exception? = null
        val emptyResults = mutableListOf<String>()
        for ((name, open) in openers) {
            try {
                val stream = open()
                if (stream != null) return stream
                emptyResults += name
            } catch (error: Exception) {
                emptyResults += "$name threw ${error.javaClass.simpleName}"
                if (failure == null) failure = error else failure.addSuppressed(error)
            }
        }
        if (failure != null) {
            throw IOException("No photo stream was available (${emptyResults.joinToString()})", failure)
        }
        if (emptyResults.isNotEmpty()) throw IOException("No photo stream was available (${emptyResults.joinToString()})")
        return null
    }

    private fun safeId(id: String) = id.replace(Regex("[^A-Za-z0-9_-]"), "_").take(80)

    private const val MAX_EDGE = 8192
    private const val MAX_PIXELS = 32_000_000L
    private const val MAX_FILE_BYTES = 50L * 1024 * 1024
    private const val PREVIEW_MAX_EDGE = 2048
    private const val PREVIEW_MAX_PIXELS = 4_000_000L
}
