package com.farid.sahheenialfajr.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.farid.sahheenialfajr.R
import com.farid.sahheenialfajr.databinding.ActivityPermissionsBinding
import com.google.android.material.button.MaterialButton

class PermissionsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPermissionsBinding

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        renderPermissions()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPermissionsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbarPermissions)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
    }

    override fun onResume() {
        super.onResume()
        renderPermissions()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    @SuppressLint("BatteryLife")
    private fun renderPermissions() {
        binding.permissionsContainer.removeAllViews()

        addPermissionCard(
            title = getString(R.string.perm_notifications_title),
            description = getString(R.string.perm_notifications_desc),
            granted = PermissionUtils.isNotificationGranted(this),
            onAction = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                } else {
                    openAppNotificationSettings()
                }
            }
        )

        addPermissionCard(
            title = getString(R.string.perm_exact_alarm_title),
            description = getString(R.string.perm_exact_alarm_desc),
            granted = PermissionUtils.isExactAlarmGranted(this),
            onAction = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    openSettingsIntent(
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:$packageName")
                    )
                } else {
                    openAppDetailsSettings()
                }
            }
        )

        addPermissionCard(
            title = getString(R.string.perm_battery_title),
            description = getString(R.string.perm_battery_desc),
            granted = PermissionUtils.isBatteryOptimizationIgnored(this),
            onAction = {
                openSettingsIntent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:$packageName")
                )
            }
        )

        addPermissionCard(
            title = getString(R.string.perm_fullscreen_title),
            description = getString(R.string.perm_fullscreen_desc),
            granted = PermissionUtils.isFullScreenIntentGranted(this),
            onAction = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    openSettingsIntent(
                        Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                        Uri.parse("package:$packageName")
                    )
                } else {
                    openAppNotificationSettings()
                }
            }
        )

        addPermissionCard(
            title = getString(R.string.perm_location_title),
            description = getString(R.string.perm_location_desc),
            granted = PermissionUtils.isLocationGranted(this),
            onAction = {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        )
    }

    private fun addPermissionCard(
        title: String,
        description: String,
        granted: Boolean,
        onAction: () -> Unit
    ) {
        val row = LayoutInflater.from(this).inflate(
            R.layout.item_permission_row,
            binding.permissionsContainer,
            false
        )
        val ivStatus = row.findViewById<ImageView>(R.id.ivPermStatus)
        val tvTitle = row.findViewById<TextView>(R.id.tvPermTitle)
        val tvBadge = row.findViewById<TextView>(R.id.tvPermBadge)
        val tvDesc = row.findViewById<TextView>(R.id.tvPermDesc)
        val btnOpen = row.findViewById<MaterialButton>(R.id.btnOpenPermSetting)

        tvTitle.text = title
        tvDesc.text = description

        if (granted) {
            ivStatus.setImageResource(R.drawable.ic_check)
            tvBadge.text = getString(R.string.status_granted)
            tvBadge.setTextColor(ContextCompat.getColor(this, R.color.status_success))
            tvBadge.setBackgroundColor(ContextCompat.getColor(this, R.color.status_success_bg))
            btnOpen.isEnabled = false
            btnOpen.alpha = 0.6f
        } else {
            ivStatus.setImageResource(R.drawable.ic_warning)
            tvBadge.text = getString(R.string.status_missing)
            tvBadge.setTextColor(ContextCompat.getColor(this, R.color.status_error))
            tvBadge.setBackgroundColor(ContextCompat.getColor(this, R.color.status_error_bg))
            btnOpen.isEnabled = true
            btnOpen.alpha = 1.0f
        }

        btnOpen.contentDescription = "فتح إعداد $title"
        btnOpen.setOnClickListener { onAction() }

        binding.permissionsContainer.addView(row)
    }

    private fun openSettingsIntent(action: String, data: Uri) {
        try {
            startActivity(Intent(action, data))
        } catch (_: Exception) {
            openAppDetailsSettings()
        }
    }

    private fun openAppNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            openAppDetailsSettings()
        }
    }

    private fun openAppDetailsSettings() {
        startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName")
            )
        )
    }
}
