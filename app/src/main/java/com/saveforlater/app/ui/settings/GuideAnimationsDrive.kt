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
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Laptop
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.Smartphone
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.saveforlater.app.R
import com.saveforlater.app.ui.components.CollectionTile
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoCard
import com.saveforlater.app.ui.components.NeoIconButton
import com.saveforlater.app.ui.components.neoSurface
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.ui.theme.NeoPalette
import com.saveforlater.app.util.plural
import com.saveforlater.app.util.s
import kotlin.math.roundToInt

/*
 * Google Drive guide: connect from Cloud Sync, the library travelling between devices, and pulling down on the home
 * screen. The app's screens are built from its own pieces; the account window is a generic drawing (it is Google's) and
 * the pull indicator is drawn like the app's.
 * Same rules as the other guides (docs/GUIDE-ANIMAZIONI.md): 411 x 490, and the view follows the finger.
 */

private const val DR_LOOP_MS = 17000f
private const val DR_W = 411f
private const val DR_H = 740f
private const val DR_VIEW_H = 490f
private const val DR_TOP = 32f
private const val ACCOUNT_TOP = 380f
private const val DEMO_ACCOUNT = "alex@example.com"

private class DWay(val t: Float, val p: Offset, val a: Float)

private val D_START = Offset(330f, 480f)
private val D_CLOUD_ROW = Offset(150f, 208f)
private val D_CONNECT = Offset(205f, 338f)
private val D_ACCOUNT = Offset(150f, ACCOUNT_TOP + 113f)
private val D_ALLOW = Offset(321f, ACCOUNT_TOP + 243f)
private val D_PULL_FROM = Offset(205f, 200f)
private val D_PULL_TO = Offset(205f, 400f)

private val D_WAYS = listOf(
    DWay(100f, D_START, 0f), DWay(300f, D_START, 1f), DWay(1000f, D_CLOUD_ROW, 1f), DWay(1400f, D_CLOUD_ROW, 1f),
    DWay(2200f, D_CONNECT, 1f), DWay(2700f, D_CONNECT, 1f), DWay(3600f, D_ACCOUNT, 1f), DWay(4000f, D_ACCOUNT, 1f),
    DWay(4700f, D_ALLOW, 1f), DWay(5200f, D_ALLOW, 1f), DWay(5600f, Offset(260f, 620f), 0f), DWay(12000f, D_START, 0f),
    DWay(12400f, D_PULL_FROM, 0f), DWay(12700f, D_PULL_FROM, 1f), DWay(13000f, D_PULL_FROM, 1f), DWay(14100f, D_PULL_TO, 1f),
    DWay(14300f, D_PULL_TO, 1f), DWay(14600f, D_PULL_TO, 0f),
)

/** Taps (row, connect, account, allow) and the long drag down. */
private val D_PRESSES = listOf(1100f to 1250f, 2400f to 2550f, 3750f to 3900f, 4900f to 5050f, 12850f to 14300f)

/** Height the camera looks at, over time. */
private val D_CAMERA = listOf(0f to 277f, 2700f to 277f, 3500f to 500f, 5200f to 500f, 5900f to 277f)

/** Finger position and opacity at [t]. */
private fun driveFinger(t: Float): Pair<Offset, Float> {
    if (t <= D_WAYS.first().t) return D_WAYS.first().p to D_WAYS.first().a
    for (k in 1 until D_WAYS.size) {
        if (t <= D_WAYS[k].t) {
            val a = D_WAYS[k - 1]
            val b = D_WAYS[k]
            val e = Ease.transform(seg(t, a.t, b.t - a.t))
            return lerp(a.p, b.p, e) to (a.a + (b.a - a.a) * e)
        }
    }
    return D_WAYS.last().p to D_WAYS.last().a
}

private fun drivePress(t: Float): Float =
    D_PRESSES.sumOf { (seg(t, it.first, 150f) - seg(t, it.second, 150f)).toDouble() }.toFloat().coerceIn(0f, 1f)

private fun driveLook(t: Float): Float {
    val next = D_CAMERA.indexOfFirst { t <= it.first }
    if (next == 0) return D_CAMERA[0].second
    if (next < 0) return D_CAMERA.last().second
    val (t0, y0) = D_CAMERA[next - 1]
    val (t1, y1) = D_CAMERA[next]
    return y0 + (y1 - y0) * Ease.transform(seg(t, t0, t1 - t0))
}

private fun accountUp(t: Float) = Ease.transform(seg(t, 2650f, 400f)) * (1f - Ease.transform(seg(t, 5150f, 300f)))

@Composable
fun DriveSyncAnimation(modifier: Modifier = Modifier) {
    val c = Neo.colors
    val loop = rememberInfiniteTransition(label = "driveGuideLoop")
    val clock: State<Float> = loop.animateFloat(
        initialValue = 0f,
        targetValue = DR_LOOP_MS,
        animationSpec = infiniteRepeatable(tween(DR_LOOP_MS.toInt(), easing = LinearEasing), RepeatMode.Restart),
        label = "driveGuideClock",
    )
    val frame = RoundedCornerShape(20.dp)

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val sc = maxWidth.value / DR_W
        Box(
            Modifier
                .fillMaxWidth()
                .height(Dp(DR_VIEW_H * sc))
                .neoSurface(fill = c.background, shape = frame, shadowOffset = Dp.Hairline, borderWidth = 2.dp)
                .clip(frame),
        ) {
            Box(
                Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .size(DR_W.dp, DR_H.dp)
                    .graphicsLayer {
                        val t = clock.value
                        scaleX = sc
                        scaleY = sc
                        transformOrigin = TransformOrigin(0f, 0f)
                        alpha = seg(t, 0f, 300f) * (1f - seg(t, DR_LOOP_MS - 400f, 400f))
                    },
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationY = (DR_VIEW_H / 2f - driveLook(clock.value)).coerceIn(DR_VIEW_H - DR_H, -DR_TOP) * density
                        },
                ) {
                    DemoSettings(
                        cloudPressed = { seg(clock.value, 1100f, 100f) - seg(clock.value, 1400f, 200f) },
                    )
                    DemoCloud(clock)
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = 0.4f * accountUp(clock.value) }.background(Color.Black))
                    AccountChooser(clock)
                    Flow(clock)
                    PullHome(clock)

                    // Order from the top: finger, contact circle, page.
                    Box(
                        Modifier
                            .offset {
                                val p = driveFinger(clock.value).first
                                IntOffset(((p.x - 26f) * density).roundToInt(), ((p.y - 26f) * density).roundToInt())
                            }
                            .size(52.dp)
                            .graphicsLayer {
                                val t = clock.value
                                val p = drivePress(t)
                                scaleX = p
                                scaleY = p
                                alpha = driveFinger(t).second
                            }
                            .background(Color.White.copy(alpha = 0.4f), CircleShape)
                            .border(2.dp, Color(0xFF111111).copy(alpha = 0.55f), CircleShape),
                    )
                    Finger(
                        Modifier
                            .offset {
                                val p = driveFinger(clock.value).first
                                IntOffset(((p.x - 39f) * density).roundToInt(), ((p.y - 12f) * density).roundToInt())
                            }
                            .size(78.dp, 170.dp)
                            .graphicsLayer {
                                val t = clock.value
                                val press = drivePress(t)
                                transformOrigin = TransformOrigin(39f / 78f, 12f / 170f)
                                rotationZ = -20f
                                scaleX = 1f - 0.07f * press
                                scaleY = 1f - 0.07f * press
                                alpha = driveFinger(t).second
                            },
                    )

                    Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
                }
            }
        }
    }
}

/** The Cloud Sync screen, before and after connecting. It slides in over the settings. */
@Composable
private fun DemoCloud(clock: State<Float>) {
    val c = Neo.colors
    val connected by remember { derivedStateOf { clock.value >= 5500f } }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val t = clock.value
                translationX = DR_W * (1f - Ease.transform(seg(t, 1350f, 350f))) * density
                alpha = if (t >= 1350f) 1f else 0f
            }
            .background(c.background),
    ) {
        Box(Modifier.offset(20.dp, 53.dp)) { NeoIconButton(Icons.AutoMirrored.Filled.ArrowBack, null, onClick = {}) }
        Text(
            s(R.string.cloud_sync),
            style = MaterialTheme.typography.titleLarge,
            color = c.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().offset(y = 62.dp),
        )
        val ink = if (connected) c.onAccent else c.ink
        NeoCard(Modifier.offset(20.dp, 128.dp).size(371.dp, 170.dp), fill = if (connected) c.accent else c.surface) {
            Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(if (connected) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff, null, tint = ink, modifier = Modifier.size(32.dp))
                    Text(
                        if (connected) s(R.string.google_drive_connected) else s(R.string.google_drive_not_connected),
                        style = MaterialTheme.typography.titleMedium,
                        color = ink,
                    )
                }
                Text(
                    if (connected) s(R.string.connected_as, DEMO_ACCOUNT) else s(R.string.cloud_sync_explained),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (connected) c.onAccent else c.inkMuted,
                    maxLines = 4,
                )
            }
        }
        val button = Modifier.width(371.dp)
        NeoButton(onClick = {}, modifier = button.offset(20.dp, 314.dp)) {
            Text(if (connected) s(R.string.sync_now) else s(R.string.connect_google_drive), style = MaterialTheme.typography.labelLarge)
        }
        if (connected) {
            NeoButton(onClick = {}, fill = c.surface, contentColor = c.ink, modifier = button.offset(20.dp, 382.dp)) {
                Text(s(R.string.test_the_connection), style = MaterialTheme.typography.labelLarge)
            }
            NeoButton(
                onClick = {},
                fill = c.danger,
                contentColor = Color.White,
                disabledFill = c.danger.copy(alpha = 0.4f).compositeOver(c.surface),
                modifier = button.offset(20.dp, 450.dp),
            ) { Text(s(R.string.disconnect), style = MaterialTheme.typography.labelLarge) }
            Text(s(R.string.not_synced_yet), style = MaterialTheme.typography.bodyMedium, color = c.inkMuted, modifier = Modifier.offset(20.dp, 522.dp))
        }
    }
}

/** A generic stand-in for the account window: pick the account, then allow. */
@Composable
private fun AccountChooser(clock: State<Float>) {
    val c = Neo.colors
    val picked by remember { derivedStateOf { clock.value >= 3750f } }
    Box(
        Modifier
            .offset(y = ACCOUNT_TOP.dp)
            .size(DR_W.dp, 380.dp)
            .graphicsLayer {
                val up = accountUp(clock.value)
                translationY = 380f * (1f - up) * density
                alpha = if (up > 0f) 1f else 0f
            }
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(c.surfaceMuted),
    ) {
        Text(s(R.string.demo_choose_account), style = MaterialTheme.typography.titleLarge, color = c.ink, modifier = Modifier.offset(24.dp, 28.dp))
        Row(
            Modifier
                .offset(20.dp, 78.dp)
                .size(371.dp, 70.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (picked) Color(0xFFDFE6FF) else c.surface)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(NeoPalette.Collection[5]), contentAlignment = Alignment.Center) {
                Text("A", style = MaterialTheme.typography.titleMedium, color = Color(0xFF111111))
            }
            Column {
                val ink = if (picked) Color(0xFF111111) else c.ink
                Text("Alex", style = MaterialTheme.typography.titleMedium, color = ink)
                Text(DEMO_ACCOUNT, style = MaterialTheme.typography.bodyMedium, color = if (picked) Color(0xFF55555C) else c.inkMuted)
            }
        }
        Box(
            Modifier.offset(251.dp, 220.dp).size(140.dp, 46.dp).clip(RoundedCornerShape(50)).background(c.ink),
            contentAlignment = Alignment.Center,
        ) { Text(s(R.string.demo_allow), style = MaterialTheme.typography.labelLarge, color = c.surface) }
    }
}

private val FLOW_PHONE = Offset(70f, 340f)
private val FLOW_DRIVE = Offset(188f, 128f)
private val FLOW_OTHERS = Offset(308f, 340f)

/** A link, a collection and a tag go up to the Drive and come down on the other devices. */
@Composable
private fun Flow(clock: State<Float>) {
    val c = Neo.colors
    val arrived by remember { derivedStateOf { clock.value >= 10000f } }
    /** How much a tile swells as something reaches it. */
    fun hit(t: Float, after: Float): Float =
        (0..2).maxOf { i -> val s = 8200f + 350f * i + after; seg(t, s, 120f) - seg(t, s + 250f, 200f) }.coerceAtLeast(0f)

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { val t = clock.value; alpha = seg(t, 7600f, 350f) * (1f - seg(t, 11600f, 350f)) }
            .background(c.background),
    ) {
        Device(
            Icons.Outlined.Cloud, s(R.string.demo_your_drive), 148f, c.accent,
            Modifier.graphicsLayer { val grow = 1f + 0.12f * hit(clock.value, 700f); scaleX = grow; scaleY = grow },
            y = 96f,
        )
        Device(Icons.Outlined.Smartphone, s(R.string.demo_this_phone), 20f, c.surface, y = 330f)
        Device(
            Icons.Outlined.Laptop, s(R.string.demo_other_devices), 276f, if (arrived) c.accent else c.surface,
            Modifier.graphicsLayer { val grow = 1f + 0.12f * hit(clock.value, 1800f); scaleX = grow; scaleY = grow },
            y = 330f,
        )
        listOf<Pair<ImageVector, Color>>(
            Icons.Outlined.Link to NeoPalette.Collection[5],
            Icons.Outlined.Folder to Color(0xFFC0DD97),
            Icons.Outlined.Sell to NeoPalette.Collection[7],
        ).forEachIndexed { i, (icon, color) ->
            val start = 8200f + 350f * i
            Box(
                Modifier
                    .offset {
                        val t = clock.value
                        val up = Ease.transform(seg(t, start, 800f))
                        val down = Ease.transform(seg(t, start + 1100f, 800f))
                        val p = if (down > 0f) lerp(FLOW_DRIVE, FLOW_OTHERS, down) else lerp(FLOW_PHONE, FLOW_DRIVE, up)
                        IntOffset((p.x * density).roundToInt(), (p.y * density).roundToInt())
                    }
                    .graphicsLayer { val t = clock.value; alpha = seg(t, start, 150f) * (1f - seg(t, start + 1850f, 150f)) }
                    .size(34.dp)
                    .neoSurface(fill = color, shape = RoundedCornerShape(10.dp), shadowOffset = Dp.Hairline, borderWidth = 2.dp, borderColor = Color(0xFF111111)),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, tint = Color(0xFF111111), modifier = Modifier.size(19.dp)) }
        }
    }
}

/** The home screen: dragging down brings the sync mark from the top, which turns while it works and goes back. */
@Composable
private fun PullHome(clock: State<Float>) {
    val c = Neo.colors
    val working by remember { derivedStateOf { clock.value >= 14300f } }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = seg(clock.value, 11800f, 350f) }
            .background(c.background),
    ) {
        Column(Modifier.fillMaxSize().padding(top = 41.dp)) { DemoHomeHeader() }
        listOf(
            Triple(R.string.demo_travel, NeoPalette.Orange, Icons.Outlined.Flight) to Offset(20f, 399f),
            Triple(R.string.demo_sport, NeoPalette.Collection[12], Icons.Outlined.SportsSoccer) to Offset(213.5f, 399f),
        ).forEach { (tile, at) ->
            CollectionTile(
                name = s(tile.first),
                countLabel = plural(R.plurals.saves_short, 8),
                color = tile.second,
                icon = tile.third,
                modifier = Modifier.offset(at.x.dp, at.y.dp).width(TILE_W.dp),
            )
        }
        Box(
            Modifier
                .offset(181.dp, 44.dp)
                .graphicsLayer {
                    val t = clock.value
                    val pull = if (t >= 14300f) 1f else seg(t, 13000f, 1100f)
                    val back = Ease.transform(seg(t, 15800f, 300f))
                    translationY = (-60f + 86f * pull - 90f * back) * density
                    alpha = if (t in 13050f..16100f) 1f else 0f
                }
                .size(48.dp)
                .neoSurface(fill = c.accent, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (working) Icons.Filled.Refresh else Icons.Filled.ArrowDownward,
                null,
                tint = c.onAccent,
                modifier = Modifier.size(26.dp).graphicsLayer {
                    val t = clock.value
                    rotationZ = if (t >= 14300f) (t - 14300f) * 0.4f else 180f * seg(t, 13000f, 1100f)
                },
            )
        }
    }
}
