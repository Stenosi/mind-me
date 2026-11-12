package com.saveforlater.app.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.saveforlater.app.R
import com.saveforlater.app.data.AppPreferences
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.util.s
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

/**
 * Whether the private collections are open right now. With the app lock on, getting past the lock opens everything, so a
 * collection's own switch does not count; with it off, each private collection asks once per visit to the app.
 */
class PrivacyGate(appLock: Flow<Boolean>) {
    /** True after the user has proven who they are for the private collections; reset when the app leaves the screen. */
    val unlocked = MutableStateFlow(false)

    /** True while private collections must stay closed (their contents hidden, their pages locked). */
    val closed: Flow<Boolean> = combine(appLock, unlocked) { lock, open -> !lock && !open }
}

/** What the screens need to know and do about private collections. */
class PrivacyUi(
    /** Private collections are closed now. */
    val closed: Boolean = false,
    /** The app lock is on, so a collection's own switch has no effect. */
    val appLockOn: Boolean = false,
    val canAuthenticate: () -> Boolean = { true },
    val authenticate: (title: String, onSuccess: () -> Unit) -> Unit = { _, ok -> ok() },
    /** Opens the private collections for this visit, after asking for the fingerprint or screen lock. */
    val unlock: () -> Unit = {},
)

val LocalPrivacy = compositionLocalOf { PrivacyUi() }

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

/** No screenshots and no preview in the recent apps while [enabled]. */
@Composable
fun SecureWindowWhile(enabled: Boolean) {
    val activity = LocalContext.current.activity()
    DisposableEffect(activity, enabled) {
        if (enabled) activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { if (enabled) activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}

/** Shown in place of a private collection while it is closed. The prompt opens by itself once. */
@Composable
fun PrivateLockedPane(onUnlock: () -> Unit, modifier: Modifier = Modifier) {
    val c = Neo.colors
    LaunchedEffect(Unit) { onUnlock() }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            NeoCard(fill = c.accent, shape = CircleShape) {
                Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Lock, null, tint = c.onAccent, modifier = Modifier.size(52.dp))
                }
            }
            Text(s(R.string.this_collection_is_private), style = MaterialTheme.typography.headlineMedium, color = c.ink, textAlign = TextAlign.Center)
            Text(s(R.string.private_unlock_hint), style = MaterialTheme.typography.bodyLarge, color = c.inkMuted, textAlign = TextAlign.Center)
            NeoButton(onClick = onUnlock) { Text(s(R.string.unlock), style = MaterialTheme.typography.labelLarge) }
        }
    }
}
