package com.farid.sahheenialfajr.data

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.ConfigurationCompat
import java.util.Locale

object LocaleHelper {

    fun effectiveLocale(context: Context): Locale {
        val appLocale = AppCompatDelegate.getApplicationLocales()[0]
        if (appLocale != null) return appLocale
        return ConfigurationCompat.getLocales(context.resources.configuration)[0]
            ?: Locale.getDefault()
    }

    fun isArabic(context: Context): Boolean =
        effectiveLocale(context).language.equals("ar", ignoreCase = true)
}
