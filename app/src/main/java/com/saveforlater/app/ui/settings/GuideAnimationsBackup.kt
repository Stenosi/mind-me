package com.saveforlater.app.ui.settings

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Laptop
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.saveforlater.app.R
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoCard
import com.saveforlater.app.ui.components.NeoIconButton
import com.saveforlater.app.ui.components.SectionLabel
import com.saveforlater.app.ui.components.neoSurface
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.ui.theme.NeoPalette
import com.saveforlater.app.util.s
import kotlin.math.roundToInt

/*
 * Backup guide: export from the settings, the file travelling to a new phone, restore there. The settings rows and the
 * buttons are the app's own; the file chooser is a generic drawing (it is the phone's), and the two result windows are
 * drawn like the app's dialog so they can sit inside the picture.
 * Same rules as the other guides (docs/GUIDE-ANIMAZIONI.md): 411 x 490, and the view follows the finger.
 */

private const val BK_LOOP_MS = 15800f
private const val BK_W = 411f
private const val BK_H = 740f
private const val BK_VIEW_H = 490f
private const val BK_TOP = 32f

/** Settings: where the group of rows starts and how tall each row is here. */
private const val Y_GROUP = 162f
private const val ROW_H = 92f
private const val PICKER_TOP = 300f
private const val DIALOG_TOP = 206f
private const val BACKUP_NAME = "MindMe-backup-2026-11-28.zip"

private class BWay(val t: Float, val p: Offset, val a: Float)

private val B_START = Offset(330f, 480f)
private val B_EXPORT = Offset(150f, Y_GROUP + ROW_H * 1.5f)
private val B_SAVE = Offset(331f, PICKER_TOP + 369f)
private val B_OK = Offset(205f, DIALOG_TOP + 242f)
private val B_RESTORE = Offset(150f, Y_GROUP + ROW_H * 2.5f)
private val B_FILE = Offset(150f, PICKER_TOP + 166f)
private val B_AWAY = Offset(240f, 600f)

private val B_WAYS = listOf(
    BWay(100f, B_START, 0f), BWay(300f, B_START, 1f), BWay(1000f, B_EXPORT, 1f), BWay(1400f, B_EXPORT, 1f),
    BWay(2700f, B_SAVE, 1f), BWay(3300f, B_SAVE, 1f), BWay(4700f, B_OK, 1f), BWay(5300f, B_OK, 1f), BWay(5600f, B_AWAY, 0f),
    BWay(8900f, B_START, 0f), BWay(9100f, B_START, 1f), BWay(9900f, B_RESTORE, 1f), BWay(10400f, B_RESTORE, 1f),
    BWay(11600f, B_FILE, 1f), BWay(12200f, B_FILE, 1f), BWay(13800f, B_OK, 1f), BWay(14300f, B_OK, 1f), BWay(14700f, B_AWAY, 0f),
)

/** Taps: export, save, OK, restore, the file, OK. */
private val B_PRESSES = listOf(1100f, 3000f, 5000f, 10100f, 11850f, 14100f)

/** Height the camera looks at, over time. */
private val B_CAMERA = listOf(
    0f to 277f, 1300f to 277f, 2100f to 500f, 3300f to 500f, 4000f to 360f, 8500f to 360f, 9000f to 277f, 10300f to 277f,
    11100f to 500f, 12100f to 500f, 12800f to 360f, 14300f to 360f, 15000f to 277f,
)

/** Finger position and opacity at [t]. */
private fun backupFinger(t: Float): Pair<Offset, Float> {
    if (t <= B_WAYS.first().t) return B_WAYS.first().p to B_WAYS.first().a
    for (k in 1 until B_WAYS.size) {
        if (t <= B_WAYS[k].t) {
            val a = B_WAYS[k - 1]
            val b = B_WAYS[k]
            val e = Ease.transform(seg(t, a.t, b.t - a.t))
            return lerp(a.p, b.p, e) to (a.a + (b.a - a.a) * e)
        }
    }
    return B_WAYS.last().p to B_WAYS.last().a
}

private fun backupPress(t: Float): Float =
    B_PRESSES.sumOf { (seg(t, it, 150f) - seg(t, it + 150f, 150f)).toDouble() }.toFloat().coerceIn(0f, 1f)

private fun backupLook(t: Float): Float {
    val next = B_CAMERA.indexOfFirst { t <= it.first }
    if (next == 0) return B_CAMERA[0].second
    if (next < 0) return B_CAMERA.last().second
    val (t0, y0) = B_CAMERA[next - 1]
    val (t1, y1) = B_CAMERA[next]
    return y0 + (y1 - y0) * Ease.transform(seg(t, t0, t1 - t0))
}

private fun savePicker(t: Float) = Ease.transform(seg(t, 1300f, 400f)) * (1f - Ease.transform(seg(t, 3150f, 300f)))
private fun openPicker(t: Float) = Ease.transform(seg(t, 10300f, 400f)) * (1f - Ease.transform(seg(t, 12050f, 300f)))
private fun savedDialog(t: Float) = Ease.transform(seg(t, 3500f, 250f)) * (1f - Ease.transform(seg(t, 5200f, 200f)))
private fun restoredDialog(t: Float) = Ease.transform(seg(t, 12450f, 250f)) * (1f - Ease.transform(seg(t, 14250f, 200f)))

@Composable
fun BackupAnimation(modifier: Modifier = Modifier) {
    val c = Neo.colors
    val loop = rememberInfiniteTransition(label = "backupGuideLoop")
    val clock: State<Float> = loop.animateFloat(
        initialValue = 0f,
        targetValue = BK_LOOP_MS,
        animationSpec = infiniteRepeatable(tween(BK_LOOP_MS.toInt(), easing = LinearEasing), RepeatMode.Restart),
        label = "backupGuideClock",
    )
    val frame = RoundedCornerShape(20.dp)

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val sc = maxWidth.value / BK_W
        Box(
            Modifier
                .fillMaxWidth()
                .height(Dp(BK_VIEW_H * sc))
                .neoSurface(fill = c.background, shape = frame, shadowOffset = Dp.Hairline, borderWidth = 2.dp)
                .clip(frame),
        ) {
            Box(
                Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .size(BK_W.dp, BK_H.dp)
                    .graphicsLayer {
                        val t = clock.value
                        scaleX = sc
                        scaleY = sc
                        transformOrigin = TransformOrigin(0f, 0f)
                        alpha = seg(t, 0f, 300f) * (1f - seg(t, BK_LOOP_MS - 400f, 400f))
                    },
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationY = (BK_VIEW_H / 2f - backupLook(clock.value)).coerceIn(BK_VIEW_H - BK_H, -BK_TOP) * density
                        },
                ) {
                    DemoSettings(
                        exportPressed = { seg(clock.value, 1100f, 100f) - seg(clock.value, 1400f, 200f) },
                        restorePressed = { seg(clock.value, 10100f, 100f) - seg(clock.value, 10400f, 200f) },
                    )
                    Scrim(0.32f) { maxOf(savePicker(clock.value), openPicker(clock.value)) }
                    FileChooser({ savePicker(clock.value) }) {
                        ChooserRow(Icons.Outlined.Image, "photo.jpg", 68f)
                        ChooserRow(Icons.Outlined.Description, "notes.pdf", 136f)
                        Box(
                            Modifier.offset(20.dp, 276.dp).size(371.dp, 52.dp).clip(RoundedCornerShape(12.dp))
                                .background(c.surface).border(1.5.dp, c.inkMuted, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) { Text(BACKUP_NAME, style = MaterialTheme.typography.bodyMedium, color = c.ink, maxLines = 1) }
                        Box(
                            Modifier.offset(271.dp, 346.dp).size(120.dp, 46.dp).clip(RoundedCornerShape(50)).background(c.ink),
                            contentAlignment = Alignment.Center,
                        ) { Text(s(R.string.save), style = MaterialTheme.typography.labelLarge, color = c.surface) }
                    }
                    val picked by remember { derivedStateOf { clock.value >= 11850f } }
                    FileChooser({ openPicker(clock.value) }) {
                        ChooserRow(Icons.Outlined.Image, "photo.jpg", 68f)
                        ChooserRow(Icons.Outlined.FolderZip, BACKUP_NAME, 136f, if (picked) Color(0xFFDFE6FF) else null)
                        ChooserRow(Icons.Outlined.Description, "notes.pdf", 204f)
                    }
                    Travel(clock)
                    Scrim(0.5f) { maxOf(savedDialog(clock.value), restoredDialog(clock.value)) }
                    Result({ savedDialog(clock.value) }, s(R.string.backup_saved), s(R.string.backup_counts, 6, 48, 12))
                    Result({ restoredDialog(clock.value) }, s(R.string.backup_restored), s(R.string.restore_counts, 6, 48, 0))

                    // Order from the top: finger, contact circle, page.
                    Box(
                        Modifier
                            .offset {
                                val p = backupFinger(clock.value).first
                                IntOffset(((p.x - 26f) * density).roundToInt(), ((p.y - 26f) * density).roundToInt())
                            }
                            .size(52.dp)
                            .graphicsLayer {
                                val t = clock.value
                                val p = backupPress(t)
                                scaleX = p
                                scaleY = p
                                alpha = backupFinger(t).second
                            }
                            .background(Color.White.copy(alpha = 0.4f), CircleShape)
                            .border(2.dp, Color(0xFF111111).copy(alpha = 0.55f), CircleShape),
                    )
                    Finger(
                        Modifier
                            .offset {
                                val p = backupFinger(clock.value).first
                                IntOffset(((p.x - 39f) * density).roundToInt(), ((p.y - 12f) * density).roundToInt())
                            }
                            .size(78.dp, 170.dp)
                            .graphicsLayer {
                                val t = clock.value
                                val press = backupPress(t)
                                transformOrigin = TransformOrigin(39f / 78f, 12f / 170f)
                                rotationZ = -20f
                                scaleX = 1f - 0.07f * press
                                scaleY = 1f - 0.07f * press
                                alpha = backupFinger(t).second
                            },
                    )

                    Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
                }
            }
        }
    }
}

/** A dimming layer whose strength follows [amount]. */
@Composable
private fun Scrim(strength: Float, amount: () -> Float) {
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = strength * amount() }.background(Color.Black))
}

/** The settings screen with its data section; a row greys for a moment when it is tapped. */
@Composable
internal fun DemoSettings(
    cloudPressed: () -> Float = { 0f },
    exportPressed: () -> Float = { 0f },
    restorePressed: () -> Float = { 0f },
) {
    val c = Neo.colors
    Box(Modifier.fillMaxSize().background(c.background)) {
        Box(Modifier.offset(20.dp, 53.dp)) { NeoIconButton(Icons.AutoMirrored.Filled.ArrowBack, null, onClick = {}) }
        Text(
            s(R.string.settings),
            style = MaterialTheme.typography.titleLarge,
            color = c.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().offset(y = 62.dp),
        )
        SectionLabel(s(R.string.data_and_storage), Modifier.offset(20.dp, 136.dp))
        NeoCard(Modifier.offset(20.dp, Y_GROUP.dp).size(371.dp, (ROW_H * 3 + 4f).dp)) {
            Column(Modifier.fillMaxSize()) {
                SettingsSlot(Icons.Outlined.Cloud, s(R.string.cloud_sync), s(R.string.keep_your_library_in_your_google_drive), cloudPressed)
                SettingsSlot(Icons.Outlined.FileUpload, s(R.string.export_backup), s(R.string.save_everything_to_a_file_you_can_keep), exportPressed)
                SettingsSlot(Icons.Outlined.FileDownload, s(R.string.restore_backup), s(R.string.add_what_a_backup_file_holds_nothing_is), restorePressed)
            }
        }
        SectionLabel(s(R.string.support), Modifier.offset(20.dp, 462.dp))
        NeoCard(Modifier.offset(20.dp, 488.dp).size(371.dp, (ROW_H + 4f).dp)) {
            SettingsSlot(Icons.Outlined.MenuBook, s(R.string.how_to), s(R.string.quick_guides_for_getting_more_from_the)) { 0f }
        }
    }
}

/** One settings row at a fixed height, so the finger knows where it is. */
@Composable
private fun SettingsSlot(icon: ImageVector, title: String, subtitle: String, pressed: () -> Float) {
    val c = Neo.colors
    Box(Modifier.fillMaxWidth().height(ROW_H.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = 0.07f * pressed().coerceIn(0f, 1f) }.background(c.ink))
        SettingsRow(
            icon, title, subtitle, onClick = {},
            trailing = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.inkMuted) },
        )
    }
}

/** A generic stand-in for the phone's file chooser, coming up from the bottom. */
@Composable
private fun FileChooser(up: () -> Float, content: @Composable () -> Unit) {
    val c = Neo.colors
    Box(
        Modifier
            .offset(y = PICKER_TOP.dp)
            .size(BK_W.dp, 460.dp)
            .graphicsLayer {
                val shown = up()
                translationY = 460f * (1f - shown) * density
                alpha = if (shown > 0f) 1f else 0f
            }
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(c.surfaceMuted),
    ) {
        Row(Modifier.offset(24.dp, 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.Folder, null, tint = c.ink)
            Text(s(R.string.demo_downloads), style = MaterialTheme.typography.titleMedium, color = c.ink)
        }
        content()
    }
}

@Composable
private fun ChooserRow(icon: ImageVector, name: String, y: Float, fill: Color? = null) {
    val c = Neo.colors
    Row(
        Modifier.offset(20.dp, y.dp).size(371.dp, 60.dp).clip(RoundedCornerShape(14.dp)).background(fill ?: c.surface).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, null, tint = c.inkMuted, modifier = Modifier.size(26.dp))
        Text(name, style = MaterialTheme.typography.bodyMedium, color = if (fill != null) Color(0xFF111111) else c.ink, maxLines = 1)
    }
}

/** The backup file appears, then moves to the new phone. */
@Composable
private fun Travel(clock: State<Float>) {
    val c = Neo.colors
    fun shown(t: Float) = seg(t, 5450f, 350f) * (1f - seg(t, 8550f, 350f))
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = shown(clock.value) }
            .background(c.background),
    ) {
        val arrived by remember { derivedStateOf { clock.value >= 7900f } }
        Device(Icons.Outlined.Laptop, s(R.string.demo_computer), 20f, c.surface)
        Device(Icons.Outlined.Cloud, s(R.string.demo_cloud), 148f, c.surface)
        Device(
            Icons.Outlined.Smartphone,
            s(R.string.demo_new_phone),
            276f,
            if (arrived) c.accent else c.surface,
            Modifier.graphicsLayer {
                val t = clock.value
                val hit = 1f + 0.14f * (seg(t, 7850f, 200f) - seg(t, 8300f, 200f))
                scaleX = hit
                scaleY = hit
            },
        )
        Column(
            Modifier
                .offset(145.dp, 210.dp)
                .size(120.dp, 140.dp)
                .graphicsLayer {
                    val t = clock.value
                    val born = Burst.transform(seg(t, 5700f, 500f))
                    val go = Ease.transform(seg(t, 7000f, 900f))
                    translationX = 128f * go * density
                    translationY = 180f * go * density
                    val size = born * (1f - 0.62f * go)
                    scaleX = size
                    scaleY = size
                    alpha = 1f - seg(t, 7850f, 200f)
                }
                .neoSurface(fill = c.accent, shape = RoundedCornerShape(20.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Outlined.FolderZip, null, tint = c.onAccent, modifier = Modifier.size(62.dp))
            Text(".zip", style = MaterialTheme.typography.titleLarge, color = c.onAccent)
        }
    }
}

/** A place the file can go: a rounded tile with its name below. */
@Composable
internal fun Device(icon: ImageVector, label: String, x: Float, fill: Color, modifier: Modifier = Modifier, y: Float = 420f) {
    val c = Neo.colors
    Column(
        Modifier.offset(x.dp, y.dp).width(115.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier.size(84.dp).neoSurface(fill = fill, shape = RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = if (fill == c.accent) c.onAccent else c.ink, modifier = Modifier.size(44.dp)) }
        Text(label, style = MaterialTheme.typography.labelLarge, color = c.ink, textAlign = TextAlign.Center, maxLines = 1)
    }
}

/** The result window, drawn like the app's dialog. */
@Composable
private fun Result(shown: () -> Float, title: String, message: String) {
    val c = Neo.colors
    NeoCard(
        modifier = Modifier
            .offset(32.dp, DIALOG_TOP.dp)
            .size(347.dp, 294.dp)
            .graphicsLayer {
                val v = shown()
                alpha = v
                scaleX = 0.8f + 0.2f * v
                scaleY = 0.8f + 0.2f * v
            },
        shape = RoundedCornerShape(20.dp),
    ) {
        Box(Modifier.fillMaxSize()) {
            Icon(Icons.Outlined.CheckCircle, null, tint = NeoPalette.Green, modifier = Modifier.align(Alignment.TopCenter).padding(top = 24.dp).size(56.dp))
            Text(title, style = MaterialTheme.typography.headlineMedium, color = c.ink, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.fillMaxWidth().offset(y = 90.dp))
            Text(
                message,
                style = MaterialTheme.typography.bodyLarge,
                color = c.inkMuted,
                textAlign = TextAlign.Center,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().offset(y = 132.dp).padding(horizontal = 24.dp),
            )
            NeoButton(onClick = {}, modifier = Modifier.offset(24.dp, 216.dp).width(295.dp)) {
                Text(s(R.string.ok), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
