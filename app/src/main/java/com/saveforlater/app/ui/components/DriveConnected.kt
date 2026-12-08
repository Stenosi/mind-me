package com.saveforlater.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saveforlater.app.SaveForLaterApp

/** Whether Google Drive is connected: then what is deleted here is deleted there and on the other devices too. */
@Composable
fun driveConnected(): Boolean {
    val app = LocalContext.current.applicationContext as SaveForLaterApp
    val connected by app.container.driveAuth.connectedState.collectAsStateWithLifecycle()
    return connected
}
