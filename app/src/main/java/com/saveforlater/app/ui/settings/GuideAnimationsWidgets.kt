package com.saveforlater.app.ui.settings

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saveforlater.app.R
import com.saveforlater.app.data.CollectionEntity
import com.saveforlater.app.ui.IconCatalog
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoCard
import com.saveforlater.app.ui.components.NeoIconButton
import com.saveforlater.app.ui.components.PrivateLockedPane
import com.saveforlater.app.ui.components.neoSurface
import com.saveforlater.app.ui.item.ActionRow
import com.saveforlater.app.ui.item.CollectionChip
import com.saveforlater.app.ui.search.LibraryCard
import com.saveforlater.app.ui.search.SearchBar
import com.saveforlater.app.ui.search.SearchUiState
import com.saveforlater.app.ui.search.SectionTitle
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.ui.theme.NeoPalette
import com.saveforlater.app.ui.theme.onCollectionColor
import com.saveforlater.app.util.s
import java.text.DateFormat
import java.util.Date
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * "What each widget does": one widget at a time, tapped, and what opens. The widgets are redrawn with the sizes they have
 * on a real home screen (measured on an emulator), and the screens they open are built from the app's own components.
 * Same rules as the other guides (docs/GUIDE-ANIMAZIONI.md): 411 x 490. Reference: docs/guide-animations/widget.html.
 */

private const val WG_W = 411f
private const val WG_H = 490f
private const val WG_LOOP = 25000f

/** When each widget's part starts (the last number is the end of the loop). */
private val WG_PARTS = floatArrayOf(0f, 7000f, 14000f, 20000f, WG_LOOP)

private const val TAP_PASTE = 1300f
private const val TAP_SEARCH = 3900f
private const val BACK_SEARCH = 5800f
private const val TAP_OPEN = 8100f
private const val BACK_OPEN = 10000f
private const val TAP_PRIVATE = 11100f
private const val BACK_PRIVATE = 13200f
private const val TAP_ROW = 15300f
private const val BACK_ROW = 17200f
private const val ROW_LEAVES = 18200f
private const val TAP_OLD = 21300f
private const val BACK_OLD = 23800f

private class Tap(val t: Float, val x: Float, val y: Float)

private val BACK_AT = Offset(41f, 43f)

private val WG_TAPS = listOf(
    Tap(TAP_PASTE, 160f, 257f), Tap(TAP_SEARCH, 340f, 257f), Tap(BACK_SEARCH, 355f, 44f),
    Tap(TAP_OPEN, 121f, 321f), Tap(BACK_OPEN, BACK_AT.x, BACK_AT.y),
    Tap(TAP_PRIVATE, 121f, 181f), Tap(BACK_PRIVATE, BACK_AT.x, BACK_AT.y),
    Tap(TAP_ROW, 188f, 209f), Tap(BACK_ROW, BACK_AT.x, BACK_AT.y),
    Tap(TAP_OLD, 205f, 273f), Tap(BACK_OLD, BACK_AT.x, BACK_AT.y),
)

private val WG_HINTS = listOf(
    0f to R.string.widgets_guide_hint_paste, 3200f to R.string.widgets_guide_hint_search,
    7000f to R.string.widgets_guide_hint_open, 10600f to R.string.widgets_guide_hint_private,
    14000f to R.string.widgets_guide_hint_order, 17400f to R.string.widgets_guide_hint_leaves,
    20000f to R.string.widgets_guide_hint_daily,
)

private val WG_NAMES = listOf(
    R.string.widget_quick_save_name, R.string.widget_collections_name, R.string.widget_review_title, R.string.widget_rediscover_title,
)
private val WG_LINES = listOf(
    R.string.widgets_guide_quick, R.string.widgets_guide_pinned, R.string.widgets_guide_review, R.string.widgets_guide_rediscover,
)

private enum class Picture { BREAD, TRAIL, LAKE, CAT, SOUP }

private fun down(t: Float, tap: Float) = t >= tap && t < tap + 250f

/** Position, opacity and "pressed" of the finger: it comes for each tap from the bottom right, then leaves. */
private fun wgFinger(t: Float): Triple<Offset, Float, Boolean> {
    val tap = WG_TAPS.firstOrNull { t > it.t - 700f && t < it.t + 550f } ?: return Triple(Offset(WG_W, WG_H + 200f), 0f, false)
    val near = if (t < tap.t) Ease.transform(seg(t, tap.t - 700f, 580f)) else 1f - Ease.transform(seg(t, tap.t + 280f, 270f))
    val at = lerp(Offset(tap.x + 110f, tap.y + 230f), Offset(tap.x, tap.y), near)
    return Triple(at, (near * 2f).coerceIn(0f, 1f), down(t, tap.t))
}

@Composable
fun WidgetsAnimation(modifier: Modifier = Modifier) {
    val c = Neo.colors
    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = withFrameMillis { it }
        while (true) {
            withFrameMillis { now ->
                clock.floatValue = (clock.floatValue + (now - last).coerceIn(0L, 100L)) % WG_LOOP
                last = now
            }
        }
    }
    val part by remember { derivedStateOf { WG_PARTS.indexOfLast { clock.floatValue >= it }.coerceIn(0, 3) } }
    val frame = RoundedCornerShape(20.dp)

    // The same distance between the picture and the blocks as in the other guides.
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val sc = maxWidth.value / WG_W
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(Dp(WG_H * sc))
                    .neoSurface(fill = c.surfaceMuted, shape = frame, shadowOffset = Dp.Hairline, borderWidth = 2.dp)
                    .clip(frame),
            ) {
                // The picture keeps its proportions whatever text size the phone uses.
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, 1f)) {
                    Box(
                        Modifier
                            .wrapContentSize(Alignment.TopStart, unbounded = true)
                            .size(WG_W.dp, WG_H.dp)
                            .graphicsLayer {
                                scaleX = sc
                                scaleY = sc
                                transformOrigin = TransformOrigin(0f, 0f)
                            },
                    ) {
                        WidgetStage(part, clock)
                        SavedToast(clock)
                        Screens(clock)
                        TouchingFinger(clock)
                        // The picture is not a control: swallow taps so the buttons in it do not react.
                        Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
                    }
                }
            }
        }
        // Numbered blocks like the other guides'; here they are also buttons, and the one being shown is yellow.
        WG_LINES.forEachIndexed { i, line ->
            val chosen = i == part
            val ink = if (chosen) c.onAccent else c.ink
            NeoCard(
                modifier = Modifier.fillMaxWidth(),
                fill = if (chosen) c.accent else c.surface,
                shape = RoundedCornerShape(14.dp),
                borderWidth = 1.5.dp,
                // A tap shows that widget's part.
                onClick = { clock.floatValue = WG_PARTS[i] },
            ) {
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("${i + 1}", style = MaterialTheme.typography.headlineMedium, color = ink)
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append(s(WG_NAMES[i])) }
                            append(": ")
                            append(s(line))
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = ink,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- the widget of the moment

@Composable
private fun WidgetStage(part: Int, clock: FloatState) {
    val c = Neo.colors
    val hint by remember { derivedStateOf { WG_HINTS.last { clock.floatValue >= it.first }.second } }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val t = clock.floatValue
                val arrive = Ease.transform(seg(t, WG_PARTS[part], 450f))
                alpha = min(arrive, 1f - seg(t, WG_PARTS[part + 1] - 300f, 300f))
                translationX = 90f * (1f - arrive) * density
            },
    ) {
        Text(
            s(WG_NAMES[part]),
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp),
            color = c.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().offset(y = 12.dp),
        )
        Text(
            s(hint),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
            color = c.inkMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().offset(y = 46.dp),
        )
        when (part) {
            0 -> QuickWidget(clock)
            1 -> CollectionsDrawing(clock)
            2 -> ReviewDrawing(clock)
            else -> RediscoverDrawing(clock)
        }
    }
}

/** A widget at its real size in dp, enlarged by [k] from its top-left corner. */
@Composable
private fun WidgetFrame(x: Float, y: Float, k: Float, w: Float, h: Float, pressed: Boolean = false, content: @Composable () -> Unit) {
    val c = Neo.colors
    Box(
        Modifier
            .offset(x.dp, y.dp)
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .size(w.dp, h.dp)
            .graphicsLayer {
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = k
                scaleY = k
            },
    ) {
        Box(
            Modifier
                .offset(if (pressed) 2.dp else 0.dp, if (pressed) 2.dp else 0.dp)
                .fillMaxSize()
                .neoSurface(shape = RoundedCornerShape(12.dp), shadowOffset = if (pressed) 2.dp else 4.dp, borderWidth = 2.5.dp, borderColor = c.border),
        )
        content()
    }
}

/** Widgets are written in the phone's own font, not in the app's. */
@Composable
private fun WidgetText(
    text: String,
    size: Float,
    modifier: Modifier = Modifier,
    color: Color = Neo.colors.ink,
    bold: Boolean = true,
) {
    Text(
        text,
        style = TextStyle(fontFamily = FontFamily.Default, fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
private fun QuickWidget(clock: FloatState) {
    val c = Neo.colors
    val paste by remember { derivedStateOf { down(clock.floatValue, TAP_PASTE) } }
    val search by remember { derivedStateOf { down(clock.floatValue, TAP_SEARCH) } }
    WidgetFrame(23f, 190f, 1.45f, 251f, 90f) {
        QuickButton(8f, 173f, c.accent, paste) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.ContentPaste, null, tint = c.onAccent, modifier = Modifier.size(22.dp))
                WidgetText(s(R.string.widget_paste), 14f, color = c.onAccent)
            }
        }
        QuickButton(191f, 50f, c.surface, search) { Icon(Icons.Outlined.Search, null, tint = c.ink, modifier = Modifier.size(24.dp)) }
    }
}

@Composable
private fun QuickButton(x: Float, w: Float, fill: Color, pressed: Boolean, content: @Composable () -> Unit) {
    val move = if (pressed) 3f else 0f
    Box(
        Modifier
            .offset((x + move).dp, (8f + move).dp)
            .size(w.dp, 73.dp)
            .neoSurface(fill = fill, shape = RoundedCornerShape(9.dp), shadowOffset = if (pressed) 0.dp else 3.dp, borderWidth = 2.5.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}

private class Tile(val x: Float, val y: Float, val name: Int, val color: Color, val icon: String, val tap: Float? = null, val private: Boolean = false)

private val WG_TILES = listOf(
    Tile(8f, 8f, R.string.demo_ideas, NeoPalette.Collection[6], "idea", TAP_PRIVATE, private = true),
    Tile(130f, 8f, R.string.demo_memes, NeoPalette.Orange, "laugh"),
    Tile(8f, 108f, R.string.demo_recipes, NeoPalette.Collection[2], "restaurant", TAP_OPEN),
    Tile(130f, 108f, R.string.demo_travel, NeoPalette.Collection[13], "plane"),
)

@Composable
private fun CollectionsDrawing(clock: FloatState) {
    val c = Neo.colors
    WidgetFrame(30f, 105f, 1.4f, 251f, 209f) {
        WG_TILES.forEach { tile ->
            val pressed by remember { derivedStateOf { tile.tap != null && down(clock.floatValue, tile.tap) } }
            val ink = onCollectionColor(tile.color)
            val shape = RoundedCornerShape(11.dp)
            Row(
                Modifier
                    .offset(tile.x.dp, tile.y.dp)
                    .size(112.dp, 92.dp)
                    .clip(shape)
                    .background(tile.color)
                    .background(Color.Black.copy(alpha = if (pressed) 0.18f else 0f))
                    .border(2.5.dp, c.border, shape)
                    .padding(start = 10.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(IconCatalog.get(tile.icon), null, tint = ink, modifier = Modifier.size(22.dp))
                WidgetText(s(tile.name), 13f, Modifier.weight(1f).padding(start = 6.dp), color = ink)
                if (tile.private) Icon(Icons.Outlined.Lock, null, tint = ink, modifier = Modifier.size(14.dp))
            }
        }
    }
}

private class Row5(val picture: Picture, val title: Int, val site: String, val pinned: Boolean = false)

private val WG_ROWS = listOf(
    Row5(Picture.TRAIL, R.string.widget_sample_save_1, "example.org", pinned = true),
    Row5(Picture.CAT, R.string.demo_save_cat, "example.com"),
    Row5(Picture.LAKE, R.string.widget_sample_save_3, "example.net"),
    Row5(Picture.SOUP, R.string.demo_save_soup, "example.org"),
    Row5(Picture.BREAD, R.string.widget_sample_save_2, "example.com"),
)

/** The row the finger opens: once seen, it leaves the list. */
private const val WG_OPENED = 1

@Composable
private fun ReviewDrawing(clock: FloatState) {
    val c = Neo.colors
    val pressed by remember { derivedStateOf { down(clock.floatValue, TAP_ROW) } }
    WidgetFrame(55f, 76f, 1.2f, 250f, 328f) {
        WidgetText(s(R.string.widget_review_title), 15f, Modifier.offset(11.dp, 9.dp))
        WG_ROWS.forEachIndexed { i, row ->
            Box(
                Modifier
                    .offset {
                        val gone = Ease.transform(seg(clock.floatValue, ROW_LEAVES, 600f))
                        val x = if (i == WG_OPENED) 5f - 40f * gone else 5f
                        val y = 32f + 54f * i - if (i > WG_OPENED) 54f * gone else 0f
                        IntOffset((x * density).roundToInt(), (y * density).roundToInt())
                    }
                    .size(240.dp, 50.dp)
                    .graphicsLayer { alpha = if (i == WG_OPENED) 1f - Ease.transform(seg(clock.floatValue, ROW_LEAVES, 600f)) else 1f }
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (i == WG_OPENED && pressed) c.surfaceMuted else Color.Transparent),
            ) {
                DemoPicture(row.picture, Modifier.offset(6.dp, 3.dp).size(44.dp).clip(RoundedCornerShape(8.dp)).border(1.5.dp, c.border, RoundedCornerShape(8.dp)))
                WidgetText(s(row.title), 13f, Modifier.offset(60.dp, 7.dp).width(122.dp))
                WidgetText(row.site, 11f, Modifier.offset(60.dp, 26.dp), color = c.inkMuted, bold = false)
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 6.dp)
                        .background(c.accent, RoundedCornerShape(5.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) { WidgetText(s(if (row.pinned) R.string.widget_pinned else R.string.new_badge), 9f, color = c.onAccent) }
            }
        }
    }
}

@Composable
private fun RediscoverDrawing(clock: FloatState) {
    val c = Neo.colors
    val pressed by remember { derivedStateOf { down(clock.floatValue, TAP_OLD) } }
    WidgetFrame(75f, 100f, 1.65f, 158f, 210f, pressed) {
        WidgetText(s(R.string.widget_rediscover_title), 12f, Modifier.offset(10.dp, 8.dp))
        val shape = RoundedCornerShape(11.dp)
        DemoPicture(Picture.BREAD, Modifier.offset(10.dp, 52.dp).size(138.dp, 92.dp).clip(shape).border(2.5.dp, c.border, shape))
        WidgetText(s(R.string.widget_sample_save_2), 12f, Modifier.offset(10.dp, 170.dp).width(140.dp))
        WidgetText("example.com", 10f, Modifier.offset(10.dp, 188.dp), color = c.inkMuted, bold = false)
    }
}

/** The previews of the made-up saves, drawn on a 480 x 320 sheet and cut to fill the room given. */
@Composable
private fun DemoPicture(picture: Picture, modifier: Modifier) {
    if (picture == Picture.SOUP) {
        BoxWithConstraints(modifier.background(NeoPalette.Yellow), contentAlignment = Alignment.Center) {
            WidgetText("Z", maxHeight.value * 0.5f, color = Color(0xFF111111))
        }
        return
    }
    Canvas(modifier) {
        val k = max(size.width / 480f, size.height / 320f)
        translate((size.width - 480f * k) / 2f, (size.height - 320f * k) / 2f) {
            scale(k, k, pivot = Offset.Zero) {
                fun shape(color: Long, vararg points: Float) = drawPath(
                    Path().apply {
                        moveTo(points[0], points[1])
                        for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
                        close()
                    },
                    Color(color),
                )
                fun back(color: Long) = drawRect(Color(color), size = Size(480f, 320f))
                fun dot(color: Long, x: Float, y: Float, r: Float) = drawCircle(Color(color), r, Offset(x, y))
                when (picture) {
                    Picture.BREAD -> {
                        back(0xFF78422C)
                        drawOval(Color(0xFFE7B45E), Offset(70f, 60f), Size(340f, 210f))
                        listOf(180f to 140f, 250f to 115f, 300f to 175f, 215f to 195f).forEach { (x, y) -> dot(0xFF965A28, x, y, 17f) }
                    }
                    Picture.TRAIL -> {
                        back(0xFF96CAEB)
                        dot(0xFFFFD166, 90f, 80f, 38f)
                        shape(0xFF426952, 100f, 300f, 300f, 100f, 500f, 300f, 500f, 320f, 100f, 320f)
                        shape(0xFFEEF2F5, 210f, 190f, 300f, 100f, 390f, 190f)
                        shape(0xFF5D9669, -40f, 320f, 130f, 190f, 300f, 320f)
                    }
                    Picture.LAKE -> {
                        back(0xFFFACDA0)
                        dot(0xFFFF9650, 140f, 110f, 45f)
                        shape(0xFF466E5A, 110f, 190f, 330f, 110f, 480f, 170f, 480f, 190f)
                        drawRect(Color(0xFF3E7DAA), Offset(0f, 190f), Size(480f, 130f))
                        listOf(210f, 236f, 262f, 288f).forEach { y -> drawLine(Color(0xFFCDE8F0), Offset(130f, y), Offset(360f, y), 5f) }
                    }
                    else -> {
                        back(0xFFD3BCFF)
                        shape(0xFFF5A046, 135f, 135f, 175f, 52f, 220f, 105f)
                        shape(0xFFF5A046, 345f, 135f, 305f, 52f, 260f, 105f)
                        dot(0xFFF5A046, 240f, 180f, 100f)
                        dot(0xFF1E1E1E, 205f, 165f, 13f)
                        dot(0xFF1E1E1E, 275f, 165f, 13f)
                        dot(0xFFE66E82, 240f, 205f, 10f)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- what a tap does

/** The confirmation Android shows after "Paste and save". */
@Composable
private fun SavedToast(clock: FloatState) {
    val c = Neo.colors
    val shape = RoundedCornerShape(26.dp)
    Box(Modifier.offset(y = 355.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .graphicsLayer { val t = clock.floatValue; alpha = min(seg(t, 1600f, 300f), 1f - seg(t, 3100f, 300f)) }
                .shadow(6.dp, shape)
                .background(c.surface, shape)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(28.dp).background(c.accent, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Bookmark, null, tint = c.onAccent, modifier = Modifier.size(16.dp))
            }
            WidgetText(s(R.string.link_saved_to_unsorted), 15f, bold = false)
        }
    }
}

@Composable
private fun Screens(clock: FloatState) {
    Screen(clock, TAP_SEARCH, BACK_SEARCH) { SearchPage() }
    Screen(clock, TAP_OPEN, BACK_OPEN) { CollectionDemoPage() }
    Screen(clock, TAP_PRIVATE, BACK_PRIVATE) { LockedPage() }
    Screen(clock, TAP_ROW, BACK_ROW) {
        ItemPage(Picture.CAT, R.string.demo_save_cat, R.string.demo_memes, NeoPalette.Orange)
    }
    Screen(clock, TAP_OLD, BACK_OLD) {
        ItemPage(Picture.BREAD, R.string.widget_sample_save_2, R.string.demo_recipes, NeoPalette.Collection[2])
    }
}

/** A screen of the app that grows from the point tapped at [open] and shrinks back after the tap at [close]. */
@Composable
private fun Screen(clock: FloatState, open: Float, close: Float, content: @Composable () -> Unit) {
    val c = Neo.colors
    fun amount(t: Float) = min(Ease.transform(seg(t, open + 150f, 400f)), 1f - Ease.transform(seg(t, close + 150f, 350f)))
    val shown by remember { derivedStateOf { amount(clock.floatValue) > 0f } }
    if (!shown) return
    val from = WG_TAPS.first { it.t == open }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val o = amount(clock.floatValue)
                transformOrigin = TransformOrigin(from.x / WG_W, from.y / WG_H)
                scaleX = 0.45f + 0.55f * o
                scaleY = 0.45f + 0.55f * o
                alpha = (o * 1.4f).coerceIn(0f, 1f)
            }
            .background(c.background),
    ) { content() }
}

@Composable
private fun SearchPage() {
    val focus = remember { FocusRequester() }
    SearchBar(query = "", onQueryChange = {}, onCancel = {}, focus = focus)
    Column(
        Modifier.offset(y = 88.dp).wrapContentSize(Alignment.TopStart, unbounded = true).width(WG_W.dp).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        LibraryCard(SearchUiState(collectionCount = 4, saveCount = 6, pinnedCount = 1, tagCount = 0), onShow = {}, onOverview = {})
        SectionTitle(Icons.Outlined.Schedule, s(R.string.recently_saved))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            SaveCard(Picture.CAT, R.string.demo_save_cat, isNew = true)
            SaveCard(Picture.LAKE, R.string.widget_sample_save_3, isNew = true)
        }
    }
}

@Composable
private fun SaveCard(picture: Picture, title: Int, isNew: Boolean, modifier: Modifier = Modifier) {
    DemoSaveCard(
        save = DemoSave(title, "example.com", NeoPalette.Yellow, Icons.Outlined.Folder, isNew),
        isNew = isNew,
        pinned = false,
        modifier = modifier,
        picture = { DemoPicture(picture, Modifier.fillMaxSize()) },
    )
}

@Composable
private fun PageHeader(title: Int, menu: Boolean) {
    Box(Modifier.offset(18.dp, 18.dp)) { NeoIconButton(Icons.AutoMirrored.Filled.ArrowBack, null, onClick = {}) }
    Text(
        s(title),
        style = MaterialTheme.typography.titleLarge,
        color = Neo.colors.ink,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().offset(y = 26.dp),
    )
    if (menu) Box(Modifier.offset(341.dp, 18.dp)) { NeoIconButton(Icons.Filled.MoreVert, null, onClick = {}) }
}

@Composable
private fun CollectionDemoPage() {
    PageHeader(R.string.demo_recipes, menu = true)
    SaveCard(Picture.SOUP, R.string.demo_save_soup, isNew = true, Modifier.offset(21.dp, 96.dp))
    SaveCard(Picture.BREAD, R.string.widget_sample_save_2, isNew = false, Modifier.offset(214.dp, 96.dp))
}

@Composable
private fun LockedPage() {
    PageHeader(R.string.demo_ideas, menu = false)
    Box(Modifier.offset(y = 74.dp).size(WG_W.dp, (WG_H - 74f).dp)) { PrivateLockedPane(onUnlock = {}) }
}

@Composable
private fun ItemPage(picture: Picture, title: Int, collection: Int, color: Color) {
    val c = Neo.colors
    DemoPicture(picture, Modifier.size(WG_W.dp, 172.dp))
    Box(Modifier.offset(18.dp, 18.dp)) { NeoIconButton(Icons.AutoMirrored.Filled.ArrowBack, null, onClick = {}) }
    Box(Modifier.offset(341.dp, 18.dp)) { NeoIconButton(Icons.Outlined.PushPin, null, onClick = {}) }
    Box(Modifier.offset(16.dp, 138.dp).wrapContentSize(Alignment.TopStart, unbounded = true).requiredHeight(420.dp).width(379.dp)) {
        NeoCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("example.com", style = MaterialTheme.typography.labelLarge, color = c.ink)
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(s(title), style = MaterialTheme.typography.headlineMedium, color = c.ink, modifier = Modifier.weight(1f))
                    NeoIconButton(Icons.Filled.Edit, null, onClick = {})
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CollectionChip(
                        CollectionEntity(id = "demo", name = s(collection), color = color.toArgb(), icon = "folder", createdAt = 0, updatedAt = 0),
                    )
                    Text(
                        remember { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date()) },
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.inkMuted,
                    )
                }
                NeoButton(onClick = {}, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(s(R.string.open_link), style = MaterialTheme.typography.titleLarge)
                        Text("example.com", style = MaterialTheme.typography.bodyMedium)
                    }
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF111111)), contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
                ActionRow(onShare = {}, onMove = {}, onDelete = {})
            }
        }
    }
}

// ---------------------------------------------------------------- the finger

@Composable
private fun TouchingFinger(clock: FloatState) {
    // Order from the top: finger, contact circle, page.
    Box(
        Modifier
            .offset {
                val p = wgFinger(clock.floatValue).first
                IntOffset(((p.x - 26f) * density).roundToInt(), ((p.y - 26f) * density).roundToInt())
            }
            .size(52.dp)
            .graphicsLayer { val (_, shown, pressed) = wgFinger(clock.floatValue); alpha = if (pressed) shown else 0f }
            .background(Color.White.copy(alpha = 0.4f), CircleShape)
            .border(2.dp, Color(0xFF111111).copy(alpha = 0.55f), CircleShape),
    )
    Finger(
        Modifier
            .offset {
                val p = wgFinger(clock.floatValue).first
                IntOffset(((p.x - 39f) * density).roundToInt(), ((p.y - 12f) * density).roundToInt())
            }
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .size(78.dp, 170.dp)
            .graphicsLayer {
                val (_, shown, pressed) = wgFinger(clock.floatValue)
                transformOrigin = TransformOrigin(39f / 78f, 12f / 170f)
                rotationZ = -20f
                scaleX = if (pressed) 0.93f else 1f
                scaleY = if (pressed) 0.93f else 1f
                alpha = shown
            },
    )
}
