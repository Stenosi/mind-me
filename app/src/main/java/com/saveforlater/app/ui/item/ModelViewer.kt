package com.saveforlater.app.ui.item

import com.saveforlater.app.util.modelViewOf
import android.net.Uri
import kotlinx.coroutines.delay
import com.saveforlater.app.ui.components.NeoButton
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.Icon
import androidx.compose.material.icons.outlined.Rotate90DegreesCw
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Canvas
import android.annotation.SuppressLint
import android.util.Base64
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.saveforlater.app.R
import com.saveforlater.app.ui.components.NeoCard
import com.saveforlater.app.ui.components.NeoIconButton
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.util.s
import java.io.ByteArrayInputStream
import java.io.File

/** What the viewer page says about the model. */
data class ModelState(val ready: Boolean = false, val missingParts: Boolean = false, val failure: String? = null) {
    val message: Int?
        get() = when {
            failure == "compressed" -> R.string.model_compressed
            failure == "missing" -> R.string.model_missing
            failure != null -> R.string.model_unreadable
            missingParts -> R.string.model_missing
            else -> null
        }
}

/** The backdrop of the preview pictures, the same in both themes so that they look alike in the lists. */
val ModelPreviewBackground = Color(0xFFE9E9EE)

/** An address that exists only inside this page: every request to it is answered by the app, and no other is. */
private const val HOST = "viewer.mindme.invalid"

/**
 * The 3D viewer (assets/viewer, built on three.js) showing the file at [path], from the point of view [startView] if
 * given. With [preview] it takes one picture of the model for [onSnapshot] and has no controls. A picture the user asks
 * for comes with the point of view it was taken from. The page cannot reach the network or any other file.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ModelWebView(
    path: String,
    type: String,
    preview: Boolean,
    background: Color,
    onState: (ModelState) -> Unit,
    modifier: Modifier = Modifier,
    startView: String? = null,
    onSnapshot: (ByteArray, String?) -> Unit = { _, _ -> },
    onView: (WebView) -> Unit = {},
) {
    val state by rememberUpdatedState(onState)
    val snapshot by rememberUpdatedState(onSnapshot)
    val accent = Neo.colors.accent
    fun hex(color: Color) = "%06x".format(color.toArgb() and 0xFFFFFF)

    AndroidView(
        factory = { context ->
            WebView(context).apply {
                // Without this the view takes the height of its page, and the page takes the height of the view: none.
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                settings.javaScriptEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                setBackgroundColor(background.toArgb())
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                addJavascriptInterface(
                    object {
                        private var current = ModelState()
                        private fun tell(next: ModelState) {
                            current = next
                            post { state(next) }
                        }

                        @JavascriptInterface fun ready() = tell(current.copy(ready = true))
                        @JavascriptInterface fun missing() = tell(current.copy(missingParts = true))
                        @JavascriptInterface fun failed(reason: String) = tell(current.copy(failure = reason))

                        @JavascriptInterface fun snapshot(picture: String, view: String) {
                            val bytes = runCatching { Base64.decode(picture.substringAfter(','), Base64.DEFAULT) }.getOrNull() ?: return
                            post { snapshot(bytes, view.ifEmpty { null }) }
                        }
                    },
                    "Host",
                )
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true

                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                        val url = request.url
                        // Pictures packed inside a model are handed around as blob: and data: addresses.
                        if (url.scheme == "blob" || url.scheme == "data") return null
                        val name = url.path.orEmpty().removePrefix("/")
                        val stream = runCatching {
                            when {
                                url.host != HOST || ".." in name -> null
                                name == "model" -> File(path).inputStream()
                                else -> context.assets.open("viewer/$name")
                            }
                        }.getOrNull()
                            ?: return WebResourceResponse("text/plain", "utf-8", 404, "Not found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                        val mime = when (name.substringAfterLast('.')) {
                            "html" -> "text/html"
                            "js" -> "text/javascript"
                            else -> "application/octet-stream"
                        }
                        return WebResourceResponse(mime, "utf-8", stream)
                    }
                }
                val mode = if (preview) "preview" else "full"
                val from = startView?.let { "&view=" + Uri.encode(it) }.orEmpty()
                loadUrl("https://$HOST/index.html?type=$type&mode=$mode&background=${hex(background)}&color=${hex(accent)}$from")
                onView(this)
            }
        },
        onRelease = { it.destroy() },
        modifier = modifier,
    )
}

/**
 * The model on the whole screen: one finger turns it, two fingers bring it closer and move it. What is inside the
 * clear square can be made the save's preview picture, given to [onPreview]. The model starts as it was seen in the
 * picture at [previewPath], when the user took that one.
 */
@Composable
fun ModelScreen(path: String, type: String, previewPath: String?, onClose: () -> Unit, onPreview: (ByteArray, String?) -> Unit) {
    val c = Neo.colors
    var state by remember { mutableStateOf(ModelState()) }
    var web by remember { mutableStateOf<WebView?>(null) }
    // Read once: taking a new picture does not reload the page, which already knows its point of view.
    val startView = remember(path) { previewPath?.let { runCatching { modelViewOf(File(it).readBytes()) }.getOrNull() } }
    // Counts the pictures taken, so that the button says "saved" for a moment after each one.
    var taken by remember { mutableIntStateOf(0) }
    var saved by remember { mutableStateOf(false) }
    LaunchedEffect(taken) {
        if (taken == 0) return@LaunchedEffect
        saved = true
        delay(2000)
        saved = false
    }

    BackHandler(onBack = onClose)
    Box(Modifier.fillMaxSize().background(c.background)) {
        ModelWebView(
            path, type, preview = false, background = c.background, onState = { state = it }, modifier = Modifier.fillMaxSize(),
            startView = startView, onSnapshot = { picture, view -> onPreview(picture, view); taken++ }, onView = { web = it },
        )
        // Shades what stays out of the preview picture. It lets every touch through to the model.
        if (state.ready) {
            Canvas(Modifier.fillMaxSize()) {
                val side = size.minDimension
                val shade = c.ink.copy(alpha = 0.10f)
                val line = 2.dp.toPx()
                if (size.height > side) {
                    val band = (size.height - side) / 2
                    drawRect(shade, size = Size(size.width, band))
                    drawRect(shade, topLeft = Offset(0f, band + side), size = Size(size.width, band))
                    drawLine(c.ink, Offset(0f, band), Offset(size.width, band), line)
                    drawLine(c.ink, Offset(0f, band + side), Offset(size.width, band + side), line)
                } else if (size.width > side) {
                    val band = (size.width - side) / 2
                    drawRect(shade, size = Size(band, size.height))
                    drawRect(shade, topLeft = Offset(band + side, 0f), size = Size(band, size.height))
                    drawLine(c.ink, Offset(band, 0f), Offset(band, size.height), line)
                    drawLine(c.ink, Offset(band + side, 0f), Offset(band + side, size.height), line)
                }
            }
        }
        if (!state.ready && state.failure == null) CircularProgressIndicator(Modifier.align(Alignment.Center), color = c.ink)
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            state.message?.let { message ->
                NeoCard {
                    Text(s(message), style = MaterialTheme.typography.bodyMedium, color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.padding(14.dp))
                }
            }
            if (state.ready) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    NeoIconButton(
                        Icons.Outlined.Rotate90DegreesCw,
                        s(R.string.model_turn),
                        onClick = { web?.evaluateJavascript("window.turnModel && window.turnModel()", null) },
                    )
                    NeoButton(onClick = {
                        val backdrop = "%06x".format(ModelPreviewBackground.toArgb() and 0xFFFFFF)
                        web?.evaluateJavascript("window.takePreview && window.takePreview('$backdrop')", null)
                    }) {
                        Icon(if (saved) Icons.Filled.Check else Icons.Outlined.PhotoCamera, null)
                        Spacer(Modifier.width(8.dp))
                        Text(s(if (saved) R.string.model_preview_saved else R.string.model_use_preview), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        NeoIconButton(
            Icons.Filled.Close,
            s(R.string.close),
            onClick = onClose,
            modifier = Modifier.align(Alignment.TopStart).windowInsetsPadding(WindowInsets.statusBars).padding(20.dp),
        )
        NeoIconButton(
            Icons.Outlined.CenterFocusStrong,
            s(R.string.model_reset),
            onClick = { web?.evaluateJavascript("window.resetView && window.resetView()", null) },
            modifier = Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.statusBars).padding(20.dp),
        )
    }
}
