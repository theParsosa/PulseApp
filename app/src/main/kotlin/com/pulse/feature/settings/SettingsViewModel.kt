package com.pulse.feature.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.pulse.core.mvi.BaseViewModel
import com.pulse.data.preferences.PulsePreferences
import com.pulse.data.preferences.PulseSettings
import com.pulse.data.sync.PulseRepository
import com.pulse.domain.model.AppError
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

data class SettingsUiState(
    val settings: PulseSettings = PulseSettings(),
    val planVersion: Int = 1,
    val planChecksum: String = "",
    val isLoggedIn: Boolean = false,
)

sealed interface SettingsIntent {
    data class Login(val url: String, val password: String) : SettingsIntent
    data object SyncNow : SettingsIntent
    data class ImportPlanUri(val uri: Uri) : SettingsIntent
    data class SetCalmMotion(val enabled: Boolean) : SettingsIntent
    data class SetOledBlack(val enabled: Boolean) : SettingsIntent
    data class SetDynamicColor(val enabled: Boolean) : SettingsIntent
    data class SetDarkMode(val mode: String) : SettingsIntent
}

sealed interface SettingsEffect {
    data class ShowMessage(val text: String) : SettingsEffect
    data class ShowError(val error: AppError) : SettingsEffect
}

class SettingsViewModel(
    private val context: Context,
    private val repository: PulseRepository,
    private val prefs: PulsePreferences,
) : BaseViewModel<SettingsUiState, SettingsIntent, SettingsEffect>(SettingsUiState()) {

    init {
        combine(prefs.settings, repository.planManifest) { s, manifest ->
            SettingsUiState(
                settings = s,
                planVersion = manifest?.version ?: 1,
                planChecksum = manifest?.checksum.orEmpty(),
                isLoggedIn = s.sessionCookie.isNotBlank(),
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
                    emitEffect(SettingsEffect.ShowMessage("اتصال با کلودفلر برقرار شد"))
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
                emitEffect(SettingsEffect.ShowMessage("برنامه جدید با کد ${manifest.checksum} بارگذاری شد"))
            }
            is SettingsIntent.SetCalmMotion -> launchGuarded { prefs.setCalmMotion(intent.enabled) }
            is SettingsIntent.SetOledBlack -> launchGuarded { prefs.setOledBlack(intent.enabled) }
            is SettingsIntent.SetDynamicColor -> launchGuarded { prefs.setDynamicColor(intent.enabled) }
            is SettingsIntent.SetDarkMode -> launchGuarded { prefs.setDarkMode(intent.mode) }
        }
    }
}
