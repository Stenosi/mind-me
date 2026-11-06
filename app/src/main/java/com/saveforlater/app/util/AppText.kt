package com.saveforlater.app.util

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import java.util.Locale

/**
 * The app's texts in the language the user chose. Every screen reads its words through [s] and [n], so nothing
 * depends on the language of the phone. The context kept here is rebuilt each time an activity starts (see
 * [AppText.wrap]), and a language change restarts the activity, so all texts are read again.
 */
object AppText {
    /** Languages the app has texts for, as [language code]. The first one is the fallback. */
    val supported = listOf("en", "it")

    @Volatile
    private var current: Context? = null

    /** Language to use when the user has not chosen one: the phone's language if the app has it, else English. */
    fun defaultLanguage(): String = Locale.getDefault().language.takeIf { it in supported } ?: supported.first()

    /** The saved choice of language (kept in the same preferences file as the other settings). */
    fun savedLanguage(base: Context): String =
        base.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("language", null)
            ?.takeIf { it in supported } ?: defaultLanguage()

    /** [base] switched to the chosen language; also remembered as the source of every text and of number/date formats. */
    fun wrap(base: Context): Context {
        val locale = Locale.forLanguageTag(savedLanguage(base))
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration).apply { setLocale(locale) }
        val wrapped = base.createConfigurationContext(config)
        current = wrapped
        return wrapped
    }

    /** A context in [code], for texts that must be written in another language than the current one. */
    fun contextFor(base: Context, code: String): Context {
        val config = Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(code)) }
        return base.createConfigurationContext(config)
    }

    internal fun resources() = checkNotNull(current) { "AppText.wrap must run before any text is read" }.resources
}

/** Text with [id] (a `string` resource), filling in [args]. */
fun s(@StringRes id: Int, vararg args: Any): String = AppText.resources().getString(id, *args)

/** Text for the quantity [count] (a `plurals` resource); [count] is also passed as the first argument. */
fun plural(@PluralsRes id: Int, count: Int, vararg args: Any): String =
    AppText.resources().getQuantityString(id, count, count, *args)
