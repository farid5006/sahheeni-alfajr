package com.farid.sahheenialfajr.ui

import android.content.Context
import com.farid.sahheenialfajr.R
import com.farid.sahheenialfajr.alarm.AlarmScheduler
import com.farid.sahheenialfajr.data.AppPreferences
import com.farid.sahheenialfajr.model.CityPreset
import com.google.android.material.dialog.MaterialAlertDialogBuilder

object CityPickerDialog {

    fun show(context: Context, prefs: AppPreferences, onCitySelected: (CityPreset) -> Unit) {
        val presets = CityPreset.PRESETS
        val names = presets.map { it.nameAr }.toTypedArray()
        val currentIndex = presets.indexOfFirst { it.nameAr == prefs.cityName }.coerceAtLeast(0)

        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.choose_city_manual)
            .setSingleChoiceItems(names, currentIndex) { dialog, which ->
                val chosen = presets[which]
                prefs.saveLocation(
                    city = chosen.nameAr,
                    country = chosen.countryCode,
                    lat = chosen.latitude,
                    lon = chosen.longitude,
                    autoSelectMethod = true
                )
                AlarmScheduler.scheduleAllEnabled(context)
                dialog.dismiss()
                onCitySelected(chosen)
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }
}
