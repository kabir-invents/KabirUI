package com.kabirinvents.kabirlauncher

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object CrashReporter {
    private const val LATEST_FILE = "last_crash.txt"
    private const val HISTORY_FILE = "crash_history.txt"
    private const val MAX_HISTORY_BYTES = 64 * 1024

    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val report = formatReport(appContext, thread, throwable)
                File(appContext.filesDir, LATEST_FILE).writeText(report)
                val history = File(appContext.filesDir, HISTORY_FILE)
                if (history.exists() && history.length() > MAX_HISTORY_BYTES) {
                    history.writeText(report)
                } else {
                    history.appendText("\n\n$report")
                }
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun hasReport(context: Context): Boolean =
        File(context.applicationContext.filesDir, LATEST_FILE).let { it.isFile && it.length() > 0L }

    fun readLatest(context: Context): String? = runCatching {
        val file = File(context.applicationContext.filesDir, LATEST_FILE)
        if (file.isFile && file.length() > 0L) file.readText() else null
    }.getOrNull()

    fun clear(context: Context) {
        runCatching {
            File(context.applicationContext.filesDir, LATEST_FILE).delete()
            File(context.applicationContext.filesDir, HISTORY_FILE).delete()
        }
    }

    private fun formatReport(context: Context, thread: Thread, throwable: Throwable): String {
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
        }.getOrNull()
        val versionName = pkgInfo?.versionName ?: "unknown"
        val versionCode = if (pkgInfo != null && Build.VERSION.SDK_INT >= 28) pkgInfo.longVersionCode else 0L
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        return buildString {
            appendLine("=== KabirUI Crash Report ===")
            appendLine("Time: $time")
            appendLine("Version: $versionName ($versionCode)")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT})")
            appendLine("Thread: ${thread.name}")
            appendLine()
            append(sw.toString())
        }
    }
}
