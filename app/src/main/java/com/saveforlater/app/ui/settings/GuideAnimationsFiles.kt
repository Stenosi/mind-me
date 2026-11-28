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
import androidx.compose.material.icons.automirrored.outlined.DirectionsBike
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.WbSunny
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.saveforlater.app.R
import com.saveforlater.app.ui.components.CollectionPicker
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoShapeSheet
import com.saveforlater.app.ui.components.PlayBadge
import com.saveforlater.app.ui.components.neoSurface
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.ui.theme.NeoPalette
import com.saveforlater.app.util.plural
import com.saveforlater.app.util.s
import kotlin.math.roundToInt

/*
 * Saving photos, videos and files: select them in another app (a generic gallery), share them, then pick a collection in
 * the app's sheet. The gallery and the share menu are generic drawings; the sheet is built from the app's pieces. Same
 * rules as the other guides: 411 x 490, and the view follows the finger.
 */

private const val FL_LOOP_MS = 11800f
private const val FL_W = 411f
private const val FL_H = 740f
private const val FL_VIEW_H = 490f
private const val FL_TOP = 32f
private const val FL_SHEET_TOP = 140f

/** Gallery: three columns of square pictures. */
private const val CELL = 126.3f
private fun cellAt(i: Int) = Offset(8f + (i % 3) * 134.35f, 120f + (i / 3) * 134.35f)

/** The two things picked: a photo and a video. */
private const val PHOTO = 0
private const val VIDEO = 4

private class FWay(val t: Float, val p: Offset, val a: Float)

private val F_START = Offset(350f, 500f)
private val F_PHOTO = cellAt(PHOTO) + Offset(63f, 63f)
private val F_VIDEO = cellAt(VIDEO) + Offset(63f, 64f)
private val F_SHARE = Offset(80f, 690f)
private val F_APP = Offset(251f, 552f)
private val F_COLLECTION = Offset(297f, FL_SHEET_TOP + 370f)
private val F_SAVE = Offset(205f, FL_SHEET_TOP + 550f)

private val F_WAYS = listOf(
    FWay(100f, F_START, 0f), FWay(300f, F_START, 1f), FWay(1200f, F_PHOTO, 1f), FWay(2100f, F_PHOTO, 1f),
    FWay(2900f, F_VIDEO, 1f), FWay(3300f, F_VIDEO, 1f), FWay(4100f, F_SHARE, 1f), FWay(4500f, F_SHARE, 1f),
    FWay(5600f, F_APP, 1f), FWay(6300f, F_APP, 1f), FWay(7600f, F_COLLECTION, 1f), FWay(8100f, F_COLLECTION, 1f),
    FWay(8900f, F_SAVE, 1f), FWay(9300f, F_SAVE, 1f), FWay(9900f, Offset(260f, 760f), 0f),
)

/** A long press on the photo, then taps: video, share, the app, the collection, save. */
private val F_PRESSES = listOf(1300f to 2000f, 3000f to 3150f, 4250f to 4400f, 5800f to 5950f, 7900f to 8050f, 9100f to 9250f)

private class FShot(val t: Float, val y: Float)

/** The camera never zooms here: it only moves up and down to what the finger is working on. */
private val F_CAMERA = listOf(
    FShot(0f, 277f), FShot(3300f, 277f), FShot(4000f, 600f), FShot(6200f, 600f), FShot(7000f, 410f), FShot(8100f, 410f),
    FShot(8800f, 600f), FShot(9700f, 600f), FShot(10500f, 277f),
)

/** Finger position and opacity at [t]. */
private fun filesFinger(t: Float): Pair<Offset, Float> {
    if (t <= F_WAYS.first().t) return F_WAYS.first().p to F_WAYS.first().a
    for (k in 1 until F_WAYS.size) {
        if (t <= F_WAYS[k].t) {
            val a = F_WAYS[k - 1]
            val b = F_WAYS[k]
            val e = Ease.transform(seg(t, a.t, b.t - a.t))
            return lerp(a.p, b.p, e) to (a.a + (b.a - a.a) * e)
        }
    }
    return F_WAYS.last().p to F_WAYS.last().a
}

private fun filesPress(t: Float): Float =
    F_PRESSES.sumOf { (seg(t, it.first, 150f) - seg(t, it.second, 150f)).toDouble() }.toFloat().coerceIn(0f, 1f)

private fun filesLook(t: Float): Float {
    val next = F_CAMERA.indexOfFirst { t <= it.t }
    if (next == 0) return F_CAMERA[0].y
    if (next < 0) return F_CAMERA.last().y
    val a = F_CAMERA[next - 1]
    val b = F_CAMERA[next]
    return a.y + (b.y - a.y) * Ease.transform(seg(t, a.t, b.t - a.t))
}

private fun filesMenuUp(t: Float) = Ease.transform(seg(t, 4400f, 400f)) * (1f - Ease.transform(seg(t, 6000f, 300f)))
private fun filesSheetUp(t: Float) = Ease.transform(seg(t, 6200f, 400f)) * (1f - Ease.transform(seg(t, 9350f, 400f)))

@Composable
fun SaveFilesAnimation(modifier: Modifier = Modifier) {
    val c = Neo.colors
    val loop = rememberInfiniteTransition(label = "filesGuideLoop")
    val clock: State<Float> = loop.animateFloat(
        initialValue = 0f,
        targetValue = FL_LOOP_MS,
        animationSpec = infiniteRepeatable(tween(FL_LOOP_MS.toInt(), easing = LinearEasing), RepeatMode.Restart),
        label = "filesGuideClock",
    )
    val frame = RoundedCornerShape(20.dp)

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val sc = maxWidth.value / FL_W
        Box(
            Modifier
                .fillMaxWidth()
                .height(Dp(FL_VIEW_H * sc))
                .neoSurface(fill = c.background, shape = frame, shadowOffset = Dp.Hairline, borderWidth = 2.dp)
                .clip(frame),
        ) {
            Box(
                Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .size(FL_W.dp, FL_H.dp)
                    .graphicsLayer {
                        val t = clock.value
                        scaleX = sc
                        scaleY = sc
                        transformOrigin = TransformOrigin(0f, 0f)
                        alpha = seg(t, 0f, 300f) * (1f - seg(t, FL_LOOP_MS - 400f, 400f))
                    },
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationY = (FL_VIEW_H / 2f - filesLook(clock.value)).coerceIn(FL_VIEW_H - FL_H, -FL_TOP) * density
                        },
                ) {
                    Gallery(clock)
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer { val t = clock.value; alpha = 0.32f * maxOf(filesMenuUp(t), filesSheetUp(t)) }
                            .background(Color.Black),
                    )
                    SystemShareMenu(clock, up = ::filesMenuUp, pressedAt = 5800f)
                    FilesSheet(clock)

                    // Order from the top: finger, contact circle, page.
                    Box(
                        Modifier
                            .offset {
                                val p = filesFinger(clock.value).first
                                IntOffset(((p.x - 26f) * density).roundToInt(), ((p.y - 26f) * density).roundToInt())
                            }
                            .size(52.dp)
                            .graphicsLayer {
                                val t = clock.value
                                val p = filesPress(t)
                                scaleX = p
                                scaleY = p
                                alpha = filesFinger(t).second
                            }
                            .background(Color.White.copy(alpha = 0.4f), CircleShape)
                            .border(2.dp, Color(0xFF111111).copy(alpha = 0.55f), CircleShape),
                    )
                    Finger(
                        Modifier
                            .offset {
                                val p = filesFinger(clock.value).first
                                IntOffset(((p.x - 39f) * density).roundToInt(), ((p.y - 12f) * density).roundToInt())
                            }
                            .size(78.dp, 170.dp)
                            .graphicsLayer {
                                val t = clock.value
                                val press = filesPress(t)
                                transformOrigin = TransformOrigin(39f / 78f, 12f / 170f)
                                rotationZ = -20f
                                scaleX = 1f - 0.07f * press
                                scaleY = 1f - 0.07f * press
                                alpha = filesFinger(t).second
                            },
                    )

                    Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
                }
            }
        }
    }
}

private val PICTURES: List<Pair<Color, ImageVector>> = listOf(
    NeoPalette.Collection[1] to Icons.Outlined.Landscape,
    NeoPalette.Collection[5] to Icons.Outlined.BeachAccess,
    Color(0xFFC0DD97) to Icons.Outlined.Restaurant,
    NeoPalette.Collection[6] to Icons.AutoMirrored.Outlined.DirectionsBike,
    NeoPalette.Collection[4] to Icons.Outlined.WbSunny,
    NeoPalette.Collection[7] to Icons.Outlined.LocalFlorist,
    NeoPalette.Collection[2] to Icons.Outlined.LocalCafe,
    NeoPalette.Collection[5] to Icons.Outlined.Flight,
    NeoPalette.Collection[8] to Icons.Outlined.Apartment,
    Color(0xFFC0DD97) to Icons.Outlined.PhotoCamera,
    NeoPalette.Collection[1] to Icons.Outlined.SportsSoccer,
    NeoPalette.Collection[6] to Icons.Outlined.LibraryMusic,
)

/** A generic gallery: a long press starts the selection, a second tap adds the video, then the bar's Share is used. */
@Composable
private fun Gallery(clock: State<Float>) {
    val c = Neo.colors
    val selecting by remember { derivedStateOf { clock.value in 1700f..9500f } }
    val both by remember { derivedStateOf { clock.value >= 3100f } }
    val count = if (!selecting) 0 else if (both) 2 else 1

    Box(Modifier.fillMaxSize().background(c.surface)) {
        Text(
            if (count == 0) s(R.string.demo_gallery) else plural(R.plurals.demo_selected, count),
            style = MaterialTheme.typography.headlineMedium,
            color = c.ink,
            modifier = Modifier.offset(20.dp, 62.dp),
        )
        PICTURES.forEachIndexed { i, (color, icon) ->
            val picked = selecting && (i == PHOTO || (i == VIDEO && both))
            val at = cellAt(i)
            Box(
                Modifier
                    .offset(at.x.dp, at.y.dp)
                    .size(CELL.dp)
                    .graphicsLayer {
                        val shrink = if (picked) 0.92f else 1f
                        scaleX = shrink
                        scaleY = shrink
                    }
                    .clip(RoundedCornerShape(10.dp))
                    .background(color),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = Color(0xFF111111), modifier = Modifier.size(52.dp))
                if (i == VIDEO) PlayBadge()
                if (selecting) {
                    Box(
                        Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(if (picked) Color.White else Color.Black.copy(alpha = 0.18f))
                            .border(2.dp, if (picked) Color(0xFF111111) else Color.White, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { if (picked) Icon(Icons.Filled.Check, null, tint = Color(0xFF111111), modifier = Modifier.size(18.dp)) }
                }
            }
        }
        // The bar with the actions on what is selected slides up from the bottom.
        Row(
            Modifier
                .offset(y = 660.dp)
                .size(FL_W.dp, 80.dp)
                .graphicsLayer {
                    val t = clock.value
                    val up = Ease.transform(seg(t, 1700f, 300f)) * (1f - Ease.transform(seg(t, 9500f, 300f)))
                    translationY = 90f * (1f - up) * density
                }
                .background(c.surface)
                .border(1.dp, c.surfaceMuted),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            BarAction(Icons.Outlined.Share, s(R.string.share))
            BarAction(Icons.Outlined.DeleteOutline, s(R.string.delete))
            BarAction(Icons.Outlined.MoreHoriz, s(R.string.more))
        }
    }
}

@Composable
private fun BarAction(icon: ImageVector, label: String) {
    val c = Neo.colors
    Column(Modifier.width(110.dp).padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, null, tint = c.ink, modifier = Modifier.size(26.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = c.ink, maxLines = 1)
    }
}

/** The app's sheet for files: preview of the first picture, names, pin, collection, save. */
@Composable
private fun FilesSheet(clock: State<Float>) {
    val c = Neo.colors
    val picked by remember { derivedStateOf { clock.value >= 8000f } }
    val collections = demoShareCollections()
    val selected = collections[if (picked) 1 else 0]
    val height = FL_H - FL_SHEET_TOP + 40f

    Box(
        Modifier
            .offset(y = FL_SHEET_TOP.dp)
            .size(FL_W.dp, height.dp)
            .graphicsLayer {
                val up = filesSheetUp(clock.value)
                translationY = height * (1f - up) * density
                alpha = if (up > 0f) 1f else 0f
            }
            .clip(NeoShapeSheet)
            .background(c.surface),
    ) {
        Box(Modifier.align(Alignment.TopCenter).padding(top = 12.dp).size(48.dp, 5.dp).clip(RoundedCornerShape(50)).background(c.ink))
        Text(s(R.string.save_to_saveforlater), style = MaterialTheme.typography.headlineMedium, color = c.ink, modifier = Modifier.offset(24.dp, 28.dp))
        Box(
            Modifier
                .offset(24.dp, 74.dp)
                .size(363.dp, 180.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(PICTURES[PHOTO].first)
                .border(c.borderWidth, c.border, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) { Icon(PICTURES[PHOTO].second, null, tint = Color(0xFF111111), modifier = Modifier.size(80.dp)) }
        Text(
            plural(R.plurals.files_with_names, 2, "IMG_0412.jpg, VID_0413.mp4"),
            style = MaterialTheme.typography.bodyMedium,
            color = c.inkMuted,
            maxLines = 1,
            modifier = Modifier.offset(24.dp, 267.dp),
        )
        Row(
            Modifier.offset(24.dp, 298.dp).height(32.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Outlined.PushPin, null, tint = c.inkMuted)
            Text(s(R.string.pin_this, s(R.string.noun_file)), style = MaterialTheme.typography.titleMedium, color = c.inkMuted)
        }
        CollectionPicker(collections, onPick = {}, selectedId = selected.id, modifier = Modifier.offset(24.dp, 344.dp).width(363.dp))
        NeoButton(onClick = {}, modifier = Modifier.offset(24.dp, 526.dp).width(363.dp)) {
            Text(s(R.string.save_to_collection, selected.name), style = MaterialTheme.typography.labelLarge)
        }
    }
}
