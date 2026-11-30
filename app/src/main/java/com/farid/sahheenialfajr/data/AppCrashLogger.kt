package com.farid.sahheenialfajr.data

import android.content.Context
import android.os.Build
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Captures uncaught exceptions and non-fatal alarm service failures into Device Protected Storage
 * so issues occurring without ADB can be copied from Settings.
 */
object AppCrashLogger {

    const val MAX_REPORT_LENGTH = 3500
    private const val TRUNCATION_SUFFIX = "\n...[truncated]"

    @Volatile
    private var installed = false

    fun install(appContext: Context) {
        if (installed) return
        val safeContext = appContext.applicationContext ?: appContext
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                saveCrashReport(safeContext, "Uncaught:${thread.name}", throwable)
            } catch (_: Throwable) {
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
        installed = true
    }

    fun recordNonFatal(context: Context, tag: String, throwable: Throwable) {
        try {
            val safeContext = context.applicationContext ?: context
            saveCrashReport(safeContext, tag, throwable)
        } catch (_: Throwable) {
        }
    }

    fun getLastCrashLog(context: Context): String? {
        return try {
            val safeContext = context.applicationContext ?: context
            AppPreferences(safeContext).lastCrashLog
        } catch (_: Throwable) {
            null
        }
    }

    fun clearLastCrashLog(context: Context) {
        try {
            val safeContext = context.applicationContext ?: context
            AppPreferences(safeContext).saveCrashLogSync(null)
        } catch (_: Throwable) {
        }
    }

    fun formatReport(
        tag: String,
        throwable: Throwable,
        sdkInt: Int,
        versionName: String,
        timestampMillis: Long
    ): String {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val stackWriter = StringWriter()
        PrintWriter(stackWriter).use { pw ->
            throwable.printStackTrace(pw)
        }

        val fullReport = buildString {
            append("Tag: ").append(tag).append('\n')
            append("Time: ").append(dateFormat.format(Date(timestampMillis))).append('\n')
            append("AppVersion: ").append(versionName).append('\n')
            append("AndroidSDK: ").append(sdkInt).append('\n')
            append(stackWriter.toString().trimEnd())
        }

        if (fullReport.length <= MAX_REPORT_LENGTH) {
            return fullReport
        }
        val maxBodyLength = (MAX_REPORT_LENGTH - TRUNCATION_SUFFIX.length).coerceAtLeast(0)
        return fullReport.take(maxBodyLength) + TRUNCATION_SUFFIX
    }

    private fun saveCrashReport(context: Context, tag: String, throwable: Throwable) {
        val versionName = try {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)?.versionName ?: "unknown"
        } catch (_: Exception) {
            "unknown"
        }
        val report = formatReport(
            tag = tag,
            throwable = throwable,
            sdkInt = Build.VERSION.SDK_INT,
            versionName = versionName,
            timestampMillis = System.currentTimeMillis()
        )
        AppPreferences(context).saveCrashLogSync(report)
    }
}
