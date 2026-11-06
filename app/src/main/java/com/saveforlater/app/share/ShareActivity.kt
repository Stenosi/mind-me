package com.saveforlater.app.share

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.content.IntentCompat
import com.saveforlater.app.SaveForLaterApp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import com.saveforlater.app.data.FileStore
import com.saveforlater.app.data.ThemeMode
import com.saveforlater.app.data.SharedFile
import com.saveforlater.app.ui.theme.SaveForLaterTheme
import com.saveforlater.app.util.extractFirstUrl
import com.saveforlater.app.util.extractLinkList

/** What another app asked us to save. */
sealed interface SharePayload {
    data class Link(val url: String) : SharePayload
    /** Several links shared as one text, one per line: each becomes its own save. */
    data class Links(val urls: List<String>) : SharePayload
    data class Note(val text: String) : SharePayload
    data class Files(val files: List<SharedFile>) : SharePayload
}

/**
 * Receives "Share" from other apps and shows a small bottom sheet over the app that sent it,
 * so saving never pulls the user out of what they were doing.
 */
class ShareActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.saveforlater.app.util.AppText.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as SaveForLaterApp).container
        val payload = readPayload(intent, container.fileStore)
        if (payload == null) {
            finish()
            return
        }

        setContent {
            val themeMode by container.preferences.themeMode.collectAsStateWithLifecycle()
            val haptics by container.preferences.haptics.collectAsStateWithLifecycle()
            val dark = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            SaveForLaterTheme(darkTheme = dark, hapticsEnabled = haptics) {
                ShareScreen(
                    repository = container.repository,
                    payload = payload,
                    onFinished = {
                        finish()
                        overridePendingTransition(0, 0)
                    },
                )
            }
        }
    }

    private fun readPayload(intent: Intent?, store: FileStore): SharePayload? {
        intent ?: return null
        val uris: List<Uri> = when (intent.action) {
            Intent.ACTION_SEND ->
                listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE ->
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            else -> return null
        }
        if (uris.isNotEmpty()) {
            return SharePayload.Files(uris.map { store.describe(it, intent.type) })
        }

        val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        if (text.isEmpty()) return null
        extractLinkList(text)?.let { return SharePayload.Links(it) }
        return extractFirstUrl(text)?.let { SharePayload.Link(it) } ?: SharePayload.Note(text)
    }
}
