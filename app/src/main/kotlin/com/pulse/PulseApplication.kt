package com.pulse

import android.app.Application
import com.pulse.di.appModule
import com.pulse.di.editionModule
import com.pulse.system.ReminderWorker
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.koin.workManagerFactory
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin

class PulseApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (GlobalContext.getOrNull() == null) {
            startKoin {
                androidContext(this@PulseApplication)
                workManagerFactory()
                modules(appModule, editionModule)
            }
        }
        ReminderWorker.schedule(this)
    }
}
