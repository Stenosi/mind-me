package com.saveforlater.app.widget

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import com.saveforlater.app.R
import com.saveforlater.app.SaveForLaterApp
import com.saveforlater.app.util.AppText
import com.saveforlater.app.util.extractFirstUrl
import com.saveforlater.app.util.normalizeUrl
import com.saveforlater.app.util.s
import kotlinx.coroutines.launch

/**
 * The "paste and save" button of the widget. A widget cannot read the clipboard: Android only lets the app in front do
 * it. So this invisible screen comes to the front, saves the copied link to Unsorted, says so, and closes.
 */
class PasteSaveActivity : Activity() {
    private var done = false

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(AppText.wrap(newBase))

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus || done) return
        done = true
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        val text = clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
        val url = extractFirstUrl(text) ?: normalizeUrl(text)
        val container = (application as SaveForLaterApp).container
        val message = when {
            url != null -> {
                container.appScope.launch {
                    container.repository.ensureUnsorted()
                    container.repository.addLink(url)
                }
                R.string.link_saved_to_unsorted
            }
            text.isBlank() -> R.string.nothing_to_paste_copy_a_link_first
            else -> R.string.please_copy_a_valid_url_first
        }
        Toast.makeText(applicationContext, s(message), Toast.LENGTH_SHORT).show()
        finish()
    }
}
