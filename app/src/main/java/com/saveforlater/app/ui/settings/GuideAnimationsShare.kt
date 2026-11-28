package com.saveforlater.app.ui.settings

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Message
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Share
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.saveforlater.app.R
import com.saveforlater.app.data.CollectionEntity
import com.saveforlater.app.data.Repository
import com.saveforlater.app.ui.components.CollectionPicker
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoShapeSheet
import com.saveforlater.app.ui.components.neoSurface
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.ui.theme.NeoPalette
import com.saveforlater.app.util.s
import kotlin.math.roundToInt

/*
 * Saving from another app: its Share button, the phone's share menu, then the app's own sheet where a collection is
 * picked, the link pinned and saved. The other app and the share menu are generic drawings (they differ from phone to
 * phone); the sheet is built from the app's pieces. Same rules as the other guides: 411 x 490, the view follows the finger.
 */

private const val SH_LOOP_MS = 10600f
private const val SH_W = 411f
private const val SH_H = 740f
private const val SH_VIEW_H = 490f
private const val SH_TOP = 32f
private const val SYSTEM_TOP = 440f
private const val APP_TOP = 330f

private class SWay(val t: Float, val p: Offset, val a: Float)

private val S_START = Offset(330f, 480f)
private val S_SHARE = Offset(365f, 79f)
private val S_APP = Offset(251f, SYSTEM_TOP + 112f)
private val S_COLLECTION = Offset(105f, APP_TOP + 238f)
private val S_PIN = Offset(40f, APP_TOP + 130f)
private val S_SAVE = Offset(205f, APP_TOP + 360f)

private val S_WAYS = listOf(
    SWay(100f, S_START, 0f), SWay(300f, S_START, 1f), SWay(600f, S_START, 1f), SWay(1600f, S_SHARE, 1f),
    SWay(2100f, S_SHARE, 1f), SWay(3200f, S_APP, 1f), SWay(3800f, S_APP, 1f), SWay(4900f, S_COLLECTION, 1f),
    SWay(5300f, S_COLLECTION, 1f), SWay(6200f, S_PIN, 1f), SWay(6600f, S_PIN, 1f), SWay(7600f, S_SAVE, 1f),
    SWay(8000f, S_SAVE, 1f), SWay(8600f, Offset(250f, 760f), 0f),
)

/** Taps: share, the app, the collection, the pin, save. */
private val S_PRESSES = listOf(1700f to 1850f, 3350f to 3500f, 5000f to 5150f, 6300f to 6450f, 7700f to 7850f)

private class SShot(val t: Float, val zoom: Float, val x: Float, val y: Float)

private val S_CAMERA = listOf(
    SShot(0f, 1f, 205f, 277f), SShot(2100f, 1f, 205f, 277f), SShot(2900f, 1f, 205f, 560f), SShot(3900f, 1f, 205f, 560f),
    SShot(4700f, 1.08f, 205f, 560f), SShot(5400f, 1.08f, 205f, 560f), SShot(6100f, 1.08f, 205f, 520f), SShot(6600f, 1.08f, 205f, 520f),
    SShot(7400f, 1f, 205f, 600f), SShot(8300f, 1f, 205f, 600f), SShot(9100f, 1f, 205f, 277f),
)

/** Finger position and opacity at [t]. */
private fun shareFinger(t: Float): Pair<Offset, Float> {
    if (t <= S_WAYS.first().t) return S_WAYS.first().p to S_WAYS.first().a
    for (k in 1 until S_WAYS.size) {
        if (t <= S_WAYS[k].t) {
            val a = S_WAYS[k - 1]
            val b = S_WAYS[k]
            val e = Ease.transform(seg(t, a.t, b.t - a.t))
            return lerp(a.p, b.p, e) to (a.a + (b.a - a.a) * e)
        }
    }
    return S_WAYS.last().p to S_WAYS.last().a
}

private fun sharePress(t: Float): Float =
    S_PRESSES.sumOf { (seg(t, it.first, 150f) - seg(t, it.second, 150f)).toDouble() }.toFloat().coerceIn(0f, 1f)

private fun shareShot(t: Float): Pair<Float, Offset> {
    val next = S_CAMERA.indexOfFirst { t <= it.t }
    if (next == 0) return S_CAMERA[0].zoom to Offset(S_CAMERA[0].x, S_CAMERA[0].y)
    if (next < 0) return S_CAMERA.last().zoom to Offset(S_CAMERA.last().x, S_CAMERA.last().y)
    val a = S_CAMERA[next - 1]
    val b = S_CAMERA[next]
    val e = Ease.transform(seg(t, a.t, b.t - a.t))
    return (a.zoom + (b.zoom - a.zoom) * e) to lerp(Offset(a.x, a.y), Offset(b.x, b.y), e)
}

private fun systemUp(t: Float) = Ease.transform(seg(t, 1900f, 400f)) * (1f - Ease.transform(seg(t, 3550f, 300f)))
private fun appUp(t: Float) = Ease.transform(seg(t, 3750f, 400f)) * (1f - Ease.transform(seg(t, 7950f, 400f)))

@Composable
fun ShareSaveAnimation(modifier: Modifier = Modifier) {
    val c = Neo.colors
    val loop = rememberInfiniteTransition(label = "shareGuideLoop")
    val clock: State<Float> = loop.animateFloat(
        initialValue = 0f,
        targetValue = SH_LOOP_MS,
        animationSpec = infiniteRepeatable(tween(SH_LOOP_MS.toInt(), easing = LinearEasing), RepeatMode.Restart),
        label = "shareGuideClock",
    )
    val frame = RoundedCornerShape(20.dp)

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val sc = maxWidth.value / SH_W
        Box(
            Modifier
                .fillMaxWidth()
                .height(Dp(SH_VIEW_H * sc))
                .neoSurface(fill = c.background, shape = frame, shadowOffset = Dp.Hairline, borderWidth = 2.dp)
                .clip(frame),
        ) {
            Box(
                Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .size(SH_W.dp, SH_H.dp)
                    .graphicsLayer {
                        val t = clock.value
                        scaleX = sc
                        scaleY = sc
                        transformOrigin = TransformOrigin(0f, 0f)
                        alpha = seg(t, 0f, 300f) * (1f - seg(t, SH_LOOP_MS - 400f, 400f))
                    },
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val (z, look) = shareShot(clock.value)
                            val tx = (SH_W / 2f - z * look.x).coerceIn(SH_W * (1f - z), 0f)
                            val ty = (SH_VIEW_H / 2f - z * look.y).coerceIn(SH_VIEW_H - z * SH_H, -z * SH_TOP)
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = z
                            scaleY = z
                            translationX = tx * density
                            translationY = ty * density
                        },
                ) {
                    OtherApp()
                    // One dimming for both sheets, so it does not blink while one replaces the other.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer { val t = clock.value; alpha = 0.32f * maxOf(systemUp(t), appUp(t)) }
                            .background(Color.Black),
                    )
                    SystemShareMenu(clock, up = ::systemUp, pressedAt = 3350f)
                    SaveSheet(clock)

                    // Order from the top: finger, contact circle, page.
                    Box(
                        Modifier
                            .offset {
                                val p = shareFinger(clock.value).first
                                IntOffset(((p.x - 26f) * density).roundToInt(), ((p.y - 26f) * density).roundToInt())
                            }
                            .size(52.dp)
                            .graphicsLayer {
                                val t = clock.value
                                val p = sharePress(t)
                                scaleX = p
                                scaleY = p
                                alpha = shareFinger(t).second
                            }
                            .background(Color.White.copy(alpha = 0.4f), CircleShape)
                            .border(2.dp, Color(0xFF111111).copy(alpha = 0.55f), CircleShape),
                    )
                    Finger(
                        Modifier
                            .offset {
                                val p = shareFinger(clock.value).first
                                IntOffset(((p.x - 39f) * density).roundToInt(), ((p.y - 12f) * density).roundToInt())
                            }
                            .size(78.dp, 170.dp)
                            .graphicsLayer {
                                val t = clock.value
                                val press = sharePress(t)
                                transformOrigin = TransformOrigin(39f / 78f, 12f / 170f)
                                rotationZ = -20f
                                scaleX = 1f - 0.07f * press
                                scaleY = 1f - 0.07f * press
                                alpha = shareFinger(t).second
                            },
                    )

                    Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
                }
            }
        }
    }
}

/** A made-up web page in another app, with its share button top right. */
@Composable
private fun OtherApp() {
    val c = Neo.colors
    Box(Modifier.fillMaxSize().background(c.surface)) {
        Row(
            Modifier.offset(20.dp, 55.dp).size(307.dp, 48.dp).clip(RoundedCornerShape(50)).background(c.surfaceMuted).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Outlined.Lock, null, tint = c.inkMuted, modifier = Modifier.size(18.dp))
            Text("foodguide.example", style = MaterialTheme.typography.bodyMedium, color = c.ink)
        }
        Box(Modifier.offset(341.dp, 55.dp).size(48.dp), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Share, null, tint = c.ink, modifier = Modifier.size(28.dp))
        }
        Box(
            Modifier.offset(20.dp, 128.dp).size(371.dp, 220.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFFC0DD97)),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Outlined.Restaurant, null, tint = Color(0xFF111111), modifier = Modifier.size(92.dp)) }
        Text(
            s(R.string.demo_save_food),
            style = MaterialTheme.typography.headlineMedium,
            color = c.ink,
            maxLines = 2,
            modifier = Modifier.offset(20.dp, 370.dp).width(300.dp),
        )
        // Lines standing for the text of the page.
        listOf(458 to 371, 484 to 340, 510 to 360, 536 to 250, 584 to 360, 610 to 371, 636 to 300, 662 to 200).forEach { (y, w) ->
            Box(Modifier.offset(20.dp, y.dp).size(w.dp, 12.dp).clip(RoundedCornerShape(50)).background(c.surfaceMuted))
        }
    }
}

/** A generic stand-in for the phone's share menu. */
@Composable
internal fun SystemShareMenu(clock: State<Float>, up: (Float) -> Float, pressedAt: Float) {
    val c = Neo.colors
    Box(
        Modifier
            .offset(y = SYSTEM_TOP.dp)
            .size(SH_W.dp, 320.dp)
            .graphicsLayer {
                val shown = up(clock.value)
                translationY = 320f * (1f - shown) * density
                alpha = if (shown > 0f) 1f else 0f
            }
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(c.surfaceMuted),
    ) {
        Box(Modifier.align(Alignment.TopCenter).padding(top = 12.dp).size(36.dp, 4.dp).clip(RoundedCornerShape(50)).background(c.inkMuted.copy(alpha = 0.4f)))
        Text(s(R.string.share_with), style = MaterialTheme.typography.titleMedium, color = c.ink, modifier = Modifier.offset(24.dp, 34.dp))
        Target(s(R.string.messages), 28) { Icon(Icons.AutoMirrored.Outlined.Message, null, tint = c.ink, modifier = Modifier.size(26.dp)) }
        Target(s(R.string.notes), 120) { Icon(Icons.Outlined.Description, null, tint = c.ink, modifier = Modifier.size(26.dp)) }
        Target(
            s(R.string.app_name),
            211,
            fill = colorResource(R.color.ic_launcher_background),
            // The cream tile gets a faint edge, or it would melt into the menu behind it.
            modifier = Modifier
                .graphicsLayer {
                    val t = clock.value
                    val press = seg(t, pressedAt, 150f) - seg(t, pressedAt + 150f, 150f)
                    scaleX = 1f - 0.1f * press
                    scaleY = 1f - 0.1f * press
                }
                .border(1.dp, Color(0xFFD9D4C8), RoundedCornerShape(18.dp)),
        ) {
            // The launcher icon as the phone shows it: the middle two thirds of the adaptive icon.
            Image(painterResource(R.drawable.ic_launcher_foreground), null, modifier = Modifier.requiredSize(84.dp))
        }
        Target(s(R.string.more), 303) { Icon(Icons.Outlined.MoreHoriz, null, tint = c.ink, modifier = Modifier.size(26.dp)) }
    }
}

/** One app of the share menu: a rounded square with its name below. */
@Composable
private fun Target(label: String, x: Int, modifier: Modifier = Modifier, fill: Color = Neo.colors.surface, icon: @Composable () -> Unit) {
    Column(
        Modifier.offset(x.dp, 84.dp).width(80.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(fill), contentAlignment = Alignment.Center) { icon() }
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Neo.colors.ink, textAlign = TextAlign.Center, maxLines = 1)
    }
}

private fun demoCollection(id: String, name: String, color: Color, icon: String) = CollectionEntity(
    id = id, name = name, color = color.toArgb(), icon = icon,
    parentId = null, isPinned = false, isPrivate = false, isSystem = false, sortOrder = 0, createdAt = 0, updatedAt = 0,
)

/** The collections the made-up library of the sharing guides offers. */
@Composable
internal fun demoShareCollections(): List<CollectionEntity> = listOf(
    demoCollection(Repository.UNSORTED_ID, s(R.string.unsorted), NeoPalette.Collection[8], "folder"),
    demoCollection("travel", s(R.string.demo_travel), NeoPalette.Orange, "plane"),
    demoCollection("recipes", s(R.string.demo_recipes), NeoPalette.Collection[2], "restaurant"),
    demoCollection("sport", s(R.string.demo_sport), NeoPalette.Collection[12], "bike"),
    demoCollection("films", s(R.string.demo_films), NeoPalette.Collection[13], "film"),
    demoCollection("ideas", s(R.string.demo_ideas), NeoPalette.Collection[18], "idea"),
)

/** The app's sheet, laid out as the real one: collection picked, link pinned, then saved. */
@Composable
private fun SaveSheet(clock: State<Float>) {
    val c = Neo.colors
    val picked by remember { derivedStateOf { clock.value >= 5100f } }
    val pinned by remember { derivedStateOf { clock.value >= 6400f } }
    val collections = demoShareCollections()
    val selected = collections[if (picked) 2 else 0]
    val height = SH_H - APP_TOP + 40f

    Box(
        Modifier
            .offset(y = APP_TOP.dp)
            .size(SH_W.dp, height.dp)
            .graphicsLayer {
                val up = appUp(clock.value)
                translationY = height * (1f - up) * density
                alpha = if (up > 0f) 1f else 0f
            }
            .clip(NeoShapeSheet)
            .background(c.surface),
    ) {
        Box(Modifier.align(Alignment.TopCenter).padding(top = 12.dp).size(48.dp, 5.dp).clip(RoundedCornerShape(50)).background(c.ink))
        Text(s(R.string.save_to_saveforlater), style = MaterialTheme.typography.headlineMedium, color = c.ink, modifier = Modifier.offset(24.dp, 28.dp))
        Text("https://foodguide.example/street-food", style = MaterialTheme.typography.bodyMedium, color = c.inkMuted, modifier = Modifier.offset(24.dp, 75.dp))
        Row(
            Modifier.offset(24.dp, 114.dp).height(32.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin, null, tint = if (pinned) c.ink else c.inkMuted)
            Text(
                s(R.string.pin_this, s(R.string.noun_link)),
                style = MaterialTheme.typography.titleMedium,
                color = if (pinned) c.ink else c.inkMuted,
            )
        }
        CollectionPicker(collections, onPick = {}, selectedId = selected.id, modifier = Modifier.offset(24.dp, 154.dp).width(363.dp))
        NeoButton(onClick = {}, modifier = Modifier.offset(24.dp, 336.dp).width(363.dp)) {
            Text(s(R.string.save_to_collection, selected.name), style = MaterialTheme.typography.labelLarge)
        }
    }
}
