package com.saveforlater.app.ui.components

import com.saveforlater.app.R
import com.saveforlater.app.util.s

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.ui.theme.NeoPalette
import kotlinx.coroutines.delay

/**
 * Dialogs are drawn inside the activity (not in a system dialog window), so no window animation
 * from the phone's skin can slide them in from a side: they only fade and scale from the center.
 * Screens add their dialogs normally; they are shown by the [OverlayLayers] placed above the NavHost.
 */
class OverlayHost {
    internal val layers = mutableStateListOf<OverlayLayer>()
}

internal class OverlayLayer(val content: @Composable () -> Unit)

val LocalOverlayHost = staticCompositionLocalOf<OverlayHost> {
    error("OverlayLayers must be placed above any screen that shows a NeoDialog")
}

/** Renders every dialog currently open, over the rest of the app. Put it last inside a full-screen Box. */
@Composable
fun OverlayLayers(host: OverlayHost) {
    host.layers.toList().forEach { layer -> key(layer) { layer.content() } }
}

/** Puts [content] in its own layer above the app; layers added later are drawn above earlier ones. */
@Composable
internal fun Overlay(content: @Composable () -> Unit) {
    val host = LocalOverlayHost.current
    val latest by rememberUpdatedState(content)
    DisposableEffect(host) {
        val layer = OverlayLayer { latest() }
        host.layers.add(layer)
        onDispose { host.layers.remove(layer) }
    }
}

/**
 * Centered message card: optional icon, title, text or custom [content], and one or two wide buttons.
 *
 * [onConfirm] runs when the confirm button is tapped and returns true if the dialog should close
 * (false keeps it open, for example when a text field is still invalid). The dialog shrinks away
 * before [onDismiss] removes it, whichever way it was closed (button, tap outside or back).
 */
@Composable
fun NeoDialog(
    title: String,
    onDismiss: () -> Unit,
    message: String? = null,
    icon: ImageVector? = Icons.Outlined.ErrorOutline,
    iconTint: Color = NeoPalette.Orange,
    confirmLabel: String = s(R.string.ok),
    onConfirm: (() -> Boolean)? = null,
    confirmFill: Color? = null,
    confirmContentColor: Color? = null,
    dismissLabel: String? = null,
    /** Called the moment the dialog starts closing (button, tap outside or back), before it has left the screen. */
    onClosing: (() -> Unit)? = null,
    /** Rich versions of [title] and [message], for texts that show a name in colour (see [withName]). They win when given. */
    titleText: AnnotatedString? = null,
    messageText: AnnotatedString? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    Overlay {
        DialogLayer(
            titleText ?: AnnotatedString(title), onDismiss, messageText ?: message?.let { AnnotatedString(it) }, icon, iconTint, confirmLabel, onConfirm,
            confirmFill, confirmContentColor, dismissLabel, onClosing, content,
        )
    }
}

@Composable
private fun DialogLayer(
    title: AnnotatedString,
    onDismiss: () -> Unit,
    message: AnnotatedString?,
    icon: ImageVector?,
    iconTint: Color,
    confirmLabel: String,
    onConfirm: (() -> Boolean)?,
    confirmFill: Color?,
    confirmContentColor: Color?,
    dismissLabel: String?,
    onClosing: (() -> Unit)?,
    content: (@Composable ColumnScope.() -> Unit)?,
) {
    val c = Neo.colors
    var visible by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    LaunchedEffect(closing) {
        if (closing) {
            onClosing?.invoke()
            visible = false
            delay(170)
            onDismiss()
        }
    }
    val close = { if (!closing) closing = true }
    BackHandler(enabled = !closing) { close() }

    val scrim by animateFloatAsState(if (visible) 0.5f else 0f, tween(180), label = "scrim")
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = scrim))
            .pointerInput(Unit) { detectTapGestures { close() } }
            .imePadding(),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.8f, animationSpec = tween(220, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.8f, animationSpec = tween(160, easing = FastOutSlowInEasing)),
        ) {
            NeoCard(
                Modifier
                    .padding(horizontal = 32.dp)
                    .fillMaxWidth()
                    .pointerInput(Unit) { detectTapGestures { } },
                shape = RoundedCornerShape(20.dp),
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (icon != null) Icon(icon, null, tint = iconTint, modifier = Modifier.size(56.dp))
                    NameText(title, MaterialTheme.typography.headlineMedium, c.ink, textAlign = TextAlign.Center)
                    if (message != null) {
                        NameText(message, MaterialTheme.typography.bodyLarge, c.inkMuted, textAlign = TextAlign.Center)
                    }
                    content?.invoke(this)
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (dismissLabel != null) {
                            NeoButton(
                                onClick = close,
                                fill = c.surface,
                                contentColor = c.ink,
                                modifier = Modifier.weight(1f),
                            ) { Text(dismissLabel, style = MaterialTheme.typography.labelLarge) }
                        }
                        NeoButton(
                            onClick = { if (onConfirm?.invoke() != false) close() },
                            fill = confirmFill ?: c.accent,
                            contentColor = confirmContentColor ?: c.onAccent,
                            modifier = Modifier.weight(1f),
                        ) { Text(confirmLabel, style = MaterialTheme.typography.labelLarge) }
                    }
                }
            }
        }
    }
}

/** Dialog with one text field, for adding a link or renaming. [onConfirm] returns true to close it. */
@Composable
fun TextPromptDialog(
    title: String,
    placeholder: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Boolean,
    initial: String = "",
    isUrl: Boolean = false,
) {
    var text by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(250)
        runCatching { focus.requestFocus() }
    }
    NeoDialog(
        title = title,
        icon = null,
        onDismiss = onDismiss,
        confirmLabel = confirmLabel,
        dismissLabel = s(R.string.cancel),
        onConfirm = { onConfirm(text) },
    ) {
        NeoTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = placeholder,
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            isUrl = isUrl,
        )
    }
}

/** Annotation put on a name in [withName] when its colour is too pale for the background: [NameText] then outlines it. */
const val OUTLINE_TAG = "outline"

/**
 * Text with a proper name (collection, tag...) in the middle: the name is shown in exactly its own colour (the
 * collection's or the tag's) instead of being put in quotes. A colour too pale to read on the surface gets an
 * outline from [NameText]. Use it for every name shown inside a dialog or sheet text, and show it with [NameText].
 */
@Composable
fun withName(before: String, name: String, after: String = "", color: Color): AnnotatedString {
    // Pale names are left as they are, without an outline, even if they are hard to read.
    val needsOutline = false
    return buildAnnotatedString {
        append(before)
        withStyle(SpanStyle(color = color)) {
            if (needsOutline) pushStringAnnotation(OUTLINE_TAG, name)
            append(name)
            if (needsOutline) pop()
        }
        append(after)
    }
}

fun contrastBetween(a: Color, b: Color): Float {
    val l1 = maxOf(a.luminance(), b.luminance())
    val l2 = minOf(a.luminance(), b.luminance())
    return (l1 + 0.05f) / (l2 + 0.05f)
}

/**
 * [Text] for strings built with [withName]: names flagged as too pale get an outline (dark on a light surface,
 * light on a dark one), drawn from a copy of the text under the real one.
 */
@Composable
fun NameText(
    text: AnnotatedString,
    style: androidx.compose.ui.text.TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
) {
    val outlines = text.getStringAnnotations(OUTLINE_TAG, 0, text.length)
    if (outlines.isEmpty()) {
        Text(text, modifier, style = style, color = color, textAlign = textAlign)
        return
    }
    val outlineColor = if (Neo.colors.surface.luminance() > 0.5f) Color(0xFF111111) else Color.White
    val strokePx = with(androidx.compose.ui.platform.LocalDensity.current) { 3.dp.toPx() }
    val outlined = buildAnnotatedString {
        append(text.text)
        addStyle(SpanStyle(color = Color.Transparent), 0, text.length)
        outlines.forEach {
            addStyle(
                SpanStyle(color = outlineColor, drawStyle = androidx.compose.ui.graphics.drawscope.Stroke(strokePx, join = androidx.compose.ui.graphics.StrokeJoin.Round)),
                it.start, it.end,
            )
        }
    }
    Box(modifier) {
        Text(outlined, style = style, color = color, textAlign = textAlign)
        Text(text, style = style, color = color, textAlign = textAlign)
    }
}

private const val NAME_MARK = "\u0000"

/** Like [withName], for a text with the name written as `%1$s` in the string resource [id], wherever the language wants it. */
@Composable
fun withNameFmt(@androidx.annotation.StringRes id: Int, name: String, color: Color): AnnotatedString {
    val parts = com.saveforlater.app.util.s(id, NAME_MARK).split(NAME_MARK)
    return withName(parts.first(), name, parts.getOrElse(1) { "" }, color)
}
