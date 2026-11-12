package com.saveforlater.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saveforlater.app.data.AppPreferences
import com.saveforlater.app.data.Backup
import com.saveforlater.app.data.BackupSummary
import com.saveforlater.app.data.Repository
import com.saveforlater.app.data.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val haptics: Boolean = true,
    val reminders: Boolean = true,
    val language: String = "en",
    val appLock: Boolean = false,
    val collections: Int = 0,
    val saves: Int = 0,
    val tags: Int = 0,
)

class SettingsViewModel(
    private val repository: Repository,
    private val preferences: AppPreferences,
    private val backup: Backup,
) : ViewModel() {

    private val prefsState = combine(
        combine(preferences.themeMode, preferences.haptics, preferences.reminders) { theme, haptics, reminders ->
            Triple(theme, haptics, reminders)
        },
        preferences.language,
        preferences.appLock,
    ) { (theme, haptics, reminders), language, appLock ->
        SettingsUiState(theme, haptics, reminders, language, appLock)
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        prefsState,
        repository.userCollectionCount,
        repository.itemCount,
        repository.allTags,
    ) { prefs, collections, saves, tags ->
        prefs.copy(collections = collections, saves = saves, tags = tags.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setTheme(mode: ThemeMode) = preferences.setThemeMode(mode)
    fun setHaptics(enabled: Boolean) = preferences.setHaptics(enabled)
    fun setReminders(enabled: Boolean) = preferences.setReminders(enabled)
    fun setLanguage(code: String) = preferences.setLanguage(code)

    /** What the backup screen shows: nothing, working, or the outcome of the last export / restore. */
    sealed interface BackupState {
        data object Idle : BackupState
        data object Working : BackupState
        data class Exported(val summary: BackupSummary) : BackupState
        data class Restored(val summary: BackupSummary) : BackupState
        data class Failed(val restoring: Boolean) : BackupState
    }

    private val _backupState = kotlinx.coroutines.flow.MutableStateFlow<BackupState>(BackupState.Idle)
    val backupState: StateFlow<BackupState> = _backupState

    fun dismissBackup() { _backupState.value = BackupState.Idle }

    fun exportBackup(resolver: android.content.ContentResolver, target: android.net.Uri, appVersion: String) {
        _backupState.value = BackupState.Working
        viewModelScope.launch {
            _backupState.value = runCatching {
                val out = resolver.openOutputStream(target) ?: error("Cannot write")
                BackupState.Exported(out.use { backup.export(it, appVersion) })
            }.getOrElse { BackupState.Failed(restoring = false) }
        }
    }

    fun restoreBackup(resolver: android.content.ContentResolver, source: android.net.Uri) {
        _backupState.value = BackupState.Working
        viewModelScope.launch {
            _backupState.value = runCatching {
                val input = resolver.openInputStream(source) ?: error("Cannot read")
                BackupState.Restored(input.use { backup.restore(it) })
            }.getOrElse { BackupState.Failed(restoring = true) }
        }
    }

    fun deleteAllData(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAllData()
            onDone()
        }
    }
}
