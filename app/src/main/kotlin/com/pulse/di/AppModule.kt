package com.pulse.di

import com.pulse.data.ai.AiKeyStore
import com.pulse.data.ai.AiProposalExecutor
import com.pulse.data.ai.ByokAiClient
import com.pulse.data.ai.PulseAiContextBuilder
import com.pulse.data.backup.BackupManager
import com.pulse.data.calendar.AndroidCalendarContractRepository
import com.pulse.data.calendar.DeviceCalendarRepository
import com.pulse.data.database.PulseDatabaseHolder
import com.pulse.data.network.PulseApiClient
import com.pulse.data.preferences.PulsePreferences
import com.pulse.data.sync.PulseRepository
import com.pulse.data.update.AppUpdateChecker
import com.pulse.feature.ai.AiAssistantViewModel
import com.pulse.feature.analytics.AnalyticsViewModel
import com.pulse.feature.calendar.CalendarViewModel
import com.pulse.feature.errors.ErrorsViewModel
import com.pulse.feature.plan.PlanViewModel
import com.pulse.feature.settings.SettingsViewModel
import com.pulse.feature.today.TodayViewModel
import com.pulse.system.DistractionTracker
import com.pulse.system.ErrorAttachmentStore
import com.pulse.system.PulseAudioEngine
import com.pulse.widget.PulseWidgetUpdater
import io.ktor.client.engine.okhttp.OkHttp
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single { PulsePreferences(androidContext()) }
    single { PulseDatabaseHolder(androidContext(), get()) }
    single { BackupManager(get(), androidContext(), get()) }
    single { PulseApiClient(OkHttp.create()) }
    single { DistractionTracker(androidContext()) }
    single { ErrorAttachmentStore(androidContext()) }
    single { PulseAudioEngine(androidContext()) }
    single<DeviceCalendarRepository> { AndroidCalendarContractRepository(androidContext()) }
    single { AiKeyStore(androidContext()) }
    single { ByokAiClient(OkHttp.create()) }
    single { PulseAiContextBuilder(get()) }
    single { AiProposalExecutor(get()) }
    single { AppUpdateChecker(androidContext()) }
    single {
        PulseRepository(
            context = androidContext(),
            dbHolder = get(),
            prefs = get(),
            planSeeder = get(),
            cloudSync = get(),
            externalScoreTracker = get(),
            onWidgetRefresh = { ctx -> PulseWidgetUpdater.updateAll(ctx) },
        )
    }

    viewModel { TodayViewModel(androidContext(), get(), get(), get(), get(), get(), get()) }
    viewModel { PlanViewModel(get(), get(), get(), get()) }
    viewModel { ErrorsViewModel(get(), get()) }
    viewModel { AnalyticsViewModel(get(), get(), get(), get(), get()) }
    viewModel { SettingsViewModel(androidContext(), get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { AiAssistantViewModel(get(), get(), get(), get()) }
    viewModel { CalendarViewModel(get(), get(), get()) }
}
