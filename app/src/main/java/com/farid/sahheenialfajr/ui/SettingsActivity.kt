package com.farid.sahheenialfajr.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.IntentCompat
import androidx.core.os.LocaleListCompat
import com.farid.sahheenialfajr.R
import com.farid.sahheenialfajr.alarm.AlarmScheduler
import com.farid.sahheenialfajr.data.AppCrashLogger
import com.farid.sahheenialfajr.data.AppPreferences
import com.farid.sahheenialfajr.data.LocaleHelper
import com.farid.sahheenialfajr.databinding.ActivitySettingsBinding
import com.farid.sahheenialfajr.location.LocationHelper
import com.farid.sahheenialfajr.model.CalcMethodOption
import com.farid.sahheenialfajr.model.MathDifficulty
import com.farid.sahheenialfajr.model.PrayerType
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: AppPreferences
    private var activeDialog: AlertDialog? = null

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
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeHelper.applyToolbarAndScrollInsets(binding.toolbarSettings, binding.settingsScrollView)

        setSupportActionBar(binding.toolbarSettings)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        prefs = AppPreferences(this)
        setupListeners()
        renderValues()
    }

    override fun onDestroy() {
        activeDialog?.dismiss()
        activeDialog = null
        super.onDestroy()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun setupListeners() {
        binding.btnChangeLanguage.setOnClickListener {
            showLanguageDialog()
        }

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

        binding.btnCopyCrashLog.setOnClickListener {
            val log = AppCrashLogger.getLastCrashLog(this) ?: return@setOnClickListener
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("Sahheeni Crash Log", log))
            Toast.makeText(this, R.string.crash_log_copied_toast, Toast.LENGTH_SHORT).show()
        }

        binding.btnClearCrashLog.setOnClickListener {
            AppCrashLogger.clearLastCrashLog(this)
            renderValues()
        }
    }

    private fun fetchGpsLocation() {
        binding.tvCurrentCitySetting.text = getString(R.string.location_updating)
        LocationHelper.fetchCurrentLocation(this) { resolved ->
            if (isFinishing || isDestroyed) return@fetchCurrentLocation
            if (resolved != null) {
                val autoMethod = !prefs.hasUserSelectedCalcMethod && resolved.countryCode.isNotBlank()
                prefs.saveLocation(
                    city = resolved.cityName,
                    country = resolved.countryCode,
                    lat = resolved.latitude,
                    lon = resolved.longitude,
                    autoSelectMethod = autoMethod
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
        val isAr = LocaleHelper.isArabic(this)
        val appLocales = AppCompatDelegate.getApplicationLocales()
        val langTag = if (appLocales.isEmpty) "" else appLocales[0]?.language.orEmpty()
        binding.tvLanguageValue.text = when (langTag) {
            "ar" -> getString(R.string.lang_arabic)
            "en" -> getString(R.string.lang_english)
            else -> getString(R.string.lang_system)
        }

        binding.tvCurrentCitySetting.text = if (prefs.hasLocationSet) {
            prefs.cityName
        } else {
            getString(R.string.location_not_set)
        }
        binding.tvCalcMethodValue.text = prefs.calcMethod.displayName(isAr)
        binding.tvMadhabValue.text = if (prefs.useHanafiAsr) {
            getString(R.string.madhab_hanafi)
        } else {
            getString(R.string.madhab_shafi)
        }
        binding.tvDifficultyValue.text = prefs.mathDifficulty.displayLabel(isAr)
        binding.tvProblemCountValue.text = resources.getQuantityString(
            R.plurals.problems_count,
            prefs.problemCount,
            prefs.problemCount
        )
        binding.tvSnoozeValue.text = resources.getQuantityString(
            R.plurals.minutes_count,
            prefs.snoozeMinutes,
            prefs.snoozeMinutes
        )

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

        val crashLog = AppCrashLogger.getLastCrashLog(this)
        binding.cardDiagnostics.visibility = if (crashLog.isNullOrBlank()) View.GONE else View.VISIBLE
    }

    private fun showLanguageDialog() {
        val labels = arrayOf(
            getString(R.string.lang_system),
            getString(R.string.lang_arabic),
            getString(R.string.lang_english)
        )
        val appLocales = AppCompatDelegate.getApplicationLocales()
        val currentIdx = when (if (appLocales.isEmpty) "" else appLocales[0]?.language.orEmpty()) {
            "ar" -> 1
            "en" -> 2
            else -> 0
        }

        activeDialog?.dismiss()
        activeDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.label_language)
            .setSingleChoiceItems(labels, currentIdx) { dialog, which ->
                val targetLocales = when (which) {
                    1 -> LocaleListCompat.forLanguageTags("ar")
                    2 -> LocaleListCompat.forLanguageTags("en")
                    else -> LocaleListCompat.getEmptyLocaleList()
                }
                dialog.dismiss()
                AppCompatDelegate.setApplicationLocales(targetLocales)
                AlarmScheduler.scheduleAllEnabled(this)
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun showCalcMethodDialog() {
        val isAr = LocaleHelper.isArabic(this)
        val methods = CalcMethodOption.entries
        val names = methods.map { it.displayName(isAr) }.toTypedArray()
        val currentIdx = methods.indexOf(prefs.calcMethod).let { if (it >= 0) it else 0 }
        activeDialog?.dismiss()
        activeDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.label_calc_method)
            .setSingleChoiceItems(names, currentIdx) { dialog, which ->
                prefs.calcMethod = methods[which]
                prefs.hasUserSelectedCalcMethod = true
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
        activeDialog?.dismiss()
        activeDialog = MaterialAlertDialogBuilder(this)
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
        val isAr = LocaleHelper.isArabic(this)
        val prayers = PrayerType.entries
        val items = prayers.map { prayer ->
            val adj = prefs.getManualAdjustment(prayer)
            val adjLabel = formatAdjustmentMinutes(adj)
            getString(R.string.manual_adj_item_format, prayer.displayName(isAr), adjLabel)
        }.toTypedArray()

        activeDialog?.dismiss()
        activeDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.btn_manual_adjustments)
            .setItems(items) { _, which ->
                showSinglePrayerAdjustmentDialog(prayers[which])
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun showSinglePrayerAdjustmentDialog(prayer: PrayerType) {
        val isAr = LocaleHelper.isArabic(this)
        val values = (-15..15).toList()
        val labels = values.map { formatAdjustmentMinutes(it) }.toTypedArray()
        val current = prefs.getManualAdjustment(prayer)
        val currentIdx = values.indexOf(current).let { if (it >= 0) it else 15 }

        activeDialog?.dismiss()
        activeDialog = MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.manual_adj_prayer_title, prayer.displayName(isAr)))
            .setSingleChoiceItems(labels, currentIdx) { dialog, which ->
                prefs.setManualAdjustment(prayer, values[which])
                AlarmScheduler.scheduleAllEnabled(this)
                dialog.dismiss()
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun formatAdjustmentMinutes(minutes: Int): String {
        return when {
            minutes > 0 -> "+${resources.getQuantityString(R.plurals.minutes_count, minutes, minutes)}"
            minutes < 0 -> "-${resources.getQuantityString(R.plurals.minutes_count, -minutes, -minutes)}"
            else -> getString(R.string.manual_adj_zero)
        }
    }

    private fun showDifficultyDialog() {
        val isAr = LocaleHelper.isArabic(this)
        val diffs = MathDifficulty.entries
        val labels = diffs.map { it.displayLabel(isAr) }.toTypedArray()
        val currentIdx = diffs.indexOf(prefs.mathDifficulty).let { if (it >= 0) it else 0 }
        activeDialog?.dismiss()
        activeDialog = MaterialAlertDialogBuilder(this)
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
            getString(R.string.problem_count_option_1),
            resources.getQuantityString(R.plurals.problems_count, 2, 2),
            getString(R.string.problem_count_option_3),
            resources.getQuantityString(R.plurals.problems_count, 4, 4),
            resources.getQuantityString(R.plurals.problems_count, 5, 5)
        )
        val currentIdx = counts.indexOf(prefs.problemCount).let { if (it >= 0) it else 0 }
        activeDialog?.dismiss()
        activeDialog = MaterialAlertDialogBuilder(this)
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
        val labels = durations.map {
            resources.getQuantityString(R.plurals.minutes_count, it, it)
        }.toTypedArray()
        val currentIdx = durations.indexOf(prefs.snoozeMinutes).let { if (it >= 0) it else 1 }
        activeDialog?.dismiss()
        activeDialog = MaterialAlertDialogBuilder(this)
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
