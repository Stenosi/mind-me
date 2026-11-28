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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.saveforlater.app.R
import com.saveforlater.app.data.Repository
import com.saveforlater.app.ui.IconCatalog
import com.saveforlater.app.ui.components.CollectionTile
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoIconButton
import com.saveforlater.app.ui.components.NeoShapeSheet
import com.saveforlater.app.ui.components.NeoTextField
import com.saveforlater.app.ui.components.SectionLabel
import com.saveforlater.app.ui.components.neoSurface
import com.saveforlater.app.ui.home.Swatch
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.ui.theme.NeoPalette
import com.saveforlater.app.ui.theme.onCollectionColor
import com.saveforlater.app.util.plural
import com.saveforlater.app.util.s
import kotlin.math.roundToInt

/*
 * Collections guide: the new-folder button, then name, colour and icon in the sheet, then the new tile on the home screen.
 * The sheet is drawn here (a real one cannot live inside a picture) with every element at a fixed place, so that the
 * places the finger touches come from the same numbers that put the elements there.
 */

private const val COL_LOOP_MS = 12800f
private const val COL_W = 411f
private const val COL_H = 740f
/** Every guide picture has the same proportions (411 x 490, as the quick menu one); the camera decides what is in it. */
private const val COL_VIEW_H = 490f
/** Highest point of the screen the camera shows (above it there is only the status bar's room). */
private const val COL_TOP = 32f
/** Where the camera looks, up and down, before the sheet opens and once the new collection is there. */
private const val Y_LOOK_START = COL_TOP + COL_VIEW_H / 2f
private const val Y_LOOK_END = 520f

/** The sheet: where it starts on the screen, and the top of each of its rows measured from there. */
private const val SHEET_TOP = 140f
internal const val SIDE = 24f
internal const val INNER_W = COL_W - SIDE * 2
private const val Y_TITLE = 21f
private const val Y_NAME = 89f
private const val Y_FIELD = 122f
private const val Y_COLOR = 194f
private const val Y_SWATCHES = 227f
private const val Y_ICON = 380f
private const val Y_ICONS = 413f
internal const val Y_BUTTON = 522f
private const val SWATCH = (INNER_W - 8 * 6f) / 9f
private const val ICON_TILE = (INNER_W - 7 * 8f) / 8f
private const val ROW_GAP = 16f

/** What the finger picks: soft violet and the book. */
private const val PICK_COLOR = 6
private const val PICK_ICON = "book"

private val PICK_ICON_INDEX = IconCatalog.all.indexOfFirst { it.first == PICK_ICON }.coerceAtLeast(0)

private fun swatchCentre(i: Int) = Offset(
    SIDE + (i % 9) * (SWATCH + 6f) + SWATCH / 2f,
    SHEET_TOP + Y_SWATCHES + (i / 9) * (SWATCH + ROW_GAP) + SWATCH / 2f,
)

private fun iconCentre(i: Int) = Offset(
    SIDE + (i % 8) * (ICON_TILE + 8f) + ICON_TILE / 2f,
    SHEET_TOP + Y_ICONS + (i / 8) * (ICON_TILE + ROW_GAP) + ICON_TILE / 2f,
)

/** Where the camera looks, sideways, while the name is typed: far enough left to stop at the screen's edge. */
private const val C_TYPING_X = 120f
private val C_START = Offset(380f, 480f)
private val C_FOLDER = Offset(303f, 77f)
private val C_FIELD = Offset(205f, SHEET_TOP + Y_FIELD + 28f)
private val C_COLOR = swatchCentre(PICK_COLOR)
private val C_ICON = iconCentre(PICK_ICON_INDEX)
private val C_CREATE = Offset(205f, SHEET_TOP + Y_BUTTON + 24f)

private class CWay(val t: Float, val p: Offset, val a: Float)

private val C_WAYS = listOf(
    CWay(100f, C_START, 0f), CWay(250f, C_START, 1f), CWay(1000f, C_FOLDER, 1f), CWay(1250f, C_FOLDER, 1f),
    CWay(2300f, C_FIELD, 1f), CWay(3900f, C_FIELD, 1f), CWay(4500f, C_COLOR, 1f), CWay(4750f, C_COLOR, 1f),
    CWay(5600f, C_ICON, 1f), CWay(5850f, C_ICON, 1f), CWay(7000f, C_CREATE, 1f), CWay(7250f, C_CREATE, 1f),
    CWay(7700f, C_CREATE + Offset(10f, 60f), 0f),
)

/** Finger position and opacity at [t]. */
private fun cFinger(t: Float): Pair<Offset, Float> {
    if (t <= C_WAYS.first().t) return C_WAYS.first().p to C_WAYS.first().a
    for (k in 1 until C_WAYS.size) {
        if (t <= C_WAYS[k].t) {
            val a = C_WAYS[k - 1]
            val b = C_WAYS[k]
            val e = Ease.transform(seg(t, a.t, b.t - a.t))
            return lerp(a.p, b.p, e) to (a.a + (b.a - a.a) * e)
        }
    }
    return C_WAYS.last().p to C_WAYS.last().a
}

/** Taps: folder button, name field, colour, icon, create. */
private val C_PRESSES = listOf(1000f to 1200f, 2300f to 2450f, 4500f to 4650f, 5600f to 5750f, 7000f to 7150f)
private fun cPress(t: Float): Float =
    C_PRESSES.sumOf { (seg(t, it.first, 150f) - seg(t, it.second, 150f)).toDouble() }.toFloat().coerceIn(0f, 1f)

private class HomeTile(val name: Int, val color: Color, val icon: androidx.compose.ui.graphics.vector.ImageVector, val saves: Int, val isNew: Boolean)

private val OLD_TILES = listOf(
    HomeTile(R.string.demo_travel, NeoPalette.Orange, Icons.Outlined.Flight, 8, false),
    HomeTile(R.string.demo_sport, NeoPalette.Collection[12], Icons.Outlined.SportsSoccer, 5, false),
    HomeTile(R.string.demo_films, NeoPalette.Collection[13], Icons.Outlined.Movie, 31, true),
    HomeTile(R.string.demo_ideas, NeoPalette.Collection[18], Icons.Outlined.Lightbulb, 22, false),
)

internal const val TILE_W = 177.5f
private fun cslot(s: Int) = Offset(if (s % 2 == 0) 20f else 213.5f, 8f + 148f * (s / 2))

@Composable
fun CreateCollectionAnimation(modifier: Modifier = Modifier) {
    val c = Neo.colors
    val loop = rememberInfiniteTransition(label = "collectionGuideLoop")
    val clock: State<Float> = loop.animateFloat(
        initialValue = 0f,
        targetValue = COL_LOOP_MS,
        animationSpec = infiniteRepeatable(tween(COL_LOOP_MS.toInt(), easing = LinearEasing), RepeatMode.Restart),
        label = "collectionGuideClock",
    )
    val frame = RoundedCornerShape(20.dp)

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val sc = maxWidth.value / COL_W
        Box(
            Modifier
                .fillMaxWidth()
                .height(Dp(COL_VIEW_H * sc))
                .neoSurface(fill = c.background, shape = frame, shadowOffset = Dp.Hairline, borderWidth = 2.dp)
                .clip(frame),
        ) {
            Box(
                Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .size(COL_W.dp, COL_H.dp)
                    .graphicsLayer {
                        val t = clock.value
                        scaleX = sc
                        scaleY = sc
                        transformOrigin = TransformOrigin(0f, 0f)
                        alpha = seg(t, 0f, 300f) * (1f - seg(t, COL_LOOP_MS - 400f, 400f))
                    },
            ) {
                // Camera: follows the finger so that what it touches is always in the picture, zooming in while the sheet
                // is up; after Create it zooms out and moves down to the new collection.
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val t = clock.value
                            val z = 1f + 0.3f * (Ease.transform(seg(t, 1400f, 700f)) - Ease.transform(seg(t, 7300f, 700f)))
                            val f = cFinger((t - 100f).coerceIn(0f, 7300f)).first
                            // While the name is typed the view stays at the left edge, so the start of the word is not cut off.
                            val typing = Ease.transform(seg(t, 1400f, 700f)) - Ease.transform(seg(t, 3600f, 600f))
                            val focusX = f.x + (C_TYPING_X - f.x) * typing.coerceIn(0f, 1f)
                            val tx = (COL_W / 2f - z * focusX).coerceIn(COL_W * (1f - z), 0f)
                            val follow = Ease.transform(seg(t, 1250f, 700f))
                            val rest = Ease.transform(seg(t, 7300f, 800f))
                            val onFinger = Y_LOOK_START + (f.y - Y_LOOK_START) * follow
                            val focusY = onFinger + (Y_LOOK_END - onFinger) * rest
                            val ty = (COL_VIEW_H / 2f - z * focusY).coerceIn(COL_VIEW_H - z * COL_H, -z * COL_TOP)
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = z
                            scaleY = z
                            translationX = tx * density
                            translationY = ty * density
                        },
                ) {
                    DemoHome(clock)

                    // Dimmed screen behind the sheet.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = 0.32f * sheetOpen(clock.value) }
                            .background(Color.Black),
                    )

                    DemoSheet(clock)

                    // Order from the top: finger, contact circle, page.
                    Box(
                        Modifier
                            .offset {
                                val p = cFinger(clock.value).first
                                IntOffset(((p.x - 26f) * density).roundToInt(), ((p.y - 26f) * density).roundToInt())
                            }
                            .size(52.dp)
                            .graphicsLayer {
                                val t = clock.value
                                val p = cPress(t)
                                scaleX = p
                                scaleY = p
                                alpha = cFinger(t).second
                            }
                            .background(Color.White.copy(alpha = 0.4f), CircleShape)
                            .border(2.dp, Color(0xFF111111).copy(alpha = 0.55f), CircleShape),
                    )
                    Finger(
                        Modifier
                            .offset {
                                val p = cFinger(clock.value).first
                                IntOffset(((p.x - 39f) * density).roundToInt(), ((p.y - 12f) * density).roundToInt())
                            }
                            .size(78.dp, 170.dp)
                            .graphicsLayer {
                                val t = clock.value
                                val press = cPress(t)
                                transformOrigin = TransformOrigin(39f / 78f, 12f / 170f)
                                rotationZ = -20f
                                scaleX = 1f - 0.07f * press
                                scaleY = 1f - 0.07f * press
                                alpha = cFinger(t).second
                            },
                    )

                    Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
                }
            }
        }
    }
}

private fun sheetOpen(t: Float) = Ease.transform(seg(t, 1250f, 400f)) * (1f - Ease.transform(seg(t, 7250f, 400f)))

/** The home screen, laid out like the real one, with the collections moving over to make room for the new one. */
@Composable
private fun DemoHome(clock: State<Float>) {
    Column(Modifier.fillMaxSize().padding(top = 41.dp)) {
        DemoHomeHeader()
        Box(Modifier.fillMaxSize()) {
            OLD_TILES.forEachIndexed { index, tile ->
                CollectionTile(
                    name = s(tile.name),
                    countLabel = plural(R.plurals.saves_short, tile.saves),
                    color = tile.color,
                    icon = tile.icon,
                    isNew = tile.isNew,
                    modifier = Modifier
                        .width(TILE_W.dp)
                        .offset {
                            val p = lerp(cslot(index), cslot(index + 1), Reorder.transform(seg(clock.value, 7700f, 550f)))
                            IntOffset((p.x * density).roundToInt(), (p.y * density).roundToInt())
                        },
                )
            }
            CollectionTile(
                name = s(R.string.demo_books),
                countLabel = plural(R.plurals.saves_short, 0),
                color = NeoPalette.Collection[PICK_COLOR],
                icon = IconCatalog.get(PICK_ICON),
                modifier = Modifier
                    .width(TILE_W.dp)
                    .offset(cslot(0).x.dp, cslot(0).y.dp)
                    .graphicsLayer {
                        val t = clock.value
                        val grow = 0.5f + 0.5f * Burst.transform(seg(t, 7700f, 500f))
                        alpha = if (t >= 7700f) 1f else 0f
                        scaleX = grow
                        scaleY = grow
                    },
            )
        }
    }
}

/** Everything above the collections on the home screen. */
@Composable
internal fun DemoHomeHeader() {
    val c = Neo.colors
    Column(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            NeoIconButton(Icons.Outlined.Settings, null, onClick = {})
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NeoIconButton(Icons.Outlined.CreateNewFolder, null, onClick = {})
                NeoIconButton(Icons.Outlined.Search, null, onClick = {})
            }
        }
        Column {
            Text(s(R.string.save_now), style = MaterialTheme.typography.displayLarge, color = c.ink)
            Text(s(R.string.find_anytime), style = MaterialTheme.typography.displayLarge, color = c.ink)
        }
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NeoTextField(
                value = "",
                onValueChange = {},
                placeholder = s(R.string.paste_link_to_quick_save),
                modifier = Modifier.weight(1f).padding(end = c.shadowOffset),
                leading = { Text("#", style = MaterialTheme.typography.titleLarge, color = c.ink) },
                trailing = { Icon(Icons.Outlined.ContentPaste, null, tint = c.ink) },
            )
            NeoButton(onClick = {}, contentPadding = PaddingValues(18.dp)) { Icon(Icons.Filled.Add, null) }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(s(R.string.my_collections), style = MaterialTheme.typography.titleLarge, color = c.ink)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s(R.string.csort_recent), style = MaterialTheme.typography.labelLarge, color = c.ink)
                Icon(Icons.Filled.ArrowDropDown, null, tint = c.ink)
            }
        }
    }
}

/** The "new collection" sheet as it fills in: name typed, then colour, then icon. */
@Composable
private fun DemoSheet(clock: State<Float>) {
    val c = Neo.colors
    val word = s(R.string.demo_books)
    val typed by remember(word) {
        derivedStateOf {
            val t = clock.value
            if (t < 2600f) 0 else (((t - 2600f) / 160f).toInt() + 1).coerceAtMost(word.length)
        }
    }
    val caret by remember { derivedStateOf { val t = clock.value; t in 2300f..7250f && (t / 450f).toInt() % 2 == 0 } }
    val colorIndex by remember {
        derivedStateOf { if (clock.value >= 4600f) PICK_COLOR else NeoPalette.Collection.indexOf(NeoPalette.CollectionDefault) }
    }
    val iconKey by remember { derivedStateOf { if (clock.value >= 5700f) PICK_ICON else IconCatalog.DEFAULT_KEY } }
    val name = word.take(typed)
    val measurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.bodyLarge
    val density = LocalDensity.current
    val nameWidth = with(density) { measurer.measure(name, textStyle).size.width.toDp() }

    DemoCollectionSheet(
        modifier = Modifier
            .offset(y = SHEET_TOP.dp)
            .size(COL_W.dp, (COL_H - SHEET_TOP + 40f).dp)
            .graphicsLayer {
                val t = clock.value
                translationY = (COL_H - SHEET_TOP + 40f) * (1f - sheetOpen(t)) * this.density
                alpha = if (t >= 1250f && t < 7650f) 1f else 0f
            },
        title = s(R.string.add_new_collection),
        name = name,
        colorIndex = colorIndex,
        iconKey = iconKey,
        fieldOverlay = {
            if (caret) {
                Box(Modifier.offset(17.dp + nameWidth, 17.dp).size(2.dp, 22.dp).background(c.ink))
            }
        },
    ) {
        NeoButton(onClick = {}, enabled = name.isNotEmpty(), modifier = Modifier.offset(SIDE.dp, Y_BUTTON.dp).width(INNER_W.dp)) {
            Text(s(R.string.create_collection), style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * The collection form as the app's sheet shows it (title, name, colours, icons), every part at a fixed place measured from
 * the sheet's top; [bottom] adds what comes after the icons.
 */
@Composable
internal fun DemoCollectionSheet(
    modifier: Modifier,
    title: String,
    name: String,
    colorIndex: Int,
    iconKey: String,
    fieldOverlay: @Composable () -> Unit = {},
    bottom: @Composable BoxScope.() -> Unit,
) {
    val c = Neo.colors
    val accent = NeoPalette.Collection[colorIndex]
    Box(modifier.clip(NeoShapeSheet).background(c.surface)) {
        Box(Modifier.align(Alignment.TopCenter).padding(top = 12.dp).size(48.dp, 5.dp).clip(RoundedCornerShape(50)).background(c.ink))

        Row(
            Modifier.offset(SIDE.dp, Y_TITLE.dp).size(INNER_W.dp, 52.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = c.ink, modifier = Modifier.weight(1f), maxLines = 1)
            NeoIconButton(Icons.Filled.Close, null, onClick = {})
        }

        Row(Modifier.offset(SIDE.dp, Y_NAME.dp).width(INNER_W.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            SectionLabel(s(R.string.name))
            SectionLabel("${name.length}/${Repository.NAME_MAX}")
        }
        Box(Modifier.offset(SIDE.dp, Y_FIELD.dp).size(INNER_W.dp, 56.dp)) {
            NeoTextField(value = name, onValueChange = {}, placeholder = s(R.string.e_g_travel_design_inspiration))
            fieldOverlay()
        }

        SectionLabel(s(R.string.color), Modifier.offset(SIDE.dp, Y_COLOR.dp))
        NeoPalette.Collection.forEachIndexed { i, color ->
            val spot = swatchCentre(i) - Offset(SWATCH / 2f, SWATCH / 2f + SHEET_TOP)
            Swatch(fill = color, selected = i == colorIndex, modifier = Modifier.offset(spot.x.dp, spot.y.dp).width(SWATCH.dp), onClick = {}) {
                if (i == colorIndex) Icon(Icons.Filled.Check, null, tint = onCollectionColor(color), modifier = Modifier.size(20.dp))
            }
        }

        SectionLabel(s(R.string.icon), Modifier.offset(SIDE.dp, Y_ICON.dp))
        // The first icons and the "..." tile, as in the closed picker.
        for (i in 0..IconCatalog.COLLAPSED_COUNT) {
            val spot = iconCentre(i) - Offset(ICON_TILE / 2f, ICON_TILE / 2f + SHEET_TOP)
            val place = Modifier.offset(spot.x.dp, spot.y.dp).width(ICON_TILE.dp)
            if (i == IconCatalog.COLLAPSED_COUNT) {
                Swatch(fill = c.surface, selected = false, modifier = place, onClick = {}) {
                    Icon(Icons.Outlined.MoreHoriz, null, tint = c.ink, modifier = Modifier.size(22.dp))
                }
            } else {
                val (key, icon) = IconCatalog.all[i]
                val selected = key == iconKey
                Swatch(fill = if (selected) accent else c.surface, selected = selected, modifier = place, onClick = {}) {
                    Icon(icon, null, tint = if (selected) onCollectionColor(accent) else c.ink, modifier = Modifier.size(22.dp))
                }
            }
        }

        bottom()
    }
}
