package com.farid.sahheenialfajr.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.farid.sahheenialfajr.R
import com.farid.sahheenialfajr.alarm.AlarmScheduler
import com.farid.sahheenialfajr.data.AppPreferences
import com.farid.sahheenialfajr.data.LocaleHelper
import com.farid.sahheenialfajr.databinding.ActivityMainBinding
import com.farid.sahheenialfajr.domain.PrayerTimeCalculator
import com.farid.sahheenialfajr.location.LocationHelper
import com.farid.sahheenialfajr.model.CustomAlarmItem
import com.farid.sahheenialfajr.model.PrayerType
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputLayout
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: AppPreferences
    private var activeDialog: AlertDialog? = null
    private var pendingStartupLocation: Boolean = false

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        runOnUiThread {
            if (!isFinishing && !isDestroyed) {
                renderNextAlarmSummary()
                renderCustomAlarmsList()
            }
        }
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.any { it }
        if (granted) {
            fetchAndSaveCurrentLocation()
        } else {
            Toast.makeText(this, R.string.location_failed, Toast.LENGTH_LONG).show()
            CityPickerDialog.show(this, prefs) { renderAll() }
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        updatePermissionBanner()
        if (pendingStartupLocation) {
            pendingStartupLocation = false
            requestInitialLocationIfNeeded()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeHelper.applyScrollableInsets(binding.mainScrollView)

        prefs = AppPreferences(this)

        setupQuickActions()
        requestStartupPermissionsIfNeeded()
    }

    override fun onStart() {
        super.onStart()
        prefs.registerChangeListener(prefsListener)
    }

    override fun onStop() {
        prefs.unregisterChangeListener(prefsListener)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        renderAll()
    }

    override fun onDestroy() {
        activeDialog?.dismiss()
        activeDialog = null
        super.onDestroy()
    }

    private fun setupQuickActions() {
        binding.btnTestAlarm.setOnClickListener {
            AlarmScheduler.scheduleTestAlarm(this, delaySeconds = 5)
            Toast.makeText(this, R.string.test_alarm_scheduled, Toast.LENGTH_LONG).show()
        }

        binding.btnUpdateLocation.setOnClickListener {
            if (LocationHelper.hasLocationPermission(this)) {
                fetchAndSaveCurrentLocation()
            } else {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        }

        binding.btnPermissions.setOnClickListener {
            startActivity(Intent(this, PermissionsActivity::class.java))
        }

        binding.cardPermissionWarning.setOnClickListener {
            startActivity(Intent(this, PermissionsActivity::class.java))
        }

        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        binding.btnAddCustomAlarm.setOnClickListener {
            showCustomAlarmEditorDialog(existing = null)
        }
    }

    private fun requestStartupPermissionsIfNeeded() {
        val needsNotification = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !PermissionUtils.isNotificationGranted(this)

        if (needsNotification) {
            pendingStartupLocation = !prefs.hasLocationSet
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            requestInitialLocationIfNeeded()
        }
    }

    private fun requestInitialLocationIfNeeded() {
        if (prefs.hasLocationSet) return
        if (LocationHelper.hasLocationPermission(this)) {
            fetchAndSaveCurrentLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    private fun fetchAndSaveCurrentLocation() {
        binding.tvLocationSummary.text = getString(R.string.location_updating)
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
                val updatedMsg = getString(R.string.location_updated, resolved.cityName)
                Toast.makeText(this, updatedMsg, Toast.LENGTH_SHORT).show()
                binding.tvLocationSummary.announceForAccessibility(updatedMsg)
            } else {
                Toast.makeText(this, R.string.location_failed, Toast.LENGTH_LONG).show()
            }
            renderAll()
        }
    }

    private fun renderAll() {
        val isAr = LocaleHelper.isArabic(this)
        val methodDisplay = prefs.calcMethod.displayName(isAr)
        val locationLabel = if (prefs.hasLocationSet) {
            "${prefs.cityName} • $methodDisplay"
        } else {
            "${getString(R.string.location_not_set)} • $methodDisplay"
        }
        binding.tvLocationSummary.text = locationLabel

        updatePermissionBanner()
        renderNextAlarmSummary()
        renderPrayerCards()
        renderCustomAlarmsList()
    }

    private fun updatePermissionBanner() {
        binding.cardPermissionWarning.visibility =
            if (PermissionUtils.hasAnyCriticalMissing(this)) View.VISIBLE else View.GONE
    }

    private fun renderNextAlarmSummary() {
        val summary = AlarmScheduler.getNextScheduledSummary(this)
        binding.tvNextAlarmSummary.text = if (summary != null) {
            getString(R.string.next_alarm_format, summary.label, summary.formattedTime)
        } else {
            getString(R.string.next_alarm_none)
        }
    }

    private fun renderPrayerCards() {
        val isAr = LocaleHelper.isArabic(this)
        val schedule = PrayerTimeCalculator.calculateForDate(
            date = Date(),
            latitude = prefs.latitude,
            longitude = prefs.longitude,
            methodOption = prefs.calcMethod,
            useHanafiAsr = prefs.useHanafiAsr,
            manualAdjustments = prefs.getAllManualAdjustments()
        )

        binding.prayerCardsContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)

        for (prayer in PrayerType.entries) {
            val cardView = inflater.inflate(
                R.layout.item_prayer_alarm,
                binding.prayerCardsContainer,
                false
            )
            val tvName = cardView.findViewById<TextView>(R.id.tvPrayerName)
            val tvAdhan = cardView.findViewById<TextView>(R.id.tvAdhanTime)
            val tvSchedule = cardView.findViewById<TextView>(R.id.tvAlarmScheduleInfo)
            val switchAlarm = cardView.findViewById<MaterialSwitch>(R.id.switchPrayerAlarm)
            val btnEdit = cardView.findViewById<MaterialButton>(R.id.btnEditPrayerOffset)

            val prayerName = prayer.displayName(isAr)
            val adhanMillis = schedule.adhanTimesMillis.getValue(prayer)

            tvName.text = getString(R.string.prayer_title_format, prayerName)
            tvAdhan.text = getString(R.string.adhan_time_label, formatTimeMillis(adhanMillis))

            fun bindPrayerScheduleText() {
                val latestConfig = prefs.getPrayerAlarmConfig(prayer)
                val alarmMillis = adhanMillis + latestConfig.offsetMinutes * 60_000L
                val offsetDesc = formatOffsetDescription(latestConfig.offsetMinutes)
                tvSchedule.text = if (latestConfig.enabled) {
                    getString(R.string.alarm_time_label, formatTimeMillis(alarmMillis), offsetDesc)
                } else {
                    getString(R.string.alarm_disabled_label, offsetDesc)
                }
            }

            val config = prefs.getPrayerAlarmConfig(prayer)
            bindPrayerScheduleText()

            switchAlarm.setOnCheckedChangeListener(null)
            switchAlarm.isChecked = config.enabled
            switchAlarm.contentDescription = getString(R.string.prayer_switch_cd, prayerName)
            switchAlarm.setOnCheckedChangeListener { _, isChecked ->
                prefs.setPrayerEnabled(prayer, isChecked)
                if (isChecked) {
                    AlarmScheduler.schedulePrayerAlarm(this, prayer)
                } else {
                    AlarmScheduler.cancelPrayerAlarm(this, prayer)
                }
                // Update text in-place without rebuilding views to preserve TalkBack/Jieshuo focus
                bindPrayerScheduleText()
                renderNextAlarmSummary()
            }

            btnEdit.contentDescription = getString(R.string.btn_edit_timing_cd, prayerName)
            btnEdit.setOnClickListener {
                showOffsetDialog(prayer)
            }

            binding.prayerCardsContainer.addView(cardView)
        }
    }

    private fun renderCustomAlarmsList() {
        val isAr = LocaleHelper.isArabic(this)
        val alarms = prefs.getCustomAlarms()
        binding.customAlarmsContainer.removeAllViews()
        binding.tvNoCustomAlarms.visibility = if (alarms.isEmpty()) View.VISIBLE else View.GONE

        val inflater = LayoutInflater.from(this)
        for (item in alarms) {
            val card = inflater.inflate(
                R.layout.item_custom_alarm,
                binding.customAlarmsContainer,
                false
            )
            val tvTitle = card.findViewById<TextView>(R.id.tvCustomItemTitle)
            val tvTime = card.findViewById<TextView>(R.id.tvCustomItemTime)
            val tvMeta = card.findViewById<TextView>(R.id.tvCustomItemMeta)
            val switchItem = card.findViewById<MaterialSwitch>(R.id.switchCustomItem)
            val btnEdit = card.findViewById<MaterialButton>(R.id.btnEditCustomItem)
            val btnDelete = card.findViewById<MaterialButton>(R.id.btnDeleteCustomItem)

            val title = item.displayTitle(getString(R.string.custom_alarm_title))
            val formattedTime = formatHourMinute(item.hour, item.minute)
            val modeText = if (item.requireMathChallenge) {
                getString(R.string.custom_mode_math)
            } else {
                getString(R.string.custom_mode_normal)
            }
            val repeatText = item.repeatSummary(isAr)

            fun bindCustomStatusText(enabled: Boolean) {
                tvTime.text = if (enabled) {
                    getString(R.string.custom_time_enabled_format, formattedTime)
                } else {
                    getString(R.string.custom_time_disabled_format, formattedTime)
                }
            }

            tvTitle.text = title
            bindCustomStatusText(item.enabled)
            tvMeta.text = "$repeatText • $modeText"

            switchItem.setOnCheckedChangeListener(null)
            switchItem.isChecked = item.enabled
            switchItem.contentDescription = getString(R.string.custom_switch_cd_format, title, formattedTime)
            switchItem.setOnCheckedChangeListener { _, isChecked ->
                val latest = prefs.getCustomAlarmById(item.id) ?: item
                val updated = latest.copy(enabled = isChecked)
                prefs.saveCustomAlarm(updated)
                if (isChecked) {
                    AlarmScheduler.scheduleCustomAlarm(this, updated)
                } else {
                    AlarmScheduler.cancelCustomAlarm(this, updated.id)
                }
                // Update text in-place without rebuilding list to preserve TalkBack/Jieshuo focus
                bindCustomStatusText(isChecked)
                renderNextAlarmSummary()
            }

            btnEdit.contentDescription = getString(R.string.custom_edit_cd_format, title)
            btnEdit.setOnClickListener {
                val latest = prefs.getCustomAlarmById(item.id) ?: item
                showCustomAlarmEditorDialog(existing = latest)
            }

            btnDelete.contentDescription = getString(R.string.custom_delete_cd_format, title)
            btnDelete.setOnClickListener {
                confirmDeleteCustomAlarm(item)
            }

            binding.customAlarmsContainer.addView(card)
        }
    }

    private fun showCustomAlarmEditorDialog(existing: CustomAlarmItem?) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_custom_alarm_editor, null)
        val tvSelectedTime = dialogView.findViewById<TextView>(R.id.tvEditorSelectedTime)
        val btnPickTime = dialogView.findViewById<MaterialButton>(R.id.btnEditorPickTime)
        val etLabel = dialogView.findViewById<EditText>(R.id.etEditorLabel)
        val cbRequireMath = dialogView.findViewById<MaterialCheckBox>(R.id.cbEditorRequireMath)
        val rgRepeat = dialogView.findViewById<RadioGroup>(R.id.rgRepeatMode)
        val rbOnce = dialogView.findViewById<RadioButton>(R.id.rbRepeatOnce)
        val rbDays = dialogView.findViewById<RadioButton>(R.id.rbRepeatDays)
        val layoutDays = dialogView.findViewById<LinearLayout>(R.id.layoutRepeatDaysContainer)

        val dayCheckboxes = listOf(
            Calendar.SATURDAY to dialogView.findViewById<MaterialCheckBox>(R.id.cbDaySat),
            Calendar.SUNDAY to dialogView.findViewById<MaterialCheckBox>(R.id.cbDaySun),
            Calendar.MONDAY to dialogView.findViewById<MaterialCheckBox>(R.id.cbDayMon),
            Calendar.TUESDAY to dialogView.findViewById<MaterialCheckBox>(R.id.cbDayTue),
            Calendar.WEDNESDAY to dialogView.findViewById<MaterialCheckBox>(R.id.cbDayWed),
            Calendar.THURSDAY to dialogView.findViewById<MaterialCheckBox>(R.id.cbDayThu),
            Calendar.FRIDAY to dialogView.findViewById<MaterialCheckBox>(R.id.cbDayFri)
        )

        val nowCal = Calendar.getInstance().apply { add(Calendar.MINUTE, 30) }
        var selectedHour = existing?.hour ?: nowCal.get(Calendar.HOUR_OF_DAY)
        var selectedMinute = existing?.minute ?: nowCal.get(Calendar.MINUTE)

        fun updateTimeDisplay() {
            tvSelectedTime.text = formatHourMinute(selectedHour, selectedMinute)
        }
        updateTimeDisplay()

        etLabel.setText(existing?.label.orEmpty())
        cbRequireMath.isChecked = existing?.requireMathChallenge ?: true

        val initialDays = existing?.validRepeatDays.orEmpty()
        if (initialDays.isEmpty()) {
            rbOnce.isChecked = true
            layoutDays.visibility = View.GONE
        } else {
            rbDays.isChecked = true
            layoutDays.visibility = View.VISIBLE
            dayCheckboxes.forEach { (dayConst, cb) ->
                cb.isChecked = dayConst in initialDays
            }
        }

        rgRepeat.setOnCheckedChangeListener { _, checkedId ->
            layoutDays.visibility = if (checkedId == R.id.rbRepeatDays) View.VISIBLE else View.GONE
        }

        btnPickTime.setOnClickListener {
            TimePickerDialog(
                this,
                { _, h, m ->
                    selectedHour = h
                    selectedMinute = m
                    updateTimeDisplay()
                },
                selectedHour,
                selectedMinute,
                DateFormat.is24HourFormat(this)
            ).show()
        }

        val dialogTitle = if (existing == null) {
            R.string.dialog_add_custom_alarm
        } else {
            R.string.dialog_edit_custom_alarm
        }

        activeDialog?.dismiss()
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(dialogTitle)
            .setView(dialogView)
            .setPositiveButton(R.string.btn_save, null)
            .setNegativeButton(R.string.btn_cancel, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val chosenDays = if (rbDays.isChecked) {
                    dayCheckboxes.filter { it.second.isChecked }.map { it.first }.toSet()
                } else {
                    emptySet()
                }
                if (rbDays.isChecked && chosenDays.isEmpty()) {
                    Toast.makeText(this, R.string.select_at_least_one_day, Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }

                val id = existing?.id ?: prefs.nextCustomAlarmId()
                val preservedEnabled = existing?.enabled ?: true
                val item = CustomAlarmItem(
                    id = id,
                    enabled = preservedEnabled,
                    hour = selectedHour,
                    minute = selectedMinute,
                    label = etLabel.text?.toString().orEmpty().trim(),
                    requireMathChallenge = cbRequireMath.isChecked,
                    repeatDays = chosenDays
                )
                prefs.saveCustomAlarm(item)
                if (item.enabled) {
                    AlarmScheduler.scheduleCustomAlarm(this, item)
                } else {
                    AlarmScheduler.cancelCustomAlarm(this, item.id)
                }
                renderCustomAlarmsList()
                renderNextAlarmSummary()
                dialog.dismiss()
            }
        }
        activeDialog = dialog
        dialog.show()
    }

    private fun confirmDeleteCustomAlarm(item: CustomAlarmItem) {
        val title = item.displayTitle(getString(R.string.custom_alarm_title))
        activeDialog?.dismiss()
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.confirm_delete_alarm_title)
            .setMessage(getString(R.string.confirm_delete_alarm_msg, title))
            .setPositiveButton(R.string.btn_delete_alarm) { _, _ ->
                AlarmScheduler.cancelCustomAlarm(this, item.id)
                prefs.deleteCustomAlarm(item.id)
                renderCustomAlarmsList()
                renderNextAlarmSummary()
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
        activeDialog = dialog
    }

    private fun formatHourMinute(hour: Int, minute: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
        return formatTimeMillis(cal.timeInMillis)
    }

    private fun formatTimeMillis(millis: Long): String {
        val pattern = if (DateFormat.is24HourFormat(this)) "HH:mm" else "hh:mm a"
        val fmt = SimpleDateFormat(pattern, LocaleHelper.effectiveLocale(this)).apply {
            timeZone = TimeZone.getDefault()
        }
        return fmt.format(Date(millis))
    }

    private fun formatOffsetDescription(offsetMinutes: Int): String {
        return when {
            offsetMinutes < 0 -> {
                val minsText = resources.getQuantityString(R.plurals.minutes_count, -offsetMinutes, -offsetMinutes)
                getString(R.string.offset_before, minsText)
            }
            offsetMinutes > 0 -> {
                val minsText = resources.getQuantityString(R.plurals.minutes_count, offsetMinutes, offsetMinutes)
                getString(R.string.offset_after, minsText)
            }
            else -> getString(R.string.offset_exact)
        }
    }

    private fun showOffsetDialog(prayer: PrayerType) {
        val isAr = LocaleHelper.isArabic(this)
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_prayer_offset, null)
        val rgMode = dialogView.findViewById<RadioGroup>(R.id.rgOffsetMode)
        val rbBefore = dialogView.findViewById<RadioButton>(R.id.rbBeforeAdhan)
        val rbAt = dialogView.findViewById<RadioButton>(R.id.rbAtAdhan)
        val rbAfter = dialogView.findViewById<RadioButton>(R.id.rbAfterAdhan)
        val tilMinutes = dialogView.findViewById<TextInputLayout>(R.id.tilOffsetMinutes)
        val etMinutes = dialogView.findViewById<EditText>(R.id.etOffsetMinutes)

        val currentConfig = prefs.getPrayerAlarmConfig(prayer)
        val currentOffset = currentConfig.offsetMinutes
        when {
            currentOffset < 0 -> {
                rbBefore.isChecked = true
                etMinutes.setText((-currentOffset).toString())
            }
            currentOffset > 0 -> {
                rbAfter.isChecked = true
                etMinutes.setText(currentOffset.toString())
            }
            else -> {
                rbAt.isChecked = true
                etMinutes.setText("0")
                tilMinutes.visibility = View.GONE
            }
        }

        rgMode.setOnCheckedChangeListener { _, checkedId ->
            tilMinutes.error = null
            if (checkedId == R.id.rbAtAdhan) {
                tilMinutes.visibility = View.GONE
            } else {
                tilMinutes.visibility = View.VISIBLE
                if (etMinutes.text.isNullOrBlank() || etMinutes.text.toString() == "0") {
                    etMinutes.setText("15")
                }
            }
        }

        activeDialog?.dismiss()
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.dialog_offset_title, prayer.displayName(isAr)))
            .setView(dialogView)
            .setPositiveButton(R.string.btn_save, null)
            .setNegativeButton(R.string.btn_cancel, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val newOffset = if (rgMode.checkedRadioButtonId == R.id.rbAtAdhan) {
                    0
                } else {
                    val parsed = etMinutes.text?.toString()?.trim()?.toIntOrNull()
                    if (parsed == null || parsed !in 1..120) {
                        tilMinutes.error = getString(R.string.minutes_invalid_error)
                        return@setOnClickListener
                    }
                    if (rgMode.checkedRadioButtonId == R.id.rbAfterAdhan) parsed else -parsed
                }
                prefs.setPrayerOffset(prayer, newOffset)
                if (currentConfig.enabled) {
                    AlarmScheduler.schedulePrayerAlarm(this, prayer)
                }
                renderPrayerCards()
                renderNextAlarmSummary()
                dialog.dismiss()
            }
        }
        activeDialog = dialog
        dialog.show()
    }
}
