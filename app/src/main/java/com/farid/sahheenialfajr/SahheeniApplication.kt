package com.farid.sahheenialfajr

import android.app.Application
import com.farid.sahheenialfajr.data.AppCrashLogger

class SahheeniApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        try {
            AppCrashLogger.install(this)
        } catch (_: Throwable) {
        }
    }
}
