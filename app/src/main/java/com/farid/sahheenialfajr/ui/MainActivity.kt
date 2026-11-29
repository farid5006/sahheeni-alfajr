package com.farid.sahheenialfajr.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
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
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.farid.sahheenialfajr.R
import com.farid.sahheenialfajr.alarm.AlarmScheduler
import com.farid.sahheenialfajr.data.AppPreferences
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
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: AppPreferences
    private val timeFormat = SimpleDateFormat("hh:mm a", Locale("ar"))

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
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = AppPreferences(this)

        setupQuickActions()
        requestStartupPermissionsIfNeeded()
    }

    override fun onResume() {
        super.onResume()
        renderAll()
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !PermissionUtils.isNotificationGranted(this)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (!prefs.hasLocationSet) {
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
    }

    private fun fetchAndSaveCurrentLocation() {
        binding.tvLocationSummary.text = getString(R.string.location_updating)
        LocationHelper.fetchCurrentLocation(this) { resolved ->
            if (resolved != null) {
                val shouldAutoMethod = !prefs.hasLocationSet || resolved.countryCode.isNotBlank()
                prefs.saveLocation(
                    city = resolved.cityName,
                    country = resolved.countryCode,
                    lat = resolved.latitude,
                    lon = resolved.longitude,
                    autoSelectMethod = shouldAutoMethod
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
            renderAll()
        }
    }

    private fun renderAll() {
        val locationLabel = if (prefs.hasLocationSet) {
            "${prefs.cityName} • ${prefs.calcMethod.arabicName}"
        } else {
            "${getString(R.string.location_not_set)} • ${prefs.calcMethod.arabicName}"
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
            "${summary.label} — الساعة ${summary.formattedTime}"
        } else {
            getString(R.string.next_alarm_none)
        }
    }

    private fun renderPrayerCards() {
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

            val config = prefs.getPrayerAlarmConfig(prayer)
            val adhanMillis = schedule.adhanTimesMillis.getValue(prayer)
            val alarmMillis = adhanMillis + config.offsetMinutes * 60_000L

            tvName.text = "صلاة ${prayer.arabicName}"
            tvAdhan.text = getString(R.string.adhan_time_label, timeFormat.format(Date(adhanMillis)))

            val offsetDesc = formatOffsetDescription(config.offsetMinutes)
            tvSchedule.text = if (config.enabled) {
                getString(R.string.alarm_time_label, timeFormat.format(Date(alarmMillis)), offsetDesc)
            } else {
                "${getString(R.string.alarm_disabled_label)} ($offsetDesc)"
            }

            switchAlarm.setOnCheckedChangeListener(null)
            switchAlarm.isChecked = config.enabled
            switchAlarm.contentDescription = getString(R.string.prayer_switch_cd, prayer.arabicName)
            switchAlarm.setOnCheckedChangeListener { _, isChecked ->
                prefs.setPrayerEnabled(prayer, isChecked)
                if (isChecked) {
                    AlarmScheduler.schedulePrayerAlarm(this, prayer)
                } else {
                    AlarmScheduler.cancelPrayerAlarm(this, prayer)
                }
                renderPrayerCards()
                renderNextAlarmSummary()
            }

            btnEdit.contentDescription = "تعديل توقيت منبه صلاة ${prayer.arabicName}"
            btnEdit.setOnClickListener {
                showOffsetDialog(prayer)
            }

            binding.prayerCardsContainer.addView(cardView)
        }
    }

    private fun renderCustomAlarmsList() {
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
            val repeatText = item.repeatSummaryArabic()
            val statusText = if (item.enabled) "مفعل" else "متوقف"

            tvTitle.text = title
            tvTime.text = "الساعة $formattedTime — $statusText"
            tvMeta.text = "$repeatText • $modeText"

            switchItem.setOnCheckedChangeListener(null)
            switchItem.isChecked = item.enabled
            switchItem.contentDescription = "تفعيل أو إيقاف $title الساعة $formattedTime"
            switchItem.setOnCheckedChangeListener { _, isChecked ->
                val updated = item.copy(enabled = isChecked)
                prefs.saveCustomAlarm(updated)
                if (isChecked) {
                    AlarmScheduler.scheduleCustomAlarm(this, updated)
                } else {
                    AlarmScheduler.cancelCustomAlarm(this, updated.id)
                }
                renderCustomAlarmsList()
                renderNextAlarmSummary()
            }

            btnEdit.contentDescription = "تعديل منبه $title"
            btnEdit.setOnClickListener {
                showCustomAlarmEditorDialog(existing = item)
            }

            btnDelete.contentDescription = "حذف منبه $title"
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
            tvSelectedTime.text = "الساعة ${formatHourMinute(selectedHour, selectedMinute)}"
        }
        updateTimeDisplay()

        etLabel.setText(existing?.label.orEmpty())
        cbRequireMath.isChecked = existing?.requireMathChallenge ?: true

        val initialDays = existing?.repeatDays.orEmpty()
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
                val item = CustomAlarmItem(
                    id = id,
                    enabled = true,
                    hour = selectedHour,
                    minute = selectedMinute,
                    label = etLabel.text?.toString().orEmpty().trim(),
                    requireMathChallenge = cbRequireMath.isChecked,
                    repeatDays = chosenDays
                )
                prefs.saveCustomAlarm(item)
                AlarmScheduler.scheduleCustomAlarm(this, item)
                renderCustomAlarmsList()
                renderNextAlarmSummary()
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun confirmDeleteCustomAlarm(item: CustomAlarmItem) {
        val title = item.displayTitle(getString(R.string.custom_alarm_title))
        MaterialAlertDialogBuilder(this)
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
    }

    private fun formatHourMinute(hour: Int, minute: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
        return timeFormat.format(cal.time)
    }

    private fun formatOffsetDescription(offsetMinutes: Int): String {
        return when {
            offsetMinutes < 0 -> getString(R.string.offset_before, -offsetMinutes)
            offsetMinutes > 0 -> getString(R.string.offset_after, offsetMinutes)
            else -> getString(R.string.offset_exact)
        }
    }

    private fun showOffsetDialog(prayer: PrayerType) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_prayer_offset, null)
        val rgMode = dialogView.findViewById<RadioGroup>(R.id.rgOffsetMode)
        val rbBefore = dialogView.findViewById<RadioButton>(R.id.rbBeforeAdhan)
        val rbAt = dialogView.findViewById<RadioButton>(R.id.rbAtAdhan)
        val rbAfter = dialogView.findViewById<RadioButton>(R.id.rbAfterAdhan)
        val tilMinutes = dialogView.findViewById<TextInputLayout>(R.id.tilOffsetMinutes)
        val etMinutes = dialogView.findViewById<EditText>(R.id.etOffsetMinutes)

        val currentOffset = prefs.getPrayerAlarmConfig(prayer).offsetMinutes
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
            if (checkedId == R.id.rbAtAdhan) {
                tilMinutes.visibility = View.GONE
            } else {
                tilMinutes.visibility = View.VISIBLE
                if (etMinutes.text.isNullOrBlank() || etMinutes.text.toString() == "0") {
                    etMinutes.setText("15")
                }
            }
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.dialog_offset_title, prayer.arabicName))
            .setView(dialogView)
            .setPositiveButton(R.string.btn_save) { _, _ ->
                val newOffset = when (rgMode.checkedRadioButtonId) {
                    R.id.rbAtAdhan -> 0
                    R.id.rbAfterAdhan -> (etMinutes.text?.toString()?.toIntOrNull() ?: 10).coerceIn(1, 120)
                    else -> -(etMinutes.text?.toString()?.toIntOrNull() ?: 15).coerceIn(1, 120)
                }
                prefs.setPrayerOffset(prayer, newOffset)
                prefs.setPrayerEnabled(prayer, true)
                AlarmScheduler.schedulePrayerAlarm(this, prayer)
                renderPrayerCards()
                renderNextAlarmSummary()
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }
}
