package com.farid.sahheenialfajr.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.farid.sahheenialfajr.alarm.AlarmForegroundService
import com.farid.sahheenialfajr.alarm.AlarmScheduler
import com.farid.sahheenialfajr.location.LocationHelper

object PermissionUtils {

    fun isNotificationGranted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val channel = nm?.getNotificationChannel(AlarmForegroundService.CHANNEL_ID)
            if (channel != null && channel.importance < NotificationManager.IMPORTANCE_HIGH) {
                return false
            }
        }
        return true
    }

    fun isExactAlarmGranted(context: Context): Boolean =
        AlarmScheduler.canScheduleExactAlarms(context)

    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isFullScreenIntentGranted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return true
        return nm.canUseFullScreenIntent()
    }

    fun isLocationGranted(context: Context): Boolean =
        LocationHelper.hasLocationPermission(context)

    fun hasAnyCriticalMissing(context: Context): Boolean {
        return !isNotificationGranted(context) ||
            !isExactAlarmGranted(context) ||
            !isFullScreenIntentGranted(context) ||
            !isBatteryOptimizationIgnored(context)
    }
}
