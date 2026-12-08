package com.pulse.di

import androidx.room.Room
import com.pulse.data.database.PulseDatabase
import com.pulse.data.network.PulseApiClient
import com.pulse.data.preferences.PulsePreferences
import com.pulse.data.sync.PulseRepository
import com.pulse.feature.analytics.AnalyticsViewModel
import com.pulse.feature.errors.ErrorsViewModel
import com.pulse.feature.plan.PlanViewModel
import com.pulse.feature.settings.SettingsViewModel
import com.pulse.feature.today.TodayViewModel
import com.pulse.system.DistractionTracker
import com.pulse.system.ErrorAttachmentStore
import com.pulse.widget.PulseWidgetUpdater
import io.ktor.client.engine.okhttp.OkHttp
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single {
        Room.databaseBuilder(androidContext(), PulseDatabase::class.java, "pulse.db")
            .fallbackToDestructiveMigration(dropAllTables = false)
            .build()
    }
    single { get<PulseDatabase>().planDao() }
    single { get<PulseDatabase>().userDao() }
    single { PulsePreferences(androidContext()) }
    single { PulseApiClient(OkHttp.create()) }
    single { DistractionTracker(androidContext()) }
    single { ErrorAttachmentStore(androidContext()) }
    single {
        PulseRepository(
            context = androidContext(),
            planDao = get(),
            userDao = get(),
            prefs = get(),
            api = get(),
            onWidgetRefresh = { ctx -> PulseWidgetUpdater.updateAll(ctx) },
        )
    }

    viewModel { TodayViewModel(androidContext(), get()) }
    viewModel { PlanViewModel(get()) }
    viewModel { ErrorsViewModel(get(), get()) }
    viewModel { AnalyticsViewModel(get(), get()) }
    viewModel { SettingsViewModel(androidContext(), get(), get()) }
}
