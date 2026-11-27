package com.farid.sahheenialfajr.ui

import android.Manifest
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.IntentCompat
import com.farid.sahheenialfajr.R
import com.farid.sahheenialfajr.alarm.AlarmScheduler
import com.farid.sahheenialfajr.data.AppPreferences
import com.farid.sahheenialfajr.databinding.ActivitySettingsBinding
import com.farid.sahheenialfajr.location.LocationHelper
import com.farid.sahheenialfajr.model.CalcMethodOption
import com.farid.sahheenialfajr.model.MathDifficulty
import com.farid.sahheenialfajr.model.PrayerType
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: AppPreferences

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it }) {
            fetchGpsLocation()
        } else {
            Toast.makeText(this, R.string.location_failed, Toast.LENGTH_LONG).show()
            CityPickerDialog.show(this, prefs) { renderValues() }
        }
    }

    private val ringtonePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val data = result.data
            val pickedUri = data?.let {
                IntentCompat.getParcelableExtra(
                    it,
                    RingtoneManager.EXTRA_RINGTONE_PICKED_URI,
                    Uri::class.java
                )
            }
            prefs.ringtoneUri = pickedUri?.toString()
            renderValues()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbarSettings)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        prefs = AppPreferences(this)
        setupListeners()
        renderValues()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun setupListeners() {
        binding.btnGpsLocationSetting.setOnClickListener {
            if (LocationHelper.hasLocationPermission(this)) {
                fetchGpsLocation()
            } else {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        }

        binding.btnPickCitySetting.setOnClickListener {
            CityPickerDialog.show(this, prefs) { renderValues() }
        }

        binding.btnChangeCalcMethod.setOnClickListener {
            showCalcMethodDialog()
        }

        binding.btnChangeMadhab.setOnClickListener {
            showMadhabDialog()
        }

        binding.btnManualAdjustments.setOnClickListener {
            showManualAdjustmentsMenu()
        }

        binding.btnChangeDifficulty.setOnClickListener {
            showDifficultyDialog()
        }

        binding.btnChangeProblemCount.setOnClickListener {
            showProblemCountDialog()
        }

        binding.btnChangeSnooze.setOnClickListener {
            showSnoozeDialog()
        }

        binding.btnPickRingtone.setOnClickListener {
            launchRingtonePicker()
        }

        binding.btnResetRingtone.setOnClickListener {
            prefs.ringtoneUri = null
            renderValues()
        }

        binding.switchVibration.setOnCheckedChangeListener { _, isChecked ->
            prefs.vibrateEnabled = isChecked
        }
    }

    private fun fetchGpsLocation() {
        binding.tvCurrentCitySetting.text = getString(R.string.location_updating)
        LocationHelper.fetchCurrentLocation(this) { resolved ->
            if (resolved != null) {
                prefs.saveLocation(
                    city = resolved.cityName,
                    country = resolved.countryCode,
                    lat = resolved.latitude,
                    lon = resolved.longitude,
                    autoSelectMethod = resolved.countryCode.isNotBlank()
                )
                AlarmScheduler.scheduleAllEnabled(this)
                Toast.makeText(
                    this,
                    getString(R.string.location_updated, resolved.cityName),
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(this, R.string.location_failed, Toast.LENGTH_LONG).show()
            }
            renderValues()
        }
    }

    private fun renderValues() {
        binding.tvCurrentCitySetting.text = if (prefs.hasLocationSet) {
            prefs.cityName
        } else {
            getString(R.string.location_not_set)
        }
        binding.tvCalcMethodValue.text = prefs.calcMethod.arabicName
        binding.tvMadhabValue.text = if (prefs.useHanafiAsr) {
            getString(R.string.madhab_hanafi)
        } else {
            getString(R.string.madhab_shafi)
        }
        binding.tvDifficultyValue.text = prefs.mathDifficulty.arabicLabel
        binding.tvProblemCountValue.text = "${prefs.problemCount} مسألة"
        binding.tvSnoozeValue.text = "${prefs.snoozeMinutes} دقائق"

        val ringtoneTitle = prefs.ringtoneUri?.let { uriStr ->
            try {
                RingtoneManager.getRingtone(this, Uri.parse(uriStr))?.getTitle(this)
            } catch (_: Exception) {
                null
            }
        }
        binding.tvRingtoneValue.text = ringtoneTitle ?: getString(R.string.ringtone_default)

        binding.switchVibration.setOnCheckedChangeListener(null)
        binding.switchVibration.isChecked = prefs.vibrateEnabled
        binding.switchVibration.setOnCheckedChangeListener { _, isChecked ->
            prefs.vibrateEnabled = isChecked
        }
    }

    private fun showCalcMethodDialog() {
        val methods = CalcMethodOption.entries
        val names = methods.map { it.arabicName }.toTypedArray()
        val currentIdx = methods.indexOf(prefs.calcMethod).coerceAtLeast(0)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.label_calc_method)
            .setSingleChoiceItems(names, currentIdx) { dialog, which ->
                prefs.calcMethod = methods[which]
                AlarmScheduler.scheduleAllEnabled(this)
                dialog.dismiss()
                renderValues()
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun showMadhabDialog() {
        val options = arrayOf(
            getString(R.string.madhab_shafi),
            getString(R.string.madhab_hanafi)
        )
        val currentIdx = if (prefs.useHanafiAsr) 1 else 0
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.label_madhab)
            .setSingleChoiceItems(options, currentIdx) { dialog, which ->
                prefs.useHanafiAsr = (which == 1)
                AlarmScheduler.scheduleAllEnabled(this)
                dialog.dismiss()
                renderValues()
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun showManualAdjustmentsMenu() {
        val prayers = PrayerType.entries
        val items = prayers.map { prayer ->
            val adj = prefs.getManualAdjustment(prayer)
            val sign = if (adj > 0) "+$adj" else adj.toString()
            "صلاة ${prayer.arabicName}: ($sign دقيقة)"
        }.toTypedArray()

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.btn_manual_adjustments)
            .setItems(items) { _, which ->
                showSinglePrayerAdjustmentDialog(prayers[which])
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun showSinglePrayerAdjustmentDialog(prayer: PrayerType) {
        val values = (-15..15).toList()
        val labels = values.map { v ->
            when {
                v > 0 -> "+$v دقيقة"
                v < 0 -> "$v دقيقة"
                else -> "0 (بدون تعديل)"
            }
        }.toTypedArray()
        val current = prefs.getManualAdjustment(prayer)
        val currentIdx = values.indexOf(current).coerceAtLeast(15)

        MaterialAlertDialogBuilder(this)
            .setTitle("تعديل دقائق أذان ${prayer.arabicName}")
            .setSingleChoiceItems(labels, currentIdx) { dialog, which ->
                prefs.setManualAdjustment(prayer, values[which])
                AlarmScheduler.scheduleAllEnabled(this)
                dialog.dismiss()
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun showDifficultyDialog() {
        val diffs = MathDifficulty.entries
        val labels = diffs.map { it.arabicLabel }.toTypedArray()
        val currentIdx = diffs.indexOf(prefs.mathDifficulty).coerceAtLeast(0)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.label_difficulty)
            .setSingleChoiceItems(labels, currentIdx) { dialog, which ->
                prefs.mathDifficulty = diffs[which]
                dialog.dismiss()
                renderValues()
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun showProblemCountDialog() {
        val counts = listOf(1, 2, 3, 4, 5)
        val labels = arrayOf(
            "١ مسألة (بسيط وسريع)",
            "٢ مسألتان",
            "٣ مسائل (موصى به علمياً لمن نومه ثقيل)",
            "٤ مسائل",
            "٥ مسائل"
        )
        val currentIdx = counts.indexOf(prefs.problemCount).coerceAtLeast(0)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.label_problem_count)
            .setSingleChoiceItems(labels, currentIdx) { dialog, which ->
                prefs.problemCount = counts[which]
                dialog.dismiss()
                renderValues()
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun showSnoozeDialog() {
        val durations = listOf(3, 5, 10, 15)
        val labels = durations.map { "$it دقائق" }.toTypedArray()
        val currentIdx = durations.indexOf(prefs.snoozeMinutes).coerceAtLeast(1)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.label_snooze_duration)
            .setSingleChoiceItems(labels, currentIdx) { dialog, which ->
                prefs.snoozeMinutes = durations[which]
                dialog.dismiss()
                renderValues()
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun launchRingtonePicker() {
        val currentUri = prefs.ringtoneUri?.let { Uri.parse(it) }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, currentUri)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, getString(R.string.btn_pick_ringtone))
        }
        ringtonePickerLauncher.launch(intent)
    }
}
