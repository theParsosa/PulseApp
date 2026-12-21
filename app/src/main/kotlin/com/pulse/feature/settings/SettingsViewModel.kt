package com.pulse.feature.settings

import com.pulse.domain.text.bidiIsolate
import android.content.Context
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.pulse.core.edition.EditionConfig
import com.pulse.core.mvi.BaseViewModel
import com.pulse.data.ai.AiKeyStore
import com.pulse.data.ai.AiProviderConfig
import com.pulse.data.ai.ByokAiClient
import com.pulse.data.backup.BackupManager
import com.pulse.data.backup.BackupStats
import com.pulse.data.backup.RestoreMode
import com.pulse.data.calendar.DeviceCalendarRepository
import com.pulse.data.preferences.PulsePreferences
import com.pulse.data.preferences.PulseSettings
import com.pulse.data.sync.PulseRepository
import com.pulse.data.update.AppUpdateChecker
import com.pulse.data.update.AvailableAppUpdate
import com.pulse.domain.date.OccasionCategory
import com.pulse.domain.model.AppError
import com.pulse.domain.model.DeviceCalendarInfo
import com.pulse.domain.text.toPersianDigits
import com.pulse.system.PulseAudioEngine
import com.pulse.system.StudyReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

data class SettingsUiState(
    val settings: PulseSettings = PulseSettings(),
    val planVersion: Int = 1,
    val planChecksum: String = "",
    val isLoggedIn: Boolean = false,
    val enablePrivateSync: Boolean = false,
    val isPersonalEdition: Boolean = false,
    val hasCalendarReadPermission: Boolean = false,
    val deviceCalendars: List<DeviceCalendarInfo> = emptyList(),
    val aiConfig: AiProviderConfig = AiProviderConfig(),
    val hasAiKey: Boolean = false,
    val isTestingAi: Boolean = false,
    val isCheckingUpdate: Boolean = false,
    val availableUpdate: AvailableAppUpdate? = null,
    val isDownloadingUpdate: Boolean = false,
    val downloadProgress: Float = 0f,
    val updateStatusText: String? = null,
    val pendingBackupPreview: Pair<Uri, BackupStats>? = null,
)

sealed interface SettingsIntent {
    data class Login(val url: String, val password: String) : SettingsIntent
    data object SyncNow : SettingsIntent
    data class ImportPlanUri(val uri: Uri) : SettingsIntent
    data class ExportBackupUri(val uri: Uri) : SettingsIntent
    data class ImportBackupUri(val uri: Uri) : SettingsIntent
    data object ConfirmBackupRestore : SettingsIntent
    data object DismissBackupPreview : SettingsIntent
    data class SetDemoMode(val enabled: Boolean) : SettingsIntent
    data class SetReviewBoxEnabled(val enabled: Boolean) : SettingsIntent
    data class SetFabOnRight(val onRight: Boolean) : SettingsIntent
    data class SetDailyStudyGoal(val minutes: Int) : SettingsIntent
    data object RefreshCalendars : SettingsIntent
    data class ToggleCalendarSync(val enabled: Boolean) : SettingsIntent
    data class ToggleSelectedCalendarId(val calendarId: Long) : SettingsIntent
    data class ToggleOccasionCategory(val category: OccasionCategory) : SettingsIntent
    data class SaveAiConfig(val config: AiProviderConfig, val rawKey: String?) : SettingsIntent
    data class TestAiConnection(val config: AiProviderConfig, val rawKey: String?) : SettingsIntent
    data object ClearAiKey : SettingsIntent
    data class SetCalmMotion(val enabled: Boolean) : SettingsIntent
    data class SetOledBlack(val enabled: Boolean) : SettingsIntent
    data class SetDynamicColor(val enabled: Boolean) : SettingsIntent
    data class SetDarkMode(val mode: String) : SettingsIntent
    data class SetAccentPreset(val preset: String) : SettingsIntent
    data class SetSoundEffectsEnabled(val enabled: Boolean) : SettingsIntent
    data class SetFinishBellStyle(val style: String) : SettingsIntent
    data class SetReminderEnabled(val enabled: Boolean) : SettingsIntent
    data class SetReminderTime(val hour: Int, val minute: Int) : SettingsIntent
    data object CheckForUpdate : SettingsIntent
    data object CheckForUpdateSilent : SettingsIntent
    data object DownloadAndInstallUpdate : SettingsIntent
    data object DismissAvailableUpdate : SettingsIntent
}

sealed interface SettingsEffect {
    data class ShowMessage(val text: String) : SettingsEffect
    data class ShowError(val error: AppError) : SettingsEffect
}

class SettingsViewModel(
    private val context: Context,
    private val repository: PulseRepository,
    private val prefs: PulsePreferences,
    private val audio: PulseAudioEngine? = null,
    private val editionConfig: EditionConfig = EditionConfig(
        isPersonal = false,
        enablePrivateSync = false,
        enableMedofast = false,
        seedPersonalPlan = false,
        defaultWorkerUrl = "",
    ),
    private val backupManager: BackupManager? = null,
    private val calendarRepository: DeviceCalendarRepository? = null,
    private val aiKeyStore: AiKeyStore? = null,
    private val byokAiClient: ByokAiClient? = null,
    private val updateChecker: AppUpdateChecker? = null,
) : BaseViewModel<SettingsUiState, SettingsIntent, SettingsEffect>(
    SettingsUiState(
        enablePrivateSync = editionConfig.enablePrivateSync,
        isPersonalEdition = editionConfig.isPersonal,
        hasCalendarReadPermission = calendarRepository?.hasReadPermission() == true,
    ),
) {
    private val calendarsFlow = MutableStateFlow<List<DeviceCalendarInfo>>(emptyList())
    private val isTestingAiFlow = MutableStateFlow(false)
    private val updateStateFlow = MutableStateFlow(UpdateUiSlice())

    init {
        launchGuarded {
            if (calendarRepository?.hasReadPermission() == true) {
                calendarsFlow.value = calendarRepository.listDeviceCalendars()
            }
        }
        val aiFlow = if (aiKeyStore != null) {
            combine(aiKeyStore.providerConfig, aiKeyStore.hasApiKey(), isTestingAiFlow) { cfg, hasKey, testing ->
                Triple(cfg, hasKey, testing)
            }
        } else {
            kotlinx.coroutines.flow.flowOf(Triple(AiProviderConfig(), false, false))
        }
        combine(prefs.settings, repository.activePlan, calendarsFlow, aiFlow, updateStateFlow) { s, plan, cals, ai, upd ->
            SettingsUiState(
                settings = s,
                planVersion = plan?.version ?: 1,
                planChecksum = "",
                isLoggedIn = s.sessionCookie.isNotBlank(),
                enablePrivateSync = editionConfig.enablePrivateSync,
                isPersonalEdition = editionConfig.isPersonal,
                hasCalendarReadPermission = calendarRepository?.hasReadPermission() == true,
                deviceCalendars = cals,
                aiConfig = ai.first,
                hasAiKey = ai.second,
                isTestingAi = ai.third,
                isCheckingUpdate = upd.checking,
                availableUpdate = upd.available,
                isDownloadingUpdate = upd.downloading,
                downloadProgress = upd.progress,
                updateStatusText = upd.statusText,
            )
        }.onEach { updateState { it } }.launchIn(viewModelScope)
    }

    override fun onIntent(intent: SettingsIntent) {
        when (intent) {
            is SettingsIntent.Login -> launchGuarded(
                onError = { launchGuarded { emitEffect(SettingsEffect.ShowError(it)) } }
            ) {
                val ok = repository.login(intent.url, intent.password)
                if (ok) {
                    repository.syncNow()
                    emitEffect(SettingsEffect.ShowMessage("اتصال با سرور برقرار شد"))
                } else {
                    emitEffect(SettingsEffect.ShowMessage("رمز عبور یا آدرس نادرست است"))
                }
            }
            SettingsIntent.SyncNow -> launchGuarded(
                onError = { launchGuarded { emitEffect(SettingsEffect.ShowError(it)) } }
            ) {
                repository.syncNow()
                emitEffect(SettingsEffect.ShowMessage("همگام‌سازی کامل شد"))
            }
            is SettingsIntent.ImportPlanUri -> launchGuarded {
                val text = context.contentResolver.openInputStream(intent.uri)
                    ?.bufferedReader()?.use { it.readText() }
                    ?: return@launchGuarded
                val manifest = repository.importPlanJson(text)
                emitEffect(SettingsEffect.ShowMessage("برنامه جدید با کد ${manifest.checksum.bidiIsolate()} بارگذاری شد"))
            }
            is SettingsIntent.ExportBackupUri -> launchGuarded {
                val bm = backupManager ?: return@launchGuarded
                val res = context.contentResolver.openOutputStream(intent.uri)?.use { out ->
                    bm.exportJson(out)
                }
                if (res?.isSuccess == true) {
                    emitEffect(SettingsEffect.ShowMessage("نسخه پشتیبان ذخیره شد"))
                } else {
                    emitEffect(SettingsEffect.ShowMessage("ذخیره نسخه پشتیبان انجام نشد. دوباره امتحان کن"))
                }
            }
            is SettingsIntent.ImportBackupUri -> launchGuarded {
                val bm = backupManager ?: return@launchGuarded
                val preview = context.contentResolver.openInputStream(intent.uri)?.use { input ->
                    bm.previewJson(input)
                }
                val stats = preview?.getOrNull()
                if (stats != null) {
                    updateState { copy(pendingBackupPreview = intent.uri to stats) }
                } else {
                    val errMsg = preview?.exceptionOrNull()?.message
                    emitEffect(SettingsEffect.ShowMessage(errMsg ?: "فایل پشتیبان معتبر نیست"))
                }
            }
            SettingsIntent.DismissBackupPreview -> updateState { copy(pendingBackupPreview = null) }
            SettingsIntent.ConfirmBackupRestore -> launchGuarded {
                val bm = backupManager ?: return@launchGuarded
                val (uri, _) = state.value.pendingBackupPreview ?: return@launchGuarded
                updateState { copy(pendingBackupPreview = null) }
                val res = context.contentResolver.openInputStream(uri)?.use { input ->
                    bm.importJson(input, RestoreMode.MERGE_LWW)
                }
                val stats = res?.getOrNull()
                if (stats != null) {
                    emitEffect(SettingsEffect.ShowMessage("${stats.itemsCount.toPersianDigits()} وظیفه از نسخه پشتیبان بازیابی شد"))
                } else {
                    emitEffect(SettingsEffect.ShowMessage("بازیابی نسخه پشتیبان انجام نشد. دوباره امتحان کن"))
                }
            }
            is SettingsIntent.SetDemoMode -> launchGuarded {
                repository.setDemoMode(intent.enabled)
                emitEffect(
                    SettingsEffect.ShowMessage(
                        if (intent.enabled) "حالت دمو فعال شد" else "حالت دمو خاموش شد",
                    ),
                )
            }
            is SettingsIntent.SetReviewBoxEnabled -> launchGuarded {
                prefs.setReviewBoxEnabled(intent.enabled)
            }
            is SettingsIntent.SetFabOnRight -> launchGuarded {
                prefs.setFabOnRight(intent.onRight)
            }
            is SettingsIntent.SetDailyStudyGoal -> launchGuarded {
                emitEffect(SettingsEffect.ShowMessage("هدف روزانه به‌روزرسانی شد"))
            }
            SettingsIntent.RefreshCalendars -> launchGuarded {
                val calRepo = calendarRepository ?: return@launchGuarded
                if (calRepo.hasReadPermission()) {
                    calendarsFlow.value = calRepo.listDeviceCalendars()
                }
            }
            is SettingsIntent.ToggleCalendarSync -> launchGuarded {
                prefs.setCalendarSyncEnabled(intent.enabled)
                if (intent.enabled && calendarRepository?.hasReadPermission() == true) {
                    val cals = calendarRepository.listDeviceCalendars()
                    calendarsFlow.value = cals
                    if (prefs.settings.first().selectedCalendarIds.isEmpty() && cals.isNotEmpty()) {
                        prefs.setSelectedCalendarIds(cals.map { it.id }.toSet())
                    }
                }
            }
            is SettingsIntent.ToggleSelectedCalendarId -> launchGuarded {
                val current = prefs.settings.first().selectedCalendarIds
                val next = if (intent.calendarId in current) current - intent.calendarId else current + intent.calendarId
                prefs.setSelectedCalendarIds(next)
            }
            is SettingsIntent.ToggleOccasionCategory -> launchGuarded {
                val cur = prefs.settings.first().enabledOccasionCategories
                val id = intent.category.name
                val next = if (id in cur) cur - id else cur + id
                prefs.setEnabledOccasionCategories(next)
            }
            is SettingsIntent.SaveAiConfig -> launchGuarded {
                aiKeyStore?.saveProviderConfig(intent.config)
                if (!intent.rawKey.isNullOrBlank()) {
                    aiKeyStore?.saveApiKey(intent.rawKey)
                }
                emitEffect(SettingsEffect.ShowMessage("تنظیمات هوش مصنوعی ذخیره شد"))
            }
            is SettingsIntent.TestAiConnection -> launchGuarded {
                val client = byokAiClient ?: return@launchGuarded
                val key = intent.rawKey?.takeIf { it.isNotBlank() } ?: aiKeyStore?.readApiKey()
                if (key.isNullOrBlank()) {
                    emitEffect(SettingsEffect.ShowMessage("اول کلید API را وارد کن"))
                    return@launchGuarded
                }
                isTestingAiFlow.value = true
                client.testConnection(intent.config, key)
                    .onSuccess { msg -> emitEffect(SettingsEffect.ShowMessage(msg)) }
                    .onFailure { err -> emitEffect(SettingsEffect.ShowMessage(err.message ?: "خطا در تست اتصال")) }
                isTestingAiFlow.value = false
            }
            SettingsIntent.ClearAiKey -> launchGuarded {
                aiKeyStore?.clearApiKey()
                emitEffect(SettingsEffect.ShowMessage("کلید API حذف شد"))
            }
            is SettingsIntent.SetCalmMotion -> launchGuarded { prefs.setCalmMotion(intent.enabled) }
            is SettingsIntent.SetOledBlack -> launchGuarded { prefs.setOledBlack(intent.enabled) }
            is SettingsIntent.SetDynamicColor -> launchGuarded { prefs.setDynamicColor(intent.enabled) }
            is SettingsIntent.SetDarkMode -> launchGuarded { prefs.setDarkMode(intent.mode) }
            is SettingsIntent.SetAccentPreset -> launchGuarded { prefs.setAccentPreset(intent.preset) }
            is SettingsIntent.SetSoundEffectsEnabled -> launchGuarded { prefs.setSoundEffectsEnabled(intent.enabled) }
            is SettingsIntent.SetFinishBellStyle -> launchGuarded {
                prefs.setFinishBellStyle(intent.style)
                audio?.playFocusFinish(intent.style)
            }
            is SettingsIntent.SetReminderEnabled -> launchGuarded {
                prefs.setReminderEnabled(intent.enabled)
                val s = prefs.settings.first()
                StudyReminderScheduler.sync(context, intent.enabled, s.reminderHour, s.reminderMinute)
            }
            is SettingsIntent.SetReminderTime -> launchGuarded {
                prefs.setReminderTime(intent.hour, intent.minute)
                val s = prefs.settings.first()
                StudyReminderScheduler.sync(context, s.reminderEnabled, intent.hour, intent.minute)
            }
            SettingsIntent.CheckForUpdate -> runUpdateCheck(silent = false)
            SettingsIntent.CheckForUpdateSilent -> runUpdateCheck(silent = true)
            SettingsIntent.DownloadAndInstallUpdate -> launchGuarded {
                val checker = updateChecker ?: return@launchGuarded
                val upd = updateStateFlow.value.available ?: return@launchGuarded
                if (!checker.canRequestPackageInstalls()) {
                    emitEffect(SettingsEffect.ShowMessage("اجازه‌ی نصب از این منبع را فعال کن و دوباره امتحان کن"))
                    checker.openInstallPermissionSettings()
                    return@launchGuarded
                }
                updateStateFlow.value = updateStateFlow.value.copy(
                    downloading = true,
                    progress = 0f,
                    statusText = "در حال دانلود نسخه ${upd.versionTag.bidiIsolate()}...",
                )
                checker.downloadApk(upd.apkDownloadUrl) { p ->
                    updateStateFlow.value = updateStateFlow.value.copy(progress = p)
                }.onSuccess { apkFile ->
                    updateStateFlow.value = updateStateFlow.value.copy(
                        downloading = false,
                        progress = 1f,
                        statusText = "فایل آماده نصب است",
                    )
                    checker.launchApkInstaller(apkFile)
                }.onFailure { err ->
                    val msg = err.message ?: "خطا در دانلود به‌روزرسانی"
                    updateStateFlow.value = updateStateFlow.value.copy(
                        downloading = false,
                        statusText = msg,
                    )
                    emitEffect(SettingsEffect.ShowMessage(msg))
                }
            }
            SettingsIntent.DismissAvailableUpdate -> {
                updateStateFlow.value = updateStateFlow.value.copy(available = null)
            }
        }
    }

    private fun runUpdateCheck(silent: Boolean) = launchGuarded {
        val checker = updateChecker ?: return@launchGuarded
        if (updateStateFlow.value.checking) return@launchGuarded
        updateStateFlow.value = updateStateFlow.value.copy(
            checking = true,
            statusText = if (silent) null else "در حال بررسی نسخه جدید...",
        )
        checker.checkForUpdate()
            .onSuccess { found ->
                updateStateFlow.value = updateStateFlow.value.copy(
                    checking = false,
                    available = found,
                    statusText = if (found != null) {
                        "نسخه جدید ${found.versionTag.bidiIsolate()} در دسترس است"
                    } else if (!silent) {
                        "آخرین نسخه نصب است"
                    } else {
                        null
                    },
                )
                if (!silent && found == null) {
                    emitEffect(SettingsEffect.ShowMessage("برنامه به‌روز است"))
                }
            }
            .onFailure { err ->
                updateStateFlow.value = updateStateFlow.value.copy(
                    checking = false,
                    statusText = if (silent) null else (err.message ?: "خطا در ارتباط با گیت‌هاب"),
                )
                if (!silent) {
                    emitEffect(SettingsEffect.ShowMessage(err.message ?: "خطا در بررسی نسخه جدید"))
                }
            }
    }

    private data class UpdateUiSlice(
        val checking: Boolean = false,
        val available: AvailableAppUpdate? = null,
        val downloading: Boolean = false,
        val progress: Float = 0f,
        val statusText: String? = null,
    )
}
