package com.farid.sahheenialfajr.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

data class ResolvedLocation(
    val latitude: Double,
    val longitude: Double,
    val cityName: String,
    val countryCode: String
)

object LocationHelper {

    private val geocodeExecutor = Executors.newSingleThreadExecutor()

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun isProviderEnabledSafe(lm: LocationManager, provider: String): Boolean {
        return try {
            lm.isProviderEnabled(provider)
        } catch (_: Exception) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun fetchCurrentLocation(
        context: Context,
        onResult: (ResolvedLocation?) -> Unit
    ) {
        if (!hasLocationPermission(context)) {
            onResult(null)
            return
        }

        val appContext = context.applicationContext
        val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (locationManager == null) {
            onResult(null)
            return
        }

        val provider = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                isProviderEnabledSafe(locationManager, LocationManager.FUSED_PROVIDER) ->
                LocationManager.FUSED_PROVIDER
            isProviderEnabledSafe(locationManager, LocationManager.NETWORK_PROVIDER) ->
                LocationManager.NETWORK_PROVIDER
            isProviderEnabledSafe(locationManager, LocationManager.GPS_PROVIDER) ->
                LocationManager.GPS_PROVIDER
            else -> null
        }

        val fallbackLastKnown = getBestLastKnownLocation(locationManager)

        if (provider == null) {
            if (fallbackLastKnown != null) {
                resolveAddressAsync(appContext, fallbackLastKnown, onResult)
            } else {
                onResult(null)
            }
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val cancellationSignal = CancellationSignal()
            val timeoutHandler = Handler(Looper.getMainLooper())
            val completed = AtomicBoolean(false)

            val timeoutRunnable = Runnable {
                if (completed.compareAndSet(false, true)) {
                    cancellationSignal.cancel()
                    if (fallbackLastKnown != null) {
                        resolveAddressAsync(appContext, fallbackLastKnown, onResult)
                    } else {
                        onResult(null)
                    }
                }
            }
            timeoutHandler.postDelayed(timeoutRunnable, 10_000L)

            try {
                locationManager.getCurrentLocation(
                    provider,
                    cancellationSignal,
                    ContextCompat.getMainExecutor(appContext)
                ) { location ->
                    if (completed.compareAndSet(false, true)) {
                        timeoutHandler.removeCallbacks(timeoutRunnable)
                        val chosen = location ?: fallbackLastKnown
                        if (chosen != null) {
                            resolveAddressAsync(appContext, chosen, onResult)
                        } else {
                            onResult(null)
                        }
                    }
                }
            } catch (_: Exception) {
                if (completed.compareAndSet(false, true)) {
                    timeoutHandler.removeCallbacks(timeoutRunnable)
                    if (fallbackLastKnown != null) {
                        resolveAddressAsync(appContext, fallbackLastKnown, onResult)
                    } else {
                        onResult(null)
                    }
                }
            }
        } else {
            requestSingleLegacyLocation(appContext, locationManager, provider, fallbackLastKnown, onResult)
        }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun requestSingleLegacyLocation(
        context: Context,
        locationManager: LocationManager,
        provider: String,
        fallbackLastKnown: Location?,
        onResult: (ResolvedLocation?) -> Unit
    ) {
        val completed = AtomicBoolean(false)
        val handler = Handler(Looper.getMainLooper())
        lateinit var listener: LocationListener

        val timeoutRunnable = Runnable {
            if (completed.compareAndSet(false, true)) {
                try {
                    locationManager.removeUpdates(listener)
                } catch (_: Exception) {
                }
                if (fallbackLastKnown != null) {
                    resolveAddressAsync(context, fallbackLastKnown, onResult)
                } else {
                    onResult(null)
                }
            }
        }

        listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (completed.compareAndSet(false, true)) {
                    handler.removeCallbacks(timeoutRunnable)
                    try {
                        locationManager.removeUpdates(this)
                    } catch (_: Exception) {
                    }
                    resolveAddressAsync(context, location, onResult)
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
        }

        handler.postDelayed(timeoutRunnable, 10_000L)
        try {
            locationManager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
        } catch (_: Exception) {
            if (completed.compareAndSet(false, true)) {
                handler.removeCallbacks(timeoutRunnable)
                if (fallbackLastKnown != null) {
                    resolveAddressAsync(context, fallbackLastKnown, onResult)
                } else {
                    onResult(null)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun getBestLastKnownLocation(locationManager: LocationManager): Location? {
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var best: Location? = null
        for (p in providers) {
            val loc = try {
                locationManager.getLastKnownLocation(p)
            } catch (_: Exception) {
                null
            }
            if (loc != null && (best == null || loc.time > best.time)) {
                best = loc
            }
        }
        return best
    }

    private fun resolveAddressAsync(
        context: Context,
        location: Location,
        onResult: (ResolvedLocation?) -> Unit
    ) {
        val mainHandler = Handler(Looper.getMainLooper())
        val fallbackCity = String.format(Locale.US, "%.2f, %.2f", location.latitude, location.longitude)
        val appLocale = AppCompatDelegate.getApplicationLocales()[0] ?: Locale.getDefault()

        if (!Geocoder.isPresent()) {
            mainHandler.post {
                onResult(ResolvedLocation(location.latitude, location.longitude, fallbackCity, ""))
            }
            return
        }

        val geocoder = Geocoder(context, appLocale)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val done = AtomicBoolean(false)
            val timeout = Runnable {
                if (done.compareAndSet(false, true)) {
                    onResult(ResolvedLocation(location.latitude, location.longitude, fallbackCity, ""))
                }
            }
            mainHandler.postDelayed(timeout, 5_000L)
            try {
                geocoder.getFromLocation(
                    location.latitude,
                    location.longitude,
                    1,
                    object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            if (done.compareAndSet(false, true)) {
                                mainHandler.removeCallbacks(timeout)
                                val resolved = buildResolved(location, addresses.firstOrNull(), fallbackCity, appLocale)
                                mainHandler.post { onResult(resolved) }
                            }
                        }

                        override fun onError(errorMessage: String?) {
                            if (done.compareAndSet(false, true)) {
                                mainHandler.removeCallbacks(timeout)
                                val resolved = ResolvedLocation(location.latitude, location.longitude, fallbackCity, "")
                                mainHandler.post { onResult(resolved) }
                            }
                        }
                    }
                )
            } catch (_: Exception) {
                if (done.compareAndSet(false, true)) {
                    mainHandler.removeCallbacks(timeout)
                    mainHandler.post {
                        onResult(ResolvedLocation(location.latitude, location.longitude, fallbackCity, ""))
                    }
                }
            }
        } else {
            geocodeExecutor.execute {
                val address = try {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(location.latitude, location.longitude, 1)?.firstOrNull()
                } catch (_: Exception) {
                    null
                }
                val resolved = buildResolved(location, address, fallbackCity, appLocale)
                mainHandler.post { onResult(resolved) }
            }
        }
    }

    private fun buildResolved(
        location: Location,
        address: Address?,
        fallbackCity: String,
        locale: Locale
    ): ResolvedLocation {
        if (address == null) {
            return ResolvedLocation(location.latitude, location.longitude, fallbackCity, "")
        }
        val locality = address.locality ?: address.subAdminArea ?: address.adminArea
        val country = address.countryName
        val separator = if (locale.language.equals("ar", ignoreCase = true)) "، " else ", "
        val city = when {
            !locality.isNullOrBlank() && !country.isNullOrBlank() -> "$locality$separator$country"
            !locality.isNullOrBlank() -> locality
            !country.isNullOrBlank() -> country
            else -> fallbackCity
        }
        return ResolvedLocation(
            latitude = location.latitude,
            longitude = location.longitude,
            cityName = city,
            countryCode = address.countryCode.orEmpty()
        )
    }
}
