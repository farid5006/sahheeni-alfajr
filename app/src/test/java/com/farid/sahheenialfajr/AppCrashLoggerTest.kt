package com.farid.sahheenialfajr

import com.farid.sahheenialfajr.data.AppCrashLogger
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCrashLoggerTest {

    @Test
    fun formatReportIncludesMetadataAndStackTrace() {
        val ex = IllegalStateException("Test failure reason")
        val report = AppCrashLogger.formatReport(
            tag = "AlarmReceiver.startForegroundService",
            throwable = ex,
            sdkInt = 35,
            versionName = "1.0.0-beta7",
            timestampMillis = 1_700_000_000_000L
        )

        assertTrue(report.contains("Tag: AlarmReceiver.startForegroundService"))
        assertTrue(report.contains("AppVersion: 1.0.0-beta7"))
        assertTrue(report.contains("AndroidSDK: 35"))
        assertTrue(report.contains("IllegalStateException: Test failure reason"))
        assertTrue(report.length <= AppCrashLogger.MAX_REPORT_LENGTH)
    }

    @Test
    fun formatReportTruncatesOversizedTracesWithinMaxLength() {
        val hugeMessage = "X".repeat(AppCrashLogger.MAX_REPORT_LENGTH + 1500)
        val ex = RuntimeException(hugeMessage)
        val report = AppCrashLogger.formatReport(
            tag = "Uncaught:main",
            throwable = ex,
            sdkInt = 36,
            versionName = "1.0.0-beta7",
            timestampMillis = 1_700_000_000_000L
        )

        assertTrue(report.length <= AppCrashLogger.MAX_REPORT_LENGTH)
        assertTrue(report.endsWith("...[truncated]"))
    }
}
