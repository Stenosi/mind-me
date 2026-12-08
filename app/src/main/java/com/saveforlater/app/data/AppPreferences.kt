package com.saveforlater.app.data

import com.saveforlater.app.util.AppText

import androidx.annotation.StringRes

import com.saveforlater.app.util.s

import com.saveforlater.app.R

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode(@StringRes private val labelRes: Int) {
    SYSTEM(R.string.theme_system),
    LIGHT(R.string.theme_light),
    DARK(R.string.theme_dark);

    val label: String get() = s(labelRes)
}

/** Small user preferences kept in SharedPreferences and exposed as flows so screens update live. */
private const val HOME_SORT_KEY = "__home__"

class AppPreferences(context: Context) {
    private val store = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(
        runCatching { ThemeMode.valueOf(store.getString(KEY_THEME, null) ?: "") }.getOrDefault(ThemeMode.SYSTEM),
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode

    private val _haptics = MutableStateFlow(store.getBoolean(KEY_HAPTICS, true))
    val haptics: StateFlow<Boolean> = _haptics

    private val _reminders = MutableStateFlow(store.getBoolean(KEY_REMINDERS, true))
    val reminders: StateFlow<Boolean> = _reminders

    private val _language = MutableStateFlow(AppText.savedLanguage(context))

    /** Language code of the chosen app language ("en" or "it"); the phone's language when none was chosen. */
    val language: StateFlow<String> = _language

    private val _appLock = MutableStateFlow(store.getBoolean(KEY_APP_LOCK, false))

    /** When on, opening the app requires fingerprint or the phone's screen lock. Sharing into the app is not affected. */
    val appLock: StateFlow<Boolean> = _appLock

    private val sortStore = context.getSharedPreferences("collection_sort", Context.MODE_PRIVATE)

    /** The sort order chosen for one collection (its enum name), or null when none was chosen yet. */
    fun collectionSort(collectionId: String): String? = sortStore.getString(collectionId, null)

    fun setCollectionSort(collectionId: String, name: String) {
        sortStore.edit().putString(collectionId, name).apply()
    }

    /** The sort order of the list of collections on the home screen (its enum name), or null when none was chosen. */
    var homeSort: String?
        get() = sortStore.getString(HOME_SORT_KEY, null)
        set(value) { sortStore.edit().putString(HOME_SORT_KEY, value).apply() }

    private val _askMobileData = MutableStateFlow(store.getBoolean(KEY_ASK_MOBILE, true))

    /** When on, files wait for a yes before travelling on mobile data (see SyncEngine). */
    val askMobileData: StateFlow<Boolean> = _askMobileData

    private val _fileLimitMb = MutableStateFlow(store.getInt(KEY_FILE_LIMIT, FileLimit.DEFAULT))

    /** The largest file sent to Drive, in MB; [FileLimit.NONE] sends any size. */
    val fileLimitMb: StateFlow<Int> = _fileLimitMb

    fun setAskMobileData(enabled: Boolean) {
        store.edit().putBoolean(KEY_ASK_MOBILE, enabled).apply()
        _askMobileData.value = enabled
    }

    fun setFileLimitMb(megabytes: Int) {
        store.edit().putInt(KEY_FILE_LIMIT, megabytes).apply()
        _fileLimitMb.value = megabytes
    }

    fun setThemeMode(mode: ThemeMode) {
        store.edit().putString(KEY_THEME, mode.name).apply()
        _themeMode.value = mode
    }

    fun setHaptics(enabled: Boolean) {
        store.edit().putBoolean(KEY_HAPTICS, enabled).apply()
        _haptics.value = enabled
    }

    fun setReminders(enabled: Boolean) {
        store.edit().putBoolean(KEY_REMINDERS, enabled).apply()
        _reminders.value = enabled
    }

    fun setLanguage(code: String) {
        store.edit().putString(KEY_LANGUAGE, code).apply()
        _language.value = code
    }

    fun setAppLock(enabled: Boolean) {
        store.edit().putBoolean(KEY_APP_LOCK, enabled).apply()
        _appLock.value = enabled
    }

    private companion object {
        const val KEY_THEME = "theme"
        const val KEY_HAPTICS = "haptics"
        const val KEY_REMINDERS = "reminders"
        const val KEY_LANGUAGE = "language"
        const val KEY_APP_LOCK = "app_lock"
        const val KEY_ASK_MOBILE = "ask_mobile_data"
        const val KEY_FILE_LIMIT = "file_limit_mb"
    }
}

/** The choices for the largest file sent to Drive. */
object FileLimit {
    const val NONE = 0
    const val DEFAULT = 25
    val choices = listOf(25, 50, 100, NONE)

    fun allows(bytes: Long, limitMb: Int): Boolean = limitMb == NONE || bytes <= limitMb * 1024L * 1024
}

/** Flags the app can draw next to a language; the drawings live in ui/components/Flags.kt. */
enum class AppFlag { UK, US, IT }

/** A language the app can be shown in, with one or more flags shown next to its name. */
data class AppLanguage(val code: String, val name: String, val flags: List<AppFlag>) {
    companion object {
        /** Each language is written in its own language. English shows both the British and the American flag. */
        val all = listOf(
            AppLanguage("en", "English", listOf(AppFlag.UK, AppFlag.US)),
            AppLanguage("it", "Italiano", listOf(AppFlag.IT)),
        )

        fun byCode(code: String): AppLanguage = all.firstOrNull { it.code == code } ?: all.first()
    }
}
