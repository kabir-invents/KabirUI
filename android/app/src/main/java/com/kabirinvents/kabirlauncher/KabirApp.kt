package com.kabirinvents.kabirlauncher

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate

class KabirApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instanceOrNull = this
        CrashReporter.install(this)
        // Apply before any Activity so resource configuration matches the saved language.
        AppCompatDelegate.setCompatVectorFromResourcesEnabled(true)
        KabirLanguages.applyStored(this)
    }

    companion object {
        @Volatile
        var instanceOrNull: KabirApp? = null
            private set
    }
}
