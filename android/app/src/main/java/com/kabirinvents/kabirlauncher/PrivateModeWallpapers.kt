package com.kabirinvents.kabirlauncher

import android.content.Context
import android.system.Os
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Encrypted at-rest storage for Private Home Mode wallpaper assets.
 * Decrypted image bytes are held in memory only and never written to shared plaintext paths.
 */
internal object PrivateModeWallpapers {
    const val PURPOSE_WALLPAPER = "wallpaper"
    const val PURPOSE_SOURCE = "wallpaper_source"
    const val PURPOSE_PENDING = "wallpaper_pending"

    fun wallpaperFile(context: Context, modeId: String): File =
        File(File(context.filesDir, "wallpapers/home_modes"), "${safeId(modeId)}.enc")

    fun sourceFile(context: Context, modeId: String): File =
        File(File(context.filesDir, "wallpapers/home_modes"), "${safeId(modeId)}-source.enc")

    fun pendingFile(context: Context, modeId: String): File =
        File(File(context.cacheDir, "wallpaper-picks"), "${safeId(modeId)}.enc")

    fun isUnlocked(modeId: String): Boolean = PrivateModeSession.modeId == modeId

    fun hasWallpaper(context: Context, modeId: String): Boolean = wallpaperFile(context, modeId).isFile
    fun hasPending(context: Context, modeId: String): Boolean = pendingFile(context, modeId).isFile
    fun hasPendingOrWallpaper(context: Context, modeId: String): Boolean =
        pendingFile(context, modeId).isFile || wallpaperFile(context, modeId).isFile

    fun saveWallpaper(context: Context, modeId: String, plain: ByteArray) {
        writeSealed(wallpaperFile(context, modeId), modeId, PURPOSE_WALLPAPER, plain)
    }

    fun saveSource(context: Context, modeId: String, plain: ByteArray) {
        writeSealed(sourceFile(context, modeId), modeId, PURPOSE_SOURCE, plain)
    }

    fun savePending(context: Context, modeId: String, plain: ByteArray) {
        writeSealed(pendingFile(context, modeId), modeId, PURPOSE_PENDING, plain)
    }

    fun readWallpaper(context: Context, modeId: String, authorized: Boolean = false): ByteArray? {
        if (!authorized && !isUnlocked(modeId)) return null
        return readSealed(wallpaperFile(context, modeId), modeId, PURPOSE_WALLPAPER)
    }

    fun readSource(context: Context, modeId: String, authorized: Boolean = false): ByteArray? {
        if (!authorized && !isUnlocked(modeId)) return null
        return readSealed(sourceFile(context, modeId), modeId, PURPOSE_SOURCE)
    }

    fun readPending(context: Context, modeId: String, authorized: Boolean = false): ByteArray? {
        if (!authorized && !isUnlocked(modeId)) return null
        return readSealed(pendingFile(context, modeId), modeId, PURPOSE_PENDING)
    }

    fun readPendingOrWallpaper(context: Context, modeId: String, authorized: Boolean = false): ByteArray? {
        if (!authorized && !isUnlocked(modeId)) return null
        return readPending(context, modeId, authorized = true)
            ?: readWallpaper(context, modeId, authorized = true)
    }

    fun deletePending(context: Context, modeId: String) {
        pendingFile(context, modeId).delete()
    }

    fun deleteWallpaper(context: Context, modeId: String) {
        wallpaperFile(context, modeId).delete()
        sourceFile(context, modeId).delete()
    }

    fun deleteAll(context: Context, modeId: String) {
        wallpaperFile(context, modeId).delete()
        sourceFile(context, modeId).delete()
        pendingFile(context, modeId).delete()
    }

    class MigrationHandle(
        private val onCommit: () -> Unit,
        private val onRollback: () -> Unit
    ) {
        fun commit() = onCommit()
        fun rollback() = onRollback()
    }

    /**
     * Encrypts any public wallpaper files owned by [modeId] into `.enc` files.
     * Call [MigrationHandle.commit] only after SharedPreferences commit succeeds;
     * call [MigrationHandle.rollback] on any failure so original plaintext files remain intact.
     */
    fun encryptPublicAssets(
        context: Context,
        modeId: String,
        wallpaperStyle: Int,
        isActive: Boolean
    ): MigrationHandle {
        val publicWallpaper = HomeModeRepository.modeWallpaperFile(context, modeId)
        val currentWallpaper = File(context.filesDir, "wallpapers/current.webp")
        val publicSource = PersonalWallpaper.sourceFile(context, modeId)
        val publicPending = PersonalWallpaper.pendingFile(context, modeId)

        val wallpaperInput = when {
            publicWallpaper.isFile -> publicWallpaper
            isActive && wallpaperStyle > 0 && currentWallpaper.isFile -> currentWallpaper
            else -> null
        }

        val createdEnc = mutableListOf<File>()
        try {
            if (wallpaperInput != null) {
                val target = wallpaperFile(context, modeId)
                writeSealed(target, modeId, PURPOSE_WALLPAPER, wallpaperInput.readBytes())
                createdEnc += target
            }
            if (publicSource.isFile) {
                val target = sourceFile(context, modeId)
                writeSealed(target, modeId, PURPOSE_SOURCE, publicSource.readBytes())
                createdEnc += target
            }
            if (publicPending.isFile) {
                val target = pendingFile(context, modeId)
                writeSealed(target, modeId, PURPOSE_PENDING, publicPending.readBytes())
                createdEnc += target
            }
        } catch (error: Exception) {
            createdEnc.forEach { it.delete() }
            throw error
        }

        return MigrationHandle(
            onCommit = {
                publicWallpaper.delete()
                publicSource.delete()
                publicPending.delete()
                if (isActive) currentWallpaper.delete()
            },
            onRollback = {
                createdEnc.forEach { it.delete() }
            }
        )
    }

    /**
     * Decrypts `.enc` assets for [modeId] back to public plaintext files when disabling Private mode.
     * Leaves `.enc` files intact until [MigrationHandle.commit] is called.
     */
    fun decryptToPublicAssets(
        context: Context,
        modeId: String,
        wallpaperStyle: Int,
        isActive: Boolean
    ): MigrationHandle {
        val encWallpaper = wallpaperFile(context, modeId)
        val encSource = sourceFile(context, modeId)
        val encPending = pendingFile(context, modeId)

        val writtenPublic = mutableListOf<File>()
        val encToDelete = mutableListOf<File>()
        try {
            if (encWallpaper.isFile) {
                val plain = readSealed(encWallpaper, modeId, PURPOSE_WALLPAPER)
                    ?: throw IOException("Private wallpaper could not be decrypted")
                val target = HomeModeRepository.modeWallpaperFile(context, modeId)
                writeAtomic(target, plain)
                writtenPublic += target
                encToDelete += encWallpaper
                if (isActive && wallpaperStyle > 0) {
                    val current = File(context.filesDir, "wallpapers/current.webp")
                    writeAtomic(current, plain)
                    writtenPublic += current
                }
            }
            if (encSource.isFile) {
                val plain = readSealed(encSource, modeId, PURPOSE_SOURCE)
                    ?: throw IOException("Private wallpaper source could not be decrypted")
                val target = PersonalWallpaper.sourceFile(context, modeId)
                writeAtomic(target, plain)
                writtenPublic += target
                encToDelete += encSource
            }
            if (encPending.isFile) {
                val plain = readSealed(encPending, modeId, PURPOSE_PENDING)
                    ?: throw IOException("Private staged wallpaper could not be decrypted")
                val target = PersonalWallpaper.pendingFile(context, modeId)
                writeAtomic(target, plain)
                writtenPublic += target
                encToDelete += encPending
            }
        } catch (error: Exception) {
            writtenPublic.forEach { it.delete() }
            throw error
        }

        return MigrationHandle(
            onCommit = {
                encToDelete.forEach { it.delete() }
            },
            onRollback = {
                writtenPublic.forEach { it.delete() }
            }
        )
    }

    private fun writeSealed(target: File, modeId: String, purpose: String, plain: ByteArray) {
        val sealed = PrivateModeCipher.sealBytes(modeId, purpose, plain)
        writeAtomic(target, sealed)
    }

    private fun readSealed(file: File, modeId: String, purpose: String): ByteArray? {
        if (!file.isFile) return null
        return PrivateModeCipher.openBytes(modeId, purpose, file.readBytes())
    }

    private fun writeAtomic(target: File, bytes: ByteArray) {
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, "${target.name}.${UUID.randomUUID()}.tmp")
        try {
            temp.writeBytes(bytes)
            Os.rename(temp.absolutePath, target.absolutePath)
        } finally {
            temp.delete()
        }
    }

    private fun safeId(id: String) = id.replace(Regex("[^A-Za-z0-9_-]"), "_").take(80)
}
