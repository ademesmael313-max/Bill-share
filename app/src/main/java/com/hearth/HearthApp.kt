package com.hearth

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class HearthApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // Reminder work is opt-in and is scheduled from Settings only.
    }
}
