package com.farid.sahheenialfajr.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import java.util.Locale
import java.util.concurrent.Executors

data class ResolvedLocation(
    val latitude: Double,
    val longitude: Double,
    val cityName: String,
    val countryCode: String
)

object LocationHelper {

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
            locationManager.isProviderEnabled(LocationManager.FUSED_PROVIDER) &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> LocationManager.FUSED_PROVIDER
            locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ->
                LocationManager.NETWORK_PROVIDER
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ->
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
            var completed = false

            val timeoutRunnable = Runnable {
                if (!completed) {
                    completed = true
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
                    if (!completed) {
                        completed = true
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
                if (!completed) {
                    completed = true
                    timeoutHandler.removeCallbacks(timeoutRunnable)
                    if (fallbackLastKnown != null) {
                        resolveAddressAsync(appContext, fallbackLastKnown, onResult)
                    } else {
                        onResult(null)
                    }
                }
            }
        } else {
            @Suppress("DEPRECATION")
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
        var completed = false
        val handler = Handler(Looper.getMainLooper())
        lateinit var listener: LocationListener

        val timeoutRunnable = Runnable {
            if (!completed) {
                completed = true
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
                if (!completed) {
                    completed = true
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
            if (!completed) {
                completed = true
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
        Executors.newSingleThreadExecutor().execute {
            var city = String.format(Locale.US, "%.2f, %.2f", location.latitude, location.longitude)
            var countryCode = ""
            try {
                if (Geocoder.isPresent()) {
                    val geocoder = Geocoder(context, Locale("ar"))
                    @Suppress("DEPRECATION")
                    val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)
                    val address = addresses?.firstOrNull()
                    if (address != null) {
                        val locality = address.locality ?: address.subAdminArea ?: address.adminArea
                        val country = address.countryName
                        city = when {
                            !locality.isNullOrBlank() && !country.isNullOrBlank() -> "$locality، $country"
                            !locality.isNullOrBlank() -> locality
                            !country.isNullOrBlank() -> country
                            else -> city
                        }
                        countryCode = address.countryCode.orEmpty()
                    }
                }
            } catch (_: Exception) {
                // Keep coordinate fallback when offline
            }
            val resolved = ResolvedLocation(
                latitude = location.latitude,
                longitude = location.longitude,
                cityName = city,
                countryCode = countryCode
            )
            mainHandler.post { onResult(resolved) }
        }
    }
}
