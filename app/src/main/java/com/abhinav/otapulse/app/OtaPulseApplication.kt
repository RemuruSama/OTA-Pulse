package com.abhinav.otapulse.app

import android.app.Application
import android.content.pm.PackageManager
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.abhinav.otapulse.core.worker.SoftwareUpdateScheduler
import com.google.android.material.color.DynamicColors
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class OtaPulseApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var appSettingsPreferences: com.abhinav.otapulse.core.preferences.AppSettingsPreferences

    companion object {
        @Volatile
        var instance: OtaPulseApplication? = null
            private set

        val isGmsAvailable: Boolean by lazy {
            try {
                val app = instance
                if (app != null) {
                    app.packageManager.getPackageInfo("com.google.android.gms", 0)
                    true
                } else {
                    false
                }
            } catch (_: PackageManager.NameNotFoundException) {
                false
            } catch (_: Exception) {
                false
            }
        }
    }

    override val workManagerConfiguration: Configuration by lazy {
        Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        DynamicColors.applyToActivitiesIfAvailable(this)
        SoftwareUpdateScheduler.enqueuePeriodicCheck(this, appSettingsPreferences.getAppSettings())
    }
}

