package com.saveforlater.app.ui.search

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.saveforlater.app.ui.collection.shareItems
import com.saveforlater.app.ui.collection.openItem
import com.saveforlater.app.ui.collection.MoveSheet
import com.saveforlater.app.ui.components.RadialMenu
import com.saveforlater.app.ui.components.RadialAction
import com.saveforlater.app.ui.components.NeoDialog
import com.saveforlater.app.data.ItemEntity
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.outlined.LabelImportant
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saveforlater.app.R
import com.saveforlater.app.data.CollectionWithCount
import com.saveforlater.app.ui.IconCatalog
import com.saveforlater.app.ui.collection.ItemCard
import com.saveforlater.app.ui.components.CollectionTile
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoCard
import com.saveforlater.app.ui.components.NeoIconButton
import com.saveforlater.app.ui.components.TagLabel
import com.saveforlater.app.ui.components.TagDeleteLayer
import com.saveforlater.app.ui.components.neoSurface
import com.saveforlater.app.ui.components.rememberTagDeleteState
import com.saveforlater.app.ui.components.tagColor
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.util.plural
import com.saveforlater.app.util.s
import kotlinx.coroutines.launch

/**
 * Search over the whole library: a field and Cancel on top, the library card (collections, saves, pinned, tags
 * figures that open that part of the library), then either the overview with the newest saves, the matches for what
 * is typed, or the list picked with the library card.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(viewModel: SearchViewModel, onBack: () -> Unit, onOpenCollection: (String) -> Unit, onOpenItem: (String) -> Unit) {
    val c = Neo.colors
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val tagDelete = rememberTagDeleteState()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val moveTargets by viewModel.moveTargets.collectAsStateWithLifecycle()
    var moving by remember { mutableStateOf<ItemEntity?>(null) }
    var deleting by remember { mutableStateOf<ItemEntity?>(null) }
    val menu = remember(viewModel) {
        ItemMenu(
            onOpenItem = onOpenItem,
            open = { openItem(context, it, viewModel::fileUri) },
            move = { moving = it },
            togglePin = viewModel::togglePin,
            share = { shareItems(context, listOf(it), viewModel::fileUri) },
            delete = { deleting = it },
        )
    }

    // Back first closes the keyboard, then leaves the search.
    BackHandler(enabled = state.view != SearchView.OVERVIEW || state.searching) {
        if (state.searching) viewModel.setQuery("") else viewModel.overview()
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .imePadding(),
    ) {
        SearchBar(
            query = state.query,
            onQueryChange = viewModel::setQuery,
            onCancel = {
                keyboard?.hide()
                focusManager.clearFocus()
                onBack()
            },
            focus = focus,
        )
        Box(Modifier.fillMaxWidth().height(c.borderWidth).background(if (c.isDark) c.border else Color(0xFF111111)))

        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "library") {
                LibraryCard(state, onShow = viewModel::showView, onOverview = viewModel::overview)
            }

            if (state.searching) {
                searchResults(state, viewModel, tagDelete, onOpenCollection, menu)
            } else {
                when (state.view) {
                    SearchView.OVERVIEW -> overview(state, menu)
                    SearchView.COLLECTIONS -> collectionsList(state.collections, onOpenCollection)
                    SearchView.SAVES -> {
                        item(key = "filters") { FilterPills(state, viewModel::setFilter) }
                        saveGrid(state.saves, menu)
                    }
                    SearchView.PINNED -> {
                        if (state.pinned.isEmpty()) {
                            item(key = "no-pinned") {
                                EmptyState(Icons.Outlined.PushPin, s(R.string.no_pinned_saves_yet))
                            }
                        } else {
                            saveGrid(state.pinned, menu)
                        }
                    }
                    SearchView.TAGS -> tagsView(state, viewModel, tagDelete, menu)
                }
            }
        }
    }

    TagDeleteLayer(tagDelete, onConfirm = viewModel::deleteTag)

    moving?.let { target ->
        MoveSheet(
            collections = moveTargets.filter { it.id != target.collectionId },
            onDismiss = { moving = null },
            onPick = { viewModel.moveItem(target.id, it) },
        )
    }
    deleting?.let { target ->
        NeoDialog(
            title = s(R.string.delete_this_save),
            message = s(R.string.it_will_be_removed_from_this_device),
            icon = Icons.Outlined.DeleteOutline,
            iconTint = c.danger,
            confirmLabel = s(R.string.delete),
            confirmFill = c.danger,
            confirmContentColor = Color.White,
            dismissLabel = s(R.string.cancel),
            onConfirm = {
                viewModel.deleteItem(target.id)
                true
            },
            onDismiss = { deleting = null },
        )
    }
}

/** What the quick menu of a save in the results can do. */
private class ItemMenu(
    val onOpenItem: (String) -> Unit,
    val open: (ItemEntity) -> Unit,
    val move: (ItemEntity) -> Unit,
    val togglePin: (ItemEntity) -> Unit,
    val share: (ItemEntity) -> Unit,
    val delete: (ItemEntity) -> Unit,
)

/** A save's card with the radial quick menu on a long press, like in a collection. */
@Composable
private fun MenuCard(entry: SearchItem, menu: ItemMenu, modifier: Modifier) {
    val item = entry.item
    val badge = entry.collectionName.takeIf { it.isNotBlank() }?.let { it to Color(entry.collectionColor) }
    RadialMenu(
        actions = listOf(
            RadialAction(Icons.AutoMirrored.Outlined.OpenInNew, s(R.string.open)) { menu.open(item) },
            RadialAction(Icons.AutoMirrored.Outlined.DriveFileMove, s(R.string.move)) { menu.move(item) },
            RadialAction(if (item.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin, if (item.isPinned) s(R.string.unpin) else s(R.string.pin)) { menu.togglePin(item) },
            RadialAction(Icons.Outlined.Share, s(R.string.share)) { menu.share(item) },
            RadialAction(Icons.Outlined.DeleteOutline, s(R.string.delete), danger = true) { menu.delete(item) },
        ),
        enabled = true,
        labelBeside = true,
        preview = { ItemCard(item, onClick = {}, modifier = Modifier.fillMaxSize(), clickable = false, collectionBadge = badge) },
    ) { card, gesture ->
        ItemCard(item, onClick = { menu.onOpenItem(item.id) }, modifier = modifier.then(card), contentModifier = gesture, collectionBadge = badge)
    }
}

// ---------------------------------------------------------------- top bar

private val FieldHeight = 50.dp

@Composable
private fun SearchBar(query: String, onQueryChange: (String) -> Unit, onCancel: () -> Unit, focus: FocusRequester) {
    val c = Neo.colors
    val keyboard = LocalSoftwareKeyboardController.current
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 14.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // The field has a fixed height, the same as the Back button, however much is typed.
        Row(
            Modifier
                .weight(1f)
                .height(FieldHeight)
                .neoSurface(shape = RoundedCornerShape(16.dp), shadowOffset = c.shadowOffset)
                .padding(start = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Outlined.Search, null, tint = c.ink, modifier = Modifier.size(24.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        s(R.string.find_collections_or_saves),
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, letterSpacing = 0.sp),
                        color = c.inkMuted,
                        maxLines = 1,
                        softWrap = false,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.ink, fontSize = 15.sp, letterSpacing = 0.sp),
                    cursorBrush = SolidColor(c.ink),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.danger)
                        .border(2.dp, c.border, RoundedCornerShape(10.dp))
                        .clickable { onQueryChange("") },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Close, s(R.string.clear), tint = Color.White, modifier = Modifier.size(18.dp)) }
            }
        }
        NeoButton(
            onClick = onCancel,
            fill = c.surface,
            contentColor = c.ink,
            modifier = Modifier.height(FieldHeight + c.shadowOffset),
            contentPadding = PaddingValues(horizontal = 14.dp),
        ) { Text(s(R.string.back), style = MaterialTheme.typography.labelLarge, maxLines = 1) }
    }
}

// ---------------------------------------------------------------- library card

@Composable
private fun LibraryCard(state: SearchUiState, onShow: (SearchView) -> Unit, onOverview: () -> Unit) {
    val c = Neo.colors
    val dark = Color(0xFF111111)
    NeoCard(Modifier.fillMaxWidth(), fill = c.accent) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(s(R.string.your_library).uppercase(), style = MaterialTheme.typography.titleMedium, color = dark, modifier = Modifier.weight(1f))
                // Always in place (invisible when there is nothing to reset), so the card never changes height.
                val canReset = state.view != SearchView.OVERVIEW && !state.searching
                Text(
                    s(R.string.reset),
                    style = MaterialTheme.typography.labelMedium,
                    color = dark,
                    modifier = Modifier
                        .graphicsLayer { alpha = if (canReset) 1f else 0f }
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White)
                        .border(2.dp, dark, RoundedCornerShape(10.dp))
                        .clickable(enabled = canReset, onClick = onOverview)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                Stat(Icons.Outlined.Folder, state.collectionCount, s(R.string.collections), state.view == SearchView.COLLECTIONS && !state.searching, Modifier.weight(1f)) { onShow(SearchView.COLLECTIONS) }
                StatDivider()
                Stat(Icons.Outlined.MenuBook, state.saveCount, s(R.string.saves), state.view == SearchView.SAVES && !state.searching, Modifier.weight(1f)) { onShow(SearchView.SAVES) }
                StatDivider()
                Stat(Icons.Outlined.PushPin, state.pinnedCount, s(R.string.pinned), state.view == SearchView.PINNED && !state.searching, Modifier.weight(1f)) { onShow(SearchView.PINNED) }
                StatDivider()
                Stat(Icons.Outlined.Sell, state.tagCount, s(R.string.tags), state.view == SearchView.TAGS && !state.searching, Modifier.weight(1f)) { onShow(SearchView.TAGS) }
            }
        }
    }
}

@Composable
private fun StatDivider() {
    Box(Modifier.width(1.dp).fillMaxSize().padding(vertical = 8.dp).background(Color(0x55111111)))
}

@Composable
private fun Stat(icon: ImageVector, value: Int, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val dark = Color(0xFF111111)
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color.White.copy(alpha = 0.35f) else Color.Transparent)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, tint = dark, modifier = Modifier.size(26.dp))
        Text(value.toString(), style = MaterialTheme.typography.headlineMedium, color = dark)
        Text(label, style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, letterSpacing = 0.sp), color = dark, maxLines = 1, softWrap = false)
    }
}

// ---------------------------------------------------------------- sections

private fun androidx.compose.foundation.lazy.LazyListScope.overview(state: SearchUiState, menu: ItemMenu) {
    if (state.recent.isNotEmpty()) {
        item(key = "recent-title") { SectionTitle(Icons.Outlined.AccessTime, s(R.string.recently_saved)) }
        item(key = "recent-row") {
            // The row runs to the edges of the screen: it is widened past the list's side padding.
            LazyRow(
                Modifier.fullBleed(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(horizontal = 20.dp),
            ) {
                items(state.recent, key = { it.item.id }) { entry ->
                    MenuCard(entry, menu, Modifier.width(176.dp).height(226.dp))
                }
            }
        }
    }
    item(key = "hint") { EmptyState(Icons.Outlined.Search, s(R.string.type_something_to_search), big = true) }
}

private fun androidx.compose.foundation.lazy.LazyListScope.collectionsList(collections: List<CollectionWithCount>, onOpen: (String) -> Unit) {
    if (collections.isEmpty()) {
        item(key = "no-collections") { EmptyState(Icons.Outlined.Folder, s(R.string.no_results_found)) }
        return
    }
    items(collections.chunked(2), key = { row -> "c" + row.first().collection.id }) { row ->
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            row.forEach { entry ->
                CollectionTile(
                    name = entry.collection.name,
                    countLabel = plural(R.plurals.saves_short, entry.itemCount),
                    color = Color(entry.collection.color),
                    icon = IconCatalog.get(entry.collection.icon),
                    isNew = entry.pendingCount > 0,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpen(entry.collection.id) },
                )
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.saveGrid(saves: List<SearchItem>, menu: ItemMenu) {
    items(saves.chunked(2), key = { row -> "s" + row.first().item.id }) { row ->
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            row.forEach { entry -> MenuCard(entry, menu, Modifier.weight(1f)) }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
private fun androidx.compose.foundation.lazy.LazyListScope.tagsView(
    state: SearchUiState,
    viewModel: SearchViewModel,
    tagDelete: com.saveforlater.app.ui.components.TagDeleteState,
    menu: ItemMenu,
) {
    val selected = state.tags.firstOrNull { it.tag.id == state.selectedTagId }
    if (selected == null) {
        item(key = "tags-title") { SectionTitle(Icons.Outlined.Sell, s(R.string.tags)) }
        if (state.tags.isEmpty()) {
            item(key = "no-tags") { EmptyState(Icons.Outlined.Sell, s(R.string.no_tags_yet)) }
        } else {
            item(key = "tags-flow") { TagCloud(state, viewModel, tagDelete) }
        }
    } else {
        item(key = "tag-head") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NeoIconButton(Icons.Filled.ChevronLeft, s(R.string.back), onClick = { viewModel.selectTag(null) })
                TagLabel(
                    name = selected.tag.name,
                    color = tagColor(selected.tag),
                    count = selected.count,
                    tilt = 0f,
                    modifier = Modifier.graphicsLayer { alpha = if (tagDelete.isFlying(selected.tag.id)) 0f else 1f },
                    onLongPress = { bounds -> tagDelete.begin(selected.tag.id, selected.tag.name, tagColor(selected.tag), selected.count, bounds) },
                )
            }
        }
        item(key = "tag-saves-title") { SectionTitle(Icons.Outlined.BookmarkBorder, s(R.string.saves)) }
        saveGrid(state.saves, menu)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagCloud(state: SearchUiState, viewModel: SearchViewModel, tagDelete: com.saveforlater.app.ui.components.TagDeleteState) {
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        state.tags.forEach { entry ->
            Box(
                Modifier
                    .graphicsLayer { alpha = if (tagDelete.isFlying(entry.tag.id)) 0f else 1f }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { viewModel.selectTag(entry.tag.id) },
            ) {
                TagLabel(
                    name = entry.tag.name,
                    color = tagColor(entry.tag),
                    count = entry.count,
                    onLongPress = { bounds -> tagDelete.begin(entry.tag.id, entry.tag.name, tagColor(entry.tag), entry.count, bounds) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
private fun androidx.compose.foundation.lazy.LazyListScope.searchResults(
    state: SearchUiState,
    viewModel: SearchViewModel,
    tagDelete: com.saveforlater.app.ui.components.TagDeleteState,
    onOpenCollection: (String) -> Unit,
    menu: ItemMenu,
) {
    if (state.collections.isEmpty() && state.tags.isEmpty() && state.saves.isEmpty()) {
        item(key = "none") { EmptyState(Icons.Outlined.Search, s(R.string.no_results_found), big = true) }
        return
    }
    if (state.collections.isNotEmpty()) {
        item(key = "r-col-title") { SectionTitle(Icons.Outlined.Folder, s(R.string.collections)) }
        collectionsList(state.collections, onOpenCollection)
    }
    if (state.tags.isNotEmpty()) {
        item(key = "r-tag-title") { SectionTitle(Icons.Outlined.Sell, s(R.string.tags)) }
        item(key = "r-tags") { TagCloud(state, viewModel, tagDelete) }
    }
    if (state.saves.isNotEmpty()) {
        item(key = "r-save-title") { SectionTitle(Icons.Outlined.BookmarkBorder, s(R.string.saves)) }
        saveGrid(state.saves, menu)
    }
}

// ---------------------------------------------------------------- small pieces

@Composable
private fun SectionTitle(icon: ImageVector, text: String) {
    val c = Neo.colors
    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, null, tint = c.ink, modifier = Modifier.size(26.dp))
        Text(text.uppercase(), style = MaterialTheme.typography.titleMedium, color = c.ink)
    }
}

@Composable
private fun EmptyState(icon: ImageVector, text: String, big: Boolean = false) {
    val c = Neo.colors
    Column(
        Modifier.fillMaxWidth().padding(top = if (big) 40.dp else 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, null, tint = c.ink, modifier = Modifier.size(72.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, color = c.inkMuted, textAlign = TextAlign.Center)
    }
}

@Composable
private fun FilterPills(state: SearchUiState, onPick: (SaveFilter) -> Unit) {
    val c = Neo.colors
    val items = listOf(
        Triple(SaveFilter.ALL, null as ImageVector?, s(R.string.all)),
        Triple(SaveFilter.LINKS, Icons.Outlined.Link, s(R.string.links)),
        Triple(SaveFilter.IMAGES, Icons.Outlined.Image, s(R.string.images)),
        Triple(SaveFilter.VIDEOS, Icons.Outlined.PlayArrow, s(R.string.videos)),
        Triple(SaveFilter.FILES, Icons.Outlined.InsertDriveFile, s(R.string.files)),
    ).filter { (filter, _, _) -> filter == SaveFilter.ALL || (state.filterCounts[filter] ?: 0) > 0 }
    LazyRow(Modifier.fullBleed(), horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(horizontal = 20.dp)) {
        items(items, key = { it.first }) { (filter, icon, label) ->
            val on = state.filter == filter
            Row(
                Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (on) c.accent else c.surface)
                    .border(if (on) c.borderWidth else 1.5.dp, if (on) c.border else c.inkMuted.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onPick(filter) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (icon != null) Icon(icon, null, tint = if (on) c.onAccent else c.ink, modifier = Modifier.size(18.dp))
                Text("$label ${state.filterCounts[filter] ?: 0}", style = MaterialTheme.typography.labelLarge, color = if (on) c.onAccent else c.ink)
            }
        }
    }
}

/** For a row that scrolls sideways inside the list: it runs to the edges of the screen, past the list's 20dp side padding. */
private fun Modifier.fullBleed(): Modifier = layout { measurable, constraints ->
    val extra = 20.dp.roundToPx()
    val w = constraints.maxWidth + extra * 2
    val p = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
    layout(constraints.maxWidth, p.height) { p.place(-extra, 0) }
}
