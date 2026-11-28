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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SportsSoccer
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saveforlater.app.R
import com.saveforlater.app.ui.IconCatalog
import com.saveforlater.app.ui.components.CollectionTile
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoIconButton
import com.saveforlater.app.ui.components.NeoToggle
import com.saveforlater.app.ui.components.PrivateLockedPane
import com.saveforlater.app.ui.components.neoSurface
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.ui.theme.NeoPalette
import com.saveforlater.app.util.plural
import com.saveforlater.app.util.s
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Private collections guide: quick menu, Edit, the private switch, then opening the collection with the fingerprint.
 * Same rules as the other guides (docs/GUIDE-ANIMAZIONI.md): 411 x 490, and the view follows the finger.
 */

private const val PV_LOOP_MS = 15500f
private const val PV_W = 411f
private const val PV_H = 740f
private const val PV_VIEW_H = 490f
private const val PV_TOP = 32f
private const val PV_SHEET_TOP = 90f
private const val Y_PRIVATE_ROW = 522f
private const val Y_SAVE = 570f

/** The collection that becomes private: first tile of the home screen. */
private val PV_TILE = Offset(20f, 399f)
private val PV_CENTER = PV_TILE + Offset(TILE_W / 2f, 78f)
private val PV_SPOTS = List(4) { i ->
    val a = (i - 1.5) * 44.0 * PI / 180.0
    PV_CENTER + Offset((cos(a) * 112.0).toFloat(), (sin(a) * 112.0).toFloat())
}
private const val EDIT_SPOT = 1

/** The system's fingerprint request, drawn in a generic way, and the middle of its sensor. */
private const val PROMPT_TOP = 520f
private val PV_SENSOR = Offset(205.5f, PROMPT_TOP + 120f)

private val PV_START = Offset(370f, 505f)
private val PV_TOUCH = PV_CENTER + Offset(-30f, 14f)
private val PV_SWITCH = Offset(361f, PV_SHEET_TOP + Y_PRIVATE_ROW + 16f)
private val PV_BUTTON = Offset(205f, PV_SHEET_TOP + Y_SAVE + 24f)
private val PV_WAIT = Offset(260f, 640f)
private val PV_OPEN = PV_CENTER + Offset(-4f, 13f)

private class PWay(val t: Float, val p: Offset, val a: Float)

private val PV_WAYS = listOf(
    PWay(100f, PV_START, 0f), PWay(250f, PV_START, 1f), PWay(1050f, PV_TOUCH, 1f), PWay(2400f, PV_TOUCH, 1f),
    PWay(3200f, PV_SPOTS[EDIT_SPOT], 1f), PWay(4100f, PV_SPOTS[EDIT_SPOT], 1f), PWay(4900f, Offset(300f, 560f), 1f),
    PWay(5800f, PV_SWITCH, 1f), PWay(6300f, PV_SWITCH, 1f), PWay(7200f, PV_BUTTON, 1f), PWay(7600f, PV_BUTTON, 1f),
    PWay(8200f, PV_WAIT, 1f), PWay(8700f, PV_WAIT, 1f), PWay(9500f, PV_OPEN, 1f), PWay(9850f, PV_OPEN, 1f),
    PWay(10800f, Offset(300f, 680f), 1f), PWay(11400f, PV_SENSOR, 1f), PWay(11900f, PV_SENSOR, 1f),
    PWay(12350f, Offset(330f, 700f), 0f),
)

/** Hold for the quick menu, then taps: switch, save, collection; then the finger on the sensor. */
private val PV_PRESSES = listOf(1150f to 4100f, 5900f to 6050f, 7350f to 7500f, 9650f to 9800f, 11450f to 11850f)

private class Shot(val t: Float, val zoom: Float, val x: Float, val y: Float)

/** Where the camera looks over time: it stays on what the finger is working on. */
private val PV_CAMERA = listOf(
    Shot(0f, 1f, 205f, 277f), Shot(1150f, 1f, 205f, 277f), Shot(1950f, 1.3f, 150f, 480f), Shot(2400f, 1.3f, 150f, 480f),
    Shot(3200f, 1.3f, 195f, 455f), Shot(4300f, 1.3f, 195f, 455f), Shot(5100f, 1f, 205f, 420f), Shot(5800f, 1f, 205f, 628f),
    Shot(7600f, 1f, 205f, 660f), Shot(8200f, 1.25f, 130f, 470f), Shot(9850f, 1.25f, 130f, 470f), Shot(10250f, 1f, 205f, 277f),
    Shot(10500f, 1f, 205f, 277f), Shot(11300f, 1.2f, 205f, 560f), Shot(12650f, 1.2f, 205f, 560f), Shot(13300f, 1f, 205f, 277f),
)

/** Finger position and opacity at [t]. */
private fun pvFinger(t: Float): Pair<Offset, Float> {
    if (t <= PV_WAYS.first().t) return PV_WAYS.first().p to PV_WAYS.first().a
    for (k in 1 until PV_WAYS.size) {
        if (t <= PV_WAYS[k].t) {
            val a = PV_WAYS[k - 1]
            val b = PV_WAYS[k]
            val e = Ease.transform(seg(t, a.t, b.t - a.t))
            return lerp(a.p, b.p, e) to (a.a + (b.a - a.a) * e)
        }
    }
    return PV_WAYS.last().p to PV_WAYS.last().a
}

private fun pvPress(t: Float): Float =
    PV_PRESSES.sumOf { (seg(t, it.first, 150f) - seg(t, it.second, 150f)).toDouble() }.toFloat().coerceIn(0f, 1f)

/** Zoom and looked-at point at [t]. */
private fun pvShot(t: Float): Pair<Float, Offset> {
    val next = PV_CAMERA.indexOfFirst { t <= it.t }
    if (next == 0) return PV_CAMERA[0].zoom to Offset(PV_CAMERA[0].x, PV_CAMERA[0].y)
    if (next < 0) return PV_CAMERA.last().zoom to Offset(PV_CAMERA.last().x, PV_CAMERA.last().y)
    val a = PV_CAMERA[next - 1]
    val b = PV_CAMERA[next]
    val e = Ease.transform(seg(t, a.t, b.t - a.t))
    return (a.zoom + (b.zoom - a.zoom) * e) to lerp(Offset(a.x, a.y), Offset(b.x, b.y), e)
}

private fun pvSheetOpen(t: Float) = Ease.transform(seg(t, 4400f, 400f)) * (1f - Ease.transform(seg(t, 7650f, 400f)))
private fun promptUp(t: Float) = Ease.transform(seg(t, 10400f, 350f)) * (1f - Ease.transform(seg(t, 12650f, 350f)))

private val PRIVATE_SAVES = listOf(
    DemoSave(R.string.demo_save_insurance, "PDF", NeoPalette.Collection[5], Icons.Outlined.Shield, false),
    DemoSave(R.string.demo_save_rental, "PDF", Color(0xFFC0DD97), Icons.Outlined.Description, false),
    DemoSave(R.string.demo_save_warranty, "PDF", NeoPalette.Collection[1], Icons.Outlined.Receipt, false),
    DemoSave(R.string.demo_save_card, "PDF", NeoPalette.Collection[6], Icons.Outlined.Badge, false),
)

@Composable
fun PrivateCollectionAnimation(modifier: Modifier = Modifier) {
    val c = Neo.colors
    val loop = rememberInfiniteTransition(label = "privateGuideLoop")
    val clock: State<Float> = loop.animateFloat(
        initialValue = 0f,
        targetValue = PV_LOOP_MS,
        animationSpec = infiniteRepeatable(tween(PV_LOOP_MS.toInt(), easing = LinearEasing), RepeatMode.Restart),
        label = "privateGuideClock",
    )
    val frame = RoundedCornerShape(20.dp)

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val sc = maxWidth.value / PV_W
        Box(
            Modifier
                .fillMaxWidth()
                .height(Dp(PV_VIEW_H * sc))
                .neoSurface(fill = c.background, shape = frame, shadowOffset = Dp.Hairline, borderWidth = 2.dp)
                .clip(frame),
        ) {
            Box(
                Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .size(PV_W.dp, PV_H.dp)
                    .graphicsLayer {
                        val t = clock.value
                        scaleX = sc
                        scaleY = sc
                        transformOrigin = TransformOrigin(0f, 0f)
                        alpha = seg(t, 0f, 300f) * (1f - seg(t, PV_LOOP_MS - 400f, 400f))
                    },
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val (z, look) = pvShot(clock.value)
                            val tx = (PV_W / 2f - z * look.x).coerceIn(PV_W * (1f - z), 0f)
                            val ty = (PV_VIEW_H / 2f - z * look.y).coerceIn(PV_VIEW_H - z * PV_H, -z * PV_TOP)
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = z
                            scaleY = z
                            translationX = tx * density
                            translationY = ty * density
                        },
                ) {
                    PrivateHome(clock)
                    QuickEdit(clock)
                    EditSheet(clock)
                    CollectionPage(clock)
                    FingerprintPrompt(clock)

                    // Order from the top: finger, contact circle, page.
                    Box(
                        Modifier
                            .offset {
                                val p = pvFinger(clock.value).first
                                IntOffset(((p.x - 26f) * density).roundToInt(), ((p.y - 26f) * density).roundToInt())
                            }
                            .size(52.dp)
                            .graphicsLayer {
                                val t = clock.value
                                val p = pvPress(t)
                                scaleX = p
                                scaleY = p
                                alpha = pvFinger(t).second
                            }
                            .background(Color.White.copy(alpha = 0.4f), CircleShape)
                            .border(2.dp, Color(0xFF111111).copy(alpha = 0.55f), CircleShape),
                    )
                    Finger(
                        Modifier
                            .offset {
                                val p = pvFinger(clock.value).first
                                IntOffset(((p.x - 39f) * density).roundToInt(), ((p.y - 12f) * density).roundToInt())
                            }
                            .size(78.dp, 170.dp)
                            .graphicsLayer {
                                val t = clock.value
                                val press = pvPress(t)
                                transformOrigin = TransformOrigin(39f / 78f, 12f / 170f)
                                rotationZ = -20f
                                scaleX = 1f - 0.07f * press
                                scaleY = 1f - 0.07f * press
                                alpha = pvFinger(t).second
                            },
                    )

                    Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
                }
            }
        }
    }
}

/** The tile that turns private: it loses its count and its NEW mark. */
@Composable
private fun PrivateTile(private: Boolean, modifier: Modifier) {
    CollectionTile(
        name = s(R.string.demo_documents),
        countLabel = if (private) s(R.string.private_label) else plural(R.plurals.saves_short, 6),
        color = NeoPalette.Collection[14],
        icon = IconCatalog.get("briefcase"),
        isNew = !private,
        modifier = modifier.width(TILE_W.dp).offset(PV_TILE.x.dp, PV_TILE.y.dp),
    )
}

@Composable
private fun PrivateHome(clock: State<Float>) {
    val private by remember { derivedStateOf { clock.value >= 8200f } }
    Column(Modifier.fillMaxSize().padding(top = 41.dp)) { DemoHomeHeader() }
    PrivateTile(
        private,
        Modifier.graphicsLayer {
            val t = clock.value
            alpha = if (t >= 1410f && t < 4500f) 0f else 1f
            // A small pulse when the label changes.
            val pulse = 1f + 0.07f * sin(PI.toFloat() * seg(t, 8200f, 400f))
            scaleX = pulse
            scaleY = pulse
            transformOrigin = TransformOrigin(
                (PV_CENTER.x * density) / size.width.coerceAtLeast(1f),
                (PV_CENTER.y * density) / size.height.coerceAtLeast(1f),
            )
        },
    )
    OtherTile(R.string.demo_travel, NeoPalette.Orange, Icons.Outlined.Flight, 8, false, Offset(213.5f, 399f))
    OtherTile(R.string.demo_sport, NeoPalette.Collection[12], Icons.Outlined.SportsSoccer, 5, false, Offset(20f, 547f))
    OtherTile(R.string.demo_films, NeoPalette.Collection[13], Icons.Outlined.Movie, 31, true, Offset(213.5f, 547f))
}

@Composable
private fun OtherTile(name: Int, color: Color, icon: androidx.compose.ui.graphics.vector.ImageVector, saves: Int, isNew: Boolean, at: Offset) {
    CollectionTile(
        name = s(name),
        countLabel = plural(R.plurals.saves_short, saves),
        color = color,
        icon = icon,
        isNew = isNew,
        modifier = Modifier.width(TILE_W.dp).offset(at.x.dp, at.y.dp),
    )
}

/** The quick menu on the collection, with the finger sliding onto Edit. */
@Composable
private fun QuickEdit(clock: State<Float>) {
    val c = Neo.colors
    val hovered by remember { derivedStateOf { clock.value in 3200f..4500f } }
    val icons = listOf(Icons.Outlined.PushPin, Icons.Outlined.Edit, Icons.Outlined.Share, Icons.Outlined.DeleteOutline)

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { val t = clock.value; alpha = 0.62f * seg(t, 1410f, 220f) * (1f - seg(t, 4260f, 260f)) }
            .background(Color.Black),
    )
    // The lifted copy of the tile.
    PrivateTile(
        false,
        Modifier.graphicsLayer {
            val t = clock.value
            val lift = LiftSpring.transform(seg(t, 1410f, 600f)) * (1f - Ease.transform(seg(t, 4260f, 350f)))
            alpha = if (t >= 1410f && t < 4500f) 1f else 0f
            transformOrigin = TransformOrigin(
                (PV_CENTER.x * density) / size.width.coerceAtLeast(1f),
                (PV_CENTER.y * density) / size.height.coerceAtLeast(1f),
            )
            scaleX = 1f + 0.05f * lift
            scaleY = 1f + 0.05f * lift
            rotationZ = 2.5f * lift
        },
    )
    icons.forEachIndexed { i, icon ->
        val fill = if (i == EDIT_SPOT && hovered) c.accent else Color.White
        fun burst(t: Float) = Burst.transform(seg(t, 1410f + 35f * i, 500f)) * (1f - Ease.transform(seg(t, 4260f + 30f * (3 - i), 250f)))
        Box(
            Modifier
                .offset {
                    val p = lerp(PV_CENTER, PV_SPOTS[i], burst(clock.value))
                    IntOffset(((p.x - 28f) * density).roundToInt(), ((p.y - 28f) * density).roundToInt())
                }
                .size(56.dp)
                .graphicsLayer {
                    val t = clock.value
                    val choose = seg(t, 4100f, 150f)
                    val hover = if (i == EDIT_SPOT) 1f + 0.25f * Overshoot.transform(seg(t, 3200f, 300f)) + 0.10f * choose else 1f
                    val grow = (burst(t) * hover).coerceAtLeast(0f)
                    scaleX = grow
                    scaleY = grow
                    alpha = if (t < 1410f || t >= 4500f) 0f else if (i == EDIT_SPOT) 1f else 1f - 0.6f * choose
                }
                .neoSurface(fill = fill, shape = CircleShape, shadowOffset = minOf(c.shadowOffset, 3.dp), borderWidth = 2.dp, borderColor = Color(0xFF111111)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = Color(0xFF111111), modifier = Modifier.size(26.dp)) }
    }
    Text(
        s(R.string.edit).uppercase(),
        style = MaterialTheme.typography.displayLarge.copy(fontSize = 34.sp, shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 4f), 10f)),
        color = Color.White,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .offset { IntOffset(((PV_SPOTS[EDIT_SPOT].x + 38f) * density).roundToInt(), ((PV_SPOTS[EDIT_SPOT].y - 28f) * density).roundToInt()) }
            .graphicsLayer { val t = clock.value; alpha = seg(t, 3200f, 150f) * (1f - seg(t, 4260f, 150f)) },
    )
}

/** The edit sheet, where the private switch is turned on and the change saved. */
@Composable
private fun EditSheet(clock: State<Float>) {
    val c = Neo.colors
    val on by remember { derivedStateOf { clock.value >= 6000f } }
    val height = PV_H - PV_SHEET_TOP + 40f
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 0.32f * pvSheetOpen(clock.value) }
            .background(Color.Black),
    )
    DemoCollectionSheet(
        modifier = Modifier
            .offset(y = PV_SHEET_TOP.dp)
            .size(PV_W.dp, height.dp)
            .graphicsLayer {
                val open = pvSheetOpen(clock.value)
                translationY = height * (1f - open) * density
                alpha = if (open > 0f) 1f else 0f
            },
        title = s(R.string.edit_collection),
        name = s(R.string.demo_documents),
        colorIndex = 14,
        iconKey = "briefcase",
    ) {
        Box(Modifier.offset(SIDE.dp, Y_PRIVATE_ROW.dp).size(INNER_W.dp, 32.dp)) {
            Text(
                s(R.string.private_collection),
                style = MaterialTheme.typography.titleMedium,
                color = c.ink,
                modifier = Modifier.align(Alignment.CenterStart),
            )
            NeoToggle(on, {}, Modifier.align(Alignment.CenterEnd))
        }
        NeoButton(onClick = {}, modifier = Modifier.offset(SIDE.dp, Y_SAVE.dp).width(INNER_W.dp)) {
            Text(s(R.string.save_changes), style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** The collection's page: locked at first, its saves once the fingerprint is accepted. */
@Composable
private fun CollectionPage(clock: State<Float>) {
    val c = Neo.colors
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val t = clock.value
                translationX = PV_W * (1f - Ease.transform(seg(t, 9850f, 350f))) * density
                alpha = if (t >= 9850f) 1f else 0f
            }
            .background(c.background),
    ) {
        Box(Modifier.offset(21.dp, 53.dp)) { NeoIconButton(Icons.AutoMirrored.Filled.ArrowBack, null, onClick = {}) }
        Text(
            s(R.string.demo_documents),
            style = MaterialTheme.typography.titleLarge,
            color = c.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().offset(y = 60.dp),
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(702.dp)
                .graphicsLayer { alpha = 1f - Ease.transform(seg(clock.value, 13000f, 400f)) },
        ) { PrivateLockedPane(onUnlock = {}) }
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = Ease.transform(seg(clock.value, 13000f, 400f)) }) {
            PRIVATE_SAVES.forEachIndexed { i, save ->
                DemoSaveCard(
                    save = save,
                    isNew = false,
                    pinned = false,
                    modifier = Modifier.offset((if (i % 2 == 0) 21 else 214).dp, (117 + 194 * (i / 2)).dp),
                )
            }
        }
    }
}

/** A generic stand-in for the phone's fingerprint request (the real one differs from phone to phone). */
@Composable
private fun FingerprintPrompt(clock: State<Float>) {
    val c = Neo.colors
    val accepted by remember { derivedStateOf { clock.value >= 11750f } }
    val shape = RoundedCornerShape(28.dp)
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 0.32f * promptUp(clock.value) }
            .background(Color.Black),
    )
    Box(
        Modifier
            .offset(12.dp, PROMPT_TOP.dp)
            .size(387.dp, 206.dp)
            .graphicsLayer {
                val up = promptUp(clock.value)
                translationY = 260f * (1f - up) * density
                alpha = if (up > 0f) 1f else 0f
            }
            .shadow(12.dp, shape)
            .background(c.surface, shape),
    ) {
        Text(
            s(R.string.unlock_private_collections),
            style = MaterialTheme.typography.titleMedium,
            color = c.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().offset(y = 24.dp),
        )
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = 84.dp)
                .size(72.dp)
                .clip(CircleShape)
                .background(if (accepted) NeoPalette.Green else c.surface)
                .border(2.5.dp, c.ink, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (accepted) Icons.Filled.Check else Icons.Outlined.Fingerprint,
                null,
                tint = if (accepted) Color(0xFF111111) else c.ink,
                modifier = Modifier.size(44.dp),
            )
        }
    }
}
