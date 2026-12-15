package com.omnihome.launcher

import android.app.Application
import com.omnihome.launcher.data.prefs.LauncherPreferencesRepository
import com.omnihome.launcher.data.repository.AppCatalogRepository
import com.omnihome.launcher.providers.SystemTelemetryProvider

class OmniHomeApp : Application() {
    lateinit var preferencesRepository: LauncherPreferencesRepository
        private set
    lateinit var appCatalogRepository: AppCatalogRepository
        private set
    lateinit var telemetryProvider: SystemTelemetryProvider
        private set

    override fun onCreate() {
        super.onCreate()
        com.omnihome.launcher.data.CrashLog.install(this)
        preferencesRepository = LauncherPreferencesRepository(this)
        appCatalogRepository = AppCatalogRepository(this)
        telemetryProvider = SystemTelemetryProvider(this)
    }
}
