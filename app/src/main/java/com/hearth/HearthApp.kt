package com.hearth

import android.app.Application
import com.hearth.worker.ReminderWorker
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class HearthApp : Application() {

    override fun onCreate() {
        super.onCreate()
        ReminderWorker.schedule(this)
    }
}
