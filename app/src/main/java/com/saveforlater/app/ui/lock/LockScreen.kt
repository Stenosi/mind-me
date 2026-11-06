package com.saveforlater.app.ui.lock

import com.saveforlater.app.R
import com.saveforlater.app.util.s

import androidx.compose.foundation.background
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoCard
import com.saveforlater.app.ui.theme.Neo

/**
 * Covers the whole app while it is locked. It asks for authentication by itself each time the app
 * comes to the foreground ([onAutoPrompt]); the button asks again after the user dismissed the prompt.
 */
@Composable
fun LockScreen(onAutoPrompt: () -> Unit, onUnlockClick: () -> Unit) {
    val c = Neo.colors
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { onAutoPrompt() }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .pointerInput(Unit) { },
        contentAlignment = Alignment.Center,
    ) {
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
            Text(s(R.string.the_app_is_locked), style = MaterialTheme.typography.headlineMedium, color = c.ink, textAlign = TextAlign.Center)
            Text(
                s(R.string.use_your_fingerprint_or_screen_lock_to),
                style = MaterialTheme.typography.bodyLarge,
                color = c.inkMuted,
                textAlign = TextAlign.Center,
            )
            NeoButton(onClick = onUnlockClick) {
                Text(s(R.string.unlock), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
