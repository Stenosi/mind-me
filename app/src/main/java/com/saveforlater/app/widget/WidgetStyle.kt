package com.saveforlater.app.widget

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.widget.RemoteViews
import com.saveforlater.app.R
import com.saveforlater.app.SaveForLaterApp
import com.saveforlater.app.data.ThemeMode

/**
 * The widgets wear the theme chosen in the app. Every picture and colour comes in three forms: light, dark, and one
 * that follows the phone (its `-night` version is picked by the home screen itself, also while the app is closed).
 * They are always set, because the home screen keeps what an earlier drawing had set.
 */
internal class WidgetStyle(private val context: Context) {
    private val mode = (context.applicationContext as SaveForLaterApp).container.preferences.themeMode.value

    /** How it looks now, for the pictures the app draws itself. */
    val dark: Boolean = when (mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    }

    private fun pick(auto: Int, light: Int, night: Int) = when (mode) {
        ThemeMode.SYSTEM -> auto
        ThemeMode.LIGHT -> light
        ThemeMode.DARK -> night
    }

    private fun background(views: RemoteViews, id: Int, drawable: Int) = views.setInt(id, "setBackgroundResource", drawable)

    fun card(views: RemoteViews, id: Int = R.id.widget_card) =
        background(views, id, pick(R.drawable.widget_card, R.drawable.widget_card_light, R.drawable.widget_card_dark))

    fun shadow(views: RemoteViews, id: Int) =
        background(views, id, pick(R.drawable.widget_shadow, R.drawable.widget_shadow_light, R.drawable.widget_shadow_dark))

    fun accentFace(views: RemoteViews, id: Int) =
        background(views, id, pick(R.drawable.widget_face_accent, R.drawable.widget_face_accent_light, R.drawable.widget_face_accent_dark))

    fun face(views: RemoteViews, id: Int) =
        background(views, id, pick(R.drawable.widget_face, R.drawable.widget_face_light, R.drawable.widget_face_dark))

    fun tileBorder(views: RemoteViews, id: Int) =
        background(views, id, pick(R.drawable.widget_tile_border, R.drawable.widget_tile_border_light, R.drawable.widget_tile_border_dark))

    private fun color(views: RemoteViews, id: Int, method: String, resource: Int) {
        if (Build.VERSION.SDK_INT >= 31) views.setColor(id, method, resource) else views.setInt(id, method, context.getColor(resource))
    }

    private val ink get() = pick(R.color.widget_ink, R.color.widget_ink_light, R.color.widget_ink_dark)

    fun title(views: RemoteViews, vararg ids: Int) = ids.forEach { color(views, it, "setTextColor", ink) }

    fun quiet(views: RemoteViews, vararg ids: Int) =
        ids.forEach { color(views, it, "setTextColor", pick(R.color.widget_muted, R.color.widget_muted_light, R.color.widget_muted_dark)) }

    /** A one-colour icon that sits on the card itself. */
    fun icon(views: RemoteViews, id: Int) = color(views, id, "setColorFilter", ink)
}
