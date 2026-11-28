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
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.Train
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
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
import androidx.compose.ui.unit.sp
import com.saveforlater.app.R
import com.saveforlater.app.ui.components.CollectionTile
import com.saveforlater.app.ui.components.NeoIconButton
import com.saveforlater.app.ui.components.TagLabel
import com.saveforlater.app.ui.components.neoSurface
import com.saveforlater.app.ui.search.FilterPills
import com.saveforlater.app.ui.search.LibraryCard
import com.saveforlater.app.ui.search.SaveFilter
import com.saveforlater.app.ui.search.SearchBar
import com.saveforlater.app.ui.search.SearchUiState
import com.saveforlater.app.ui.search.SearchView
import com.saveforlater.app.ui.search.SectionTitle
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.ui.theme.NeoPalette
import com.saveforlater.app.util.plural
import com.saveforlater.app.util.s
import kotlin.math.roundToInt

/*
 * Search guide: the magnifier, typing, the library card with its filters, and a tag. The screen is built from the search's
 * own pieces, at fixed places; the places the finger touches that depend on a word are measured from it.
 * Same rules as the other guides (docs/GUIDE-ANIMAZIONI.md): 411 x 490, and the view follows the finger.
 */

private const val SR_LOOP_MS = 15600f
private const val SR_W = 411f
private const val SR_H = 850f
private const val SR_VIEW_H = 490f
private const val SR_TOP = 32f
/** Where what is below the library card starts. */
private const val Y_BODY = 340f

private class QWay(val t: Float, val p: Offset, val a: Float)

private val SR_PRESSES = listOf(1300f, 2600f, 6500f, 7800f, 9200f, 10800f, 12200f)

private fun searchWays(clear: Offset, videos: Offset, tag: Offset): List<QWay> {
    val start = Offset(300f, 480f)
    val lens = Offset(363f, 77f)
    val field = Offset(150f, 78f)
    val away = Offset(330f, 700f)
    val saves = Offset(161f, 255f)
    val tags = Offset(329f, 255f)
    return listOf(
        QWay(100f, start, 0f), QWay(300f, start, 1f), QWay(1200f, lens, 1f), QWay(1700f, lens, 1f),
        QWay(2500f, field, 1f), QWay(3600f, field, 1f), QWay(4000f, away, 0f), QWay(5700f, away, 0f),
        QWay(6400f, clear, 1f), QWay(6900f, clear, 1f), QWay(7700f, saves, 1f), QWay(8200f, saves, 1f),
        QWay(9100f, videos, 1f), QWay(9700f, videos, 1f), QWay(10700f, tags, 1f), QWay(11200f, tags, 1f),
        QWay(12100f, tag, 1f), QWay(12600f, tag, 1f), QWay(13300f, Offset(360f, 800f), 0f),
    )
}

/** Height the camera looks at, over time. */
private val SR_CAMERA = listOf(
    0f to 277f, 3800f to 277f, 4600f to 590f, 5400f to 590f, 6200f to 277f, 8200f to 277f, 8800f to 380f, 10000f to 380f,
    10500f to 277f, 12600f to 277f, 13300f to 480f,
)

/** Finger position and opacity at [t]. */
private fun searchFinger(ways: List<QWay>, t: Float): Pair<Offset, Float> {
    if (t <= ways.first().t) return ways.first().p to ways.first().a
    for (k in 1 until ways.size) {
        if (t <= ways[k].t) {
            val a = ways[k - 1]
            val b = ways[k]
            val e = Ease.transform(seg(t, a.t, b.t - a.t))
            return lerp(a.p, b.p, e) to (a.a + (b.a - a.a) * e)
        }
    }
    return ways.last().p to ways.last().a
}

private fun searchPress(t: Float): Float =
    SR_PRESSES.sumOf { (seg(t, it, 150f) - seg(t, it + 150f, 150f)).toDouble() }.toFloat().coerceIn(0f, 1f)

private fun searchLook(t: Float): Float {
    val next = SR_CAMERA.indexOfFirst { t <= it.first }
    if (next == 0) return SR_CAMERA[0].second
    if (next < 0) return SR_CAMERA.last().second
    val (t0, y0) = SR_CAMERA[next - 1]
    val (t1, y1) = SR_CAMERA[next]
    return y0 + (y1 - y0) * Ease.transform(seg(t, t0, t1 - t0))
}

private val SAVE_TRIP = DemoSave(R.string.demo_save_trip, "tripnotes.example", NeoPalette.Collection[5], Icons.Outlined.Luggage, false)
private val SAVE_PLAYLIST = DemoSave(R.string.demo_save_playlist, "videos.example", NeoPalette.Collection[6], Icons.Filled.PlayCircle, false)
private val SAVE_TRAIN = DemoSave(R.string.demo_save_train, "railhelp.example", Color(0xFFC0DD97), Icons.Outlined.Train, false)
private val SAVE_MOUNTAIN = DemoSave(R.string.demo_save_mountain, "hikingnotes.example", NeoPalette.Collection[1], Icons.Filled.PlayCircle, false)

private class DemoTag(val name: Int, val color: Color, val count: Int)

private val TAG_TRIP = DemoTag(R.string.demo_tag_trip, NeoPalette.Collection[5], 3)
private val TAG_ROW_1 = listOf(TAG_TRIP, DemoTag(R.string.demo_tag_summer, NeoPalette.Collection[2], 2), DemoTag(R.string.demo_tag_beach, Color(0xFFC0DD97), 1))
private val TAG_ROW_2 = listOf(DemoTag(R.string.demo_tag_ideas, NeoPalette.Collection[6], 4), DemoTag(R.string.demo_tag_hotel, NeoPalette.Collection[7], 2))

@Composable
fun SearchAnimation(modifier: Modifier = Modifier) {
    val c = Neo.colors
    val loop = rememberInfiniteTransition(label = "searchGuideLoop")
    val clock: State<Float> = loop.animateFloat(
        initialValue = 0f,
        targetValue = SR_LOOP_MS,
        animationSpec = infiniteRepeatable(tween(SR_LOOP_MS.toInt(), easing = LinearEasing), RepeatMode.Restart),
        label = "searchGuideClock",
    )
    val frame = RoundedCornerShape(20.dp)

    // Places that depend on the length of a word, worked out as the pieces lay themselves out.
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.typography.labelLarge
    val density = LocalDensity.current
    fun textWidth(text: String) = with(density) { measurer.measure(text, label).size.width.toDp().value }
    val backWidth = textWidth(s(R.string.back)) + 28f + c.shadowOffset.value
    val clear = Offset(SR_W - 16f - backWidth - 10f - 23f, 78f)
    val allPill = textWidth("${s(R.string.all)} 4") + 28f
    val photosPill = textWidth("${s(R.string.photos)} 1") + 52f
    val videosPill = textWidth("${s(R.string.videos)} 2") + 52f
    val videos = Offset(20f + allPill + 10f + photosPill + 10f + videosPill / 2f, Y_BODY + 19f)
    val rowWidths = TAG_ROW_1.map { textWidth("#" + s(it.name)) + 69f }
    val tag = Offset(20f + (371f - rowWidths.sum() - 28f) / 2f + rowWidths[0] / 2f, Y_BODY + 58f)
    val ways = remember(clear, videos, tag) { searchWays(clear, videos, tag) }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val sc = maxWidth.value / SR_W
        Box(
            Modifier
                .fillMaxWidth()
                .height(Dp(SR_VIEW_H * sc))
                .neoSurface(fill = c.background, shape = frame, shadowOffset = Dp.Hairline, borderWidth = 2.dp)
                .clip(frame),
        ) {
            Box(
                Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .size(SR_W.dp, SR_H.dp)
                    .graphicsLayer {
                        val t = clock.value
                        scaleX = sc
                        scaleY = sc
                        transformOrigin = TransformOrigin(0f, 0f)
                        alpha = seg(t, 0f, 300f) * (1f - seg(t, SR_LOOP_MS - 400f, 400f))
                    },
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationY = (SR_VIEW_H / 2f - searchLook(clock.value)).coerceIn(SR_VIEW_H - SR_H, -SR_TOP) * this.density
                        },
                ) {
                    SearchHome()
                    SearchPage(clock)

                    // Order from the top: finger, contact circle, page.
                    Box(
                        Modifier
                            .offset {
                                val p = searchFinger(ways, clock.value).first
                                IntOffset(((p.x - 26f) * this.density).roundToInt(), ((p.y - 26f) * this.density).roundToInt())
                            }
                            .size(52.dp)
                            .graphicsLayer {
                                val t = clock.value
                                val p = searchPress(t)
                                scaleX = p
                                scaleY = p
                                alpha = searchFinger(ways, t).second
                            }
                            .background(Color.White.copy(alpha = 0.4f), CircleShape)
                            .border(2.dp, Color(0xFF111111).copy(alpha = 0.55f), CircleShape),
                    )
                    Finger(
                        Modifier
                            .offset {
                                val p = searchFinger(ways, clock.value).first
                                IntOffset(((p.x - 39f) * this.density).roundToInt(), ((p.y - 12f) * this.density).roundToInt())
                            }
                            .size(78.dp, 170.dp)
                            .graphicsLayer {
                                val t = clock.value
                                val press = searchPress(t)
                                transformOrigin = TransformOrigin(39f / 78f, 12f / 170f)
                                rotationZ = -20f
                                scaleX = 1f - 0.07f * press
                                scaleY = 1f - 0.07f * press
                                alpha = searchFinger(ways, t).second
                            },
                    )

                    Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
                }
            }
        }
    }
}

/** The home screen the search is opened from. */
@Composable
private fun SearchHome() {
    Column(Modifier.fillMaxSize().padding(top = 41.dp)) { DemoHomeHeader() }
    CollectionTile(
        name = s(R.string.demo_travel),
        countLabel = plural(R.plurals.saves_short, 8),
        color = NeoPalette.Orange,
        icon = Icons.Outlined.Flight,
        modifier = Modifier.offset(20.dp, 399.dp).width(TILE_W.dp),
    )
    CollectionTile(
        name = s(R.string.demo_sport),
        countLabel = plural(R.plurals.saves_short, 5),
        color = NeoPalette.Collection[12],
        icon = Icons.Outlined.SportsSoccer,
        modifier = Modifier.offset(213.5.dp, 399.dp).width(TILE_W.dp),
    )
}

private enum class Body { RECENT, RESULTS, SAVES, TAGS, ONE_TAG }

/** The search screen: field, library card and, below it, whatever the finger has asked for. */
@Composable
private fun SearchPage(clock: State<Float>) {
    val c = Neo.colors
    val word = s(R.string.demo_search_word)
    val count by remember(word) {
        derivedStateOf {
            val t = clock.value
            if (t < 3000f || t >= 6600f) 0 else (((t - 3000f) / 200f).toInt() + 1).coerceAtMost(word.length)
        }
    }
    val body by remember(word) {
        derivedStateOf {
            val t = clock.value
            when {
                t >= 3000f && t < 6600f -> Body.RESULTS
                t < 7900f -> Body.RECENT
                t < 10900f -> Body.SAVES
                t < 12300f -> Body.TAGS
                else -> Body.ONE_TAG
            }
        }
    }
    val caret by remember { derivedStateOf { val t = clock.value; t in 2700f..6600f && (t / 450f).toInt() % 2 == 0 } }
    val videosOnly by remember { derivedStateOf { clock.value >= 9300f } }
    val typed = word.take(count)
    val measurer = rememberTextMeasurer()
    val fieldStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, letterSpacing = 0.sp)
    val typedWidth = with(LocalDensity.current) { measurer.measure(typed, fieldStyle).size.width.toDp() }
    val focus = remember { FocusRequester() }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val t = clock.value
                translationX = SR_W * (1f - Ease.transform(seg(t, 1500f, 350f))) * density
                alpha = if (t >= 1500f) 1f else 0f
            }
            .background(c.background),
    ) {
        Box(Modifier.offset(y = 41.dp).width(SR_W.dp)) { SearchBar(query = typed, onQueryChange = {}, onCancel = {}, focus = focus) }
        if (caret) Box(Modifier.offset(61.dp + typedWidth, 67.dp).size(2.dp, 22.dp).background(c.ink))
        Box(Modifier.offset(y = 121.dp).size(SR_W.dp, c.borderWidth).background(if (c.isDark) c.border else Color(0xFF111111)))
        Box(Modifier.offset(20.dp, 143.dp).width(371.dp)) {
            LibraryCard(
                SearchUiState(
                    query = typed,
                    view = when (body) {
                        Body.SAVES -> SearchView.SAVES
                        Body.TAGS, Body.ONE_TAG -> SearchView.TAGS
                        else -> SearchView.OVERVIEW
                    },
                    collectionCount = 6,
                    saveCount = 48,
                    pinnedCount = 5,
                    tagCount = 5,
                ),
                onShow = {},
                onOverview = {},
            )
        }
        when (body) {
            Body.RECENT -> {
                Title(Icons.Outlined.AccessTime, s(R.string.recently_saved), Y_BODY)
                Cards(listOf(SAVE_TRIP, SAVE_PLAYLIST), Y_BODY + 36f)
            }
            Body.RESULTS -> {
                Title(Icons.Outlined.Folder, s(R.string.collections), Y_BODY)
                CollectionTile(
                    name = s(R.string.demo_trips),
                    countLabel = plural(R.plurals.saves_short, 8),
                    color = NeoPalette.Orange,
                    icon = Icons.Outlined.Flight,
                    modifier = Modifier.offset(20.dp, (Y_BODY + 34f).dp).width(TILE_W.dp),
                )
                Title(Icons.Outlined.Sell, s(R.string.tags), Y_BODY + 184f)
                Box(Modifier.offset(20.dp, (Y_BODY + 220f).dp)) { Tag(TAG_TRIP) }
                Title(Icons.Outlined.BookmarkBorder, s(R.string.saves), Y_BODY + 270f)
                Cards(listOf(SAVE_TRIP, SAVE_PLAYLIST), Y_BODY + 306f)
            }
            Body.SAVES -> {
                Box(Modifier.offset(20.dp, Y_BODY.dp).width(371.dp)) {
                    FilterPills(
                        SearchUiState(
                            view = SearchView.SAVES,
                            filter = if (videosOnly) SaveFilter.VIDEOS else SaveFilter.ALL,
                            filterCounts = mapOf(SaveFilter.ALL to 4, SaveFilter.PHOTOS to 1, SaveFilter.VIDEOS to 2, SaveFilter.WEB to 1),
                        ),
                        onPick = {},
                    )
                }
                Cards(
                    if (videosOnly) listOf(SAVE_PLAYLIST, SAVE_MOUNTAIN) else listOf(SAVE_TRIP, SAVE_PLAYLIST, SAVE_TRAIN, SAVE_MOUNTAIN),
                    Y_BODY + 54f,
                )
            }
            Body.TAGS -> {
                Title(Icons.Outlined.Sell, s(R.string.tags), Y_BODY)
                listOf(TAG_ROW_1, TAG_ROW_2).forEachIndexed { line, tags ->
                    Row(
                        Modifier.offset(20.dp, (Y_BODY + 42f + 50f * line).dp).width(371.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                    ) { tags.forEach { Tag(it) } }
                }
            }
            Body.ONE_TAG -> {
                Box(Modifier.offset(20.dp, Y_BODY.dp)) { NeoIconButton(Icons.Filled.ChevronLeft, null, onClick = {}) }
                Box(Modifier.offset(84.dp, (Y_BODY + 8f).dp)) { Tag(TAG_TRIP, tilt = 0f) }
                Title(Icons.Outlined.BookmarkBorder, s(R.string.saves), Y_BODY + 66f)
                Cards(listOf(SAVE_TRIP, SAVE_PLAYLIST, SAVE_TRAIN), Y_BODY + 102f)
            }
        }
    }
}

/** A section title whose text row starts at [y] (the real one keeps some room above itself). */
@Composable
private fun Title(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, y: Float) {
    Box(Modifier.offset(20.dp, (y - 10f).dp)) { SectionTitle(icon, text) }
}

@Composable
private fun Tag(tag: DemoTag, tilt: Float = -2f) {
    TagLabel(name = s(tag.name), color = tag.color, count = tag.count, tilt = tilt)
}

/** Saves in two columns from [top]. */
@Composable
private fun Cards(saves: List<DemoSave>, top: Float) {
    saves.forEachIndexed { i, save ->
        DemoSaveCard(
            save = save,
            isNew = false,
            pinned = false,
            modifier = Modifier.offset((if (i % 2 == 0) 21 else 214).dp, (top + 194f * (i / 2)).dp),
        )
    }
}
