package com.saveforlater.app.ui.components

import com.saveforlater.app.R
import com.saveforlater.app.util.s

import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.saveforlater.app.ui.theme.LocalHapticsEnabled
import com.saveforlater.app.ui.theme.Neo

private val Ink = Color(0xFF111111)

/** Price-tag outline: pointed on the left (where the hole goes), softly rounded on the right. */
private val TagShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val cut = h * 0.42f
    val r = h * 0.2f
    moveTo(cut, 0f)
    lineTo(w - r, 0f)
    quadraticBezierTo(w, 0f, w, r)
    lineTo(w, h - r)
    quadraticBezierTo(w, h, w - r, h)
    lineTo(cut, h)
    lineTo(0f, h / 2f)
    close()
}

/**
 * A tag drawn as a hanging label: pointed end with a punched hole, slight tilt, optional count badge.
 *
 * [onRemove] makes a close icon appear; tapping it detaches the tag. [onLongPress] fires when any part of the
 * label (the close icon included) is held, with the label's bounds in the window so a caller can animate from it.
 * [onClick] fires on a tap anywhere else, with the label's bounds in the window. It has to be given here and not as a click on a parent: a label that handles
 * long presses also takes the taps, so a parent would never see them.
 */
@Composable
fun TagLabel(
    name: String,
    color: Color,
    modifier: Modifier = Modifier,
    count: Int? = null,
    onRemove: (() -> Unit)? = null,
    onLongPress: ((Rect) -> Unit)? = null,
    onClick: ((Rect) -> Unit)? = null,
    tilt: Float = -2f,
) {
    val c = Neo.colors
    val haptics = LocalHapticFeedback.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val shadow = minOf(c.shadowOffset, 3.dp)
    var bounds by remember { mutableStateOf(Rect.Zero) }

    Box(
        modifier
            .onGloballyPositioned { bounds = it.boundsInWindow() }
            .rotate(tilt)
            .padding(end = shadow, bottom = shadow),
    ) {
        val gestures = if (onRemove != null || onLongPress != null || onClick != null) {
            Modifier.pointerInput(onRemove, onLongPress, onClick) {
                val closeZone = 38.dp.toPx()
                detectTapGestures(
                    onLongPress = {
                        if (onLongPress != null) {
                            if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPress(bounds)
                        }
                    },
                    onTap = { position ->
                        if (onRemove != null && position.x > size.width - closeZone) onRemove() else onClick?.invoke(bounds)
                    },
                )
            }
        } else {
            Modifier
        }
        Box(
            Modifier
                .neoSurface(
                    fill = color,
                    shape = TagShape,
                    shadowOffset = shadow,
                    borderWidth = minOf(c.borderWidth, 2.dp),
                )
                .then(gestures),
        ) {
            Row(
                Modifier.padding(start = 30.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("#$name", style = MaterialTheme.typography.labelLarge, color = Ink)
                if (count != null) {
                    Box(
                        Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(1.5.dp, Ink, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Text(count.toString(), style = MaterialTheme.typography.labelSmall, color = Ink) }
                }
                if (onRemove != null) {
                    Icon(Icons.Filled.Close, s(R.string.remove_tag), tint = Ink, modifier = Modifier.size(16.dp))
                }
            }
            // The punched hole.
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 13.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(c.background)
                    .border(1.5.dp, Ink, CircleShape),
            )
        }
    }
}

/** The tag's own colour, or one of the palette colours picked from its name. */
fun tagColor(tag: com.saveforlater.app.data.TagEntity): Color =
    tag.color?.let { Color(it) }
        ?: com.saveforlater.app.ui.theme.NeoPalette.TagDefaults[(tag.name.lowercase().hashCode() and 0x7fffffff) % 8]
