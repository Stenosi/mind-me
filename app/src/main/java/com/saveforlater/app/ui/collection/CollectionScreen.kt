package com.saveforlater.app.ui.collection

import com.saveforlater.app.util.viewableModelType
import com.saveforlater.app.ui.components.driveConnected
import com.saveforlater.app.ui.components.TransferBadge
import com.saveforlater.app.ui.components.transferOf
import com.saveforlater.app.ui.components.rememberDownloader
import androidx.compose.material.icons.outlined.Download
import com.saveforlater.app.ui.item.ModelPreviewBackground
import com.saveforlater.app.ui.components.withNameFmt

import com.saveforlater.app.util.plural

import com.saveforlater.app.R
import com.saveforlater.app.util.s

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material.icons.outlined.Sell
import com.saveforlater.app.ui.item.ActionCell
import com.saveforlater.app.ui.item.divider
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import com.saveforlater.app.ui.components.RadialMenu
import com.saveforlater.app.ui.components.RadialAction
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapVert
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.saveforlater.app.data.CollectionEntity
import com.saveforlater.app.data.ItemEntity
import com.saveforlater.app.data.ItemKind
import com.saveforlater.app.ui.components.NeoBottomSheet
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoCard
import com.saveforlater.app.ui.components.NeoChip
import com.saveforlater.app.ui.components.NeoDialog
import com.saveforlater.app.ui.components.NameText
import com.saveforlater.app.ui.components.withName
import com.saveforlater.app.ui.components.NeoIconButton
import com.saveforlater.app.ui.components.NeoShape
import com.saveforlater.app.ui.components.NeoShapeLarge
import com.saveforlater.app.ui.components.NeoTextField
import com.saveforlater.app.ui.components.PinNotch
import com.saveforlater.app.ui.components.PlayBadge
import com.saveforlater.app.ui.components.SectionLabel
import com.saveforlater.app.ui.components.CollectionPicker
import com.saveforlater.app.ui.components.SortSheet
import com.saveforlater.app.ui.home.SaveLinkResult
import com.saveforlater.app.ui.displayTitle
import com.saveforlater.app.ui.fileGroup
import com.saveforlater.app.ui.icon
import com.saveforlater.app.ui.label
import com.saveforlater.app.ui.stillPreview
import com.saveforlater.app.ui.isVideo
import com.saveforlater.app.ui.placeholderIcon
import com.saveforlater.app.ui.previewModel
import com.saveforlater.app.ui.subtitle
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.ui.theme.NeoPalette
import com.saveforlater.app.ui.usesLetterPlaceholder
import com.saveforlater.app.ui.usesSiteCover
import com.saveforlater.app.ui.components.SiteCover
import com.saveforlater.app.ui.components.LocalPrivacy
import com.saveforlater.app.ui.components.PrivateLockedPane
import com.saveforlater.app.ui.components.SecureWindowWhile
import com.saveforlater.app.util.formatPlayTime
import com.saveforlater.app.util.placeholderInitial

@Composable
fun CollectionScreen(
    viewModel: CollectionViewModel,
    onBack: () -> Unit,
    onOpenItem: (String) -> Unit,
) {
    val c = Neo.colors
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val collection = state.collection?.collection
    val download = rememberDownloader()

    var showMenu by remember { mutableStateOf(false) }
    var showAddLink by remember { mutableStateOf(false) }
    var showSort by remember { mutableStateOf(false) }
    var showShareCollection by remember { mutableStateOf(false) }
    var showMove by remember { mutableStateOf(false) }
    var showDeleteSelected by remember { mutableStateOf(false) }
    var showTags by remember { mutableStateOf(false) }
    var pendingItemDelete by remember { mutableStateOf<ItemEntity?>(null) }
    var moveSingle by remember { mutableStateOf<ItemEntity?>(null) }

    // Back leaves selection mode first, and only then the screen.
    BackHandler(enabled = state.selecting) { viewModel.cancelSelecting() }

    val privacy = LocalPrivacy.current
    // A private collection stays closed (its saves not even composed) until the fingerprint or screen lock is given.
    val lockedHere = privacy.closed && collection?.isPrivate == true
    SecureWindowWhile(enabled = collection?.isPrivate == true && !privacy.appLockOn)
    if (lockedHere) {
        Column(Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.statusBars)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NeoIconButton(Icons.AutoMirrored.Filled.ArrowBack, s(R.string.back), onClick = onBack)
                Text(
                    collection?.name.orEmpty(),
                    style = MaterialTheme.typography.titleLarge,
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            PrivateLockedPane(onUnlock = privacy.unlock)
        }
    } else
    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        if (state.selecting) {
            SelectionBar(
                count = state.selected.size,
                onAll = viewModel::selectAll,
                onDelete = { showDeleteSelected = true },
                onCancel = viewModel::cancelSelecting,
            )
        } else {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NeoIconButton(Icons.AutoMirrored.Filled.ArrowBack, s(R.string.back), onClick = onBack)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        collection?.name.orEmpty(),
                        style = MaterialTheme.typography.titleLarge,
                        color = c.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    // The count of sub-collections line stays hidden until sub-collections exist.
                }
                NeoIconButton(Icons.Filled.MoreVert, s(R.string.menu), onClick = { showMenu = true })
            }
        }

        if (state.loaded && state.items.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(s(R.string.nothing_saved_here_yet), style = MaterialTheme.typography.titleLarge, color = c.ink)
                Text(
                    s(R.string.share_a_link_to_the_app_or_add_one_by),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.inkMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
                )
                NeoButton(onClick = { showAddLink = true }) {
                    Text(s(R.string.add_link), style = MaterialTheme.typography.labelLarge)
                }
            }
        } else {
            // Two cards per row; both take the height of the taller one, as before. A grid lets every card glide to its new
            // place, so the row height is worked out here: each card learns its natural height and takes the larger of its
            // own and its row partner's. The natural heights are cached (per card content and width): measuring them only
            // happens when a card is new or changed, never on every pass of the layout.
            val naturalHeights = remember { HashMap<String, Triple<Any, Int, Int>>() }
            var heightsVersion by remember { mutableIntStateOf(0) }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                // While selecting, the last cards can be scrolled above the bar at the bottom.
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = if (state.selecting) 140.dp else 32.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(state.items, key = { _, it -> it.id }) { index, item ->
                    val partnerId = state.items.getOrNull(index xor 1)?.id
                    Box(
                        Modifier.animateItem(placementSpec = com.saveforlater.app.ui.components.ReorderSpec).layout { measurable, constraints ->
                            heightsVersion // read, so a card re-lays out when a partner's height becomes known
                            val width = constraints.maxWidth
                            val cached = naturalHeights[item.id]
                            val natural = if (cached != null && cached.first == item && cached.second == width) {
                                cached.third
                            } else {
                                val value = measurable.maxIntrinsicHeight(width)
                                naturalHeights[item.id] = Triple(item, width, value)
                                if (cached?.third != value) Snapshot.withoutReadObservation { heightsVersion += 1 }
                                value
                            }
                            val h = maxOf(natural, partnerId?.let { naturalHeights[it]?.third } ?: 0)
                            val placeable = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
                            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                        },
                    ) {
                        RadialMenu(
                            actions = listOf(
                                // A file here on the phone is downloaded; tapping the card is how it is opened.
                                if (item.filePath != null) RadialAction(Icons.Outlined.Download, s(R.string.save_to_phone)) { download(listOf(item)) }
                                else RadialAction(Icons.AutoMirrored.Outlined.OpenInNew, s(R.string.open)) { openItem(context, item, viewModel::fileUri) },
                                RadialAction(Icons.AutoMirrored.Outlined.DriveFileMove, s(R.string.move)) { moveSingle = item },
                                RadialAction(if (item.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin, if (item.isPinned) s(R.string.unpin) else s(R.string.pin)) { viewModel.togglePin(item) },
                                RadialAction(Icons.Outlined.Share, s(R.string.share)) { shareItems(context, listOf(item), viewModel::fileUri) },
                                RadialAction(Icons.Outlined.DeleteOutline, s(R.string.delete), danger = true) { pendingItemDelete = item },
                            ),
                            // While picking several saves a long press does nothing special: tapping selects.
                            enabled = !state.selecting,
                            labelBeside = true,
                            preview = { ItemCard(item, onClick = {}, modifier = Modifier.fillMaxSize(), clickable = false) },
                        ) { card, gesture ->
                            ItemCard(
                                item,
                                onClick = { if (state.selecting) viewModel.toggle(item.id) else onOpenItem(item.id) },
                                modifier = card,
                                contentModifier = gesture,
                                selecting = state.selecting,
                                selected = item.id in state.selected,
                            )
                        }
                    }
                }
            }
        }
    }
    AnimatedVisibility(
        visible = state.selecting,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter),
    ) {
        SelectionActions(
            enabled = state.selected.isNotEmpty(),
            onShare = { shareItems(context, state.items.filter { it.id in state.selected }, viewModel::fileUri) },
            canDownload = state.items.any { it.id in state.selected && it.filePath != null },
            onDownload = { download(state.items.filter { it.id in state.selected }) },
            onMove = { showMove = true },
            onTag = { showTags = true },
        )
    }
    }

    if (showTags) {
        val tags by viewModel.tags.collectAsStateWithLifecycle()
        val links by viewModel.tagLinks.collectAsStateWithLifecycle()
        val count = state.selected.size
        TagSelectionSheet(
            selected = count,
            tags = tags,
            having = state.selected.flatMap { links[it].orEmpty() }.groupingBy { it }.eachCount(),
            onDismiss = { showTags = false },
            onApply = { add, remove ->
                viewModel.tagSelected(add, remove)
                Toast.makeText(context, plural(R.plurals.tags_updated, count), Toast.LENGTH_SHORT).show()
            },
        )
    }

    if (showMenu) {
        MenuSheet(
            onDismiss = { showMenu = false },
            entries = buildList {
                add(MenuEntry(Icons.Outlined.Add, s(R.string.add_link_2)) { showAddLink = true })
                add(MenuEntry(Icons.Outlined.CheckBox, s(R.string.select_links)) { viewModel.startSelecting() })
                add(MenuEntry(Icons.Outlined.Share, s(R.string.share_collection)) { showShareCollection = true })
                add(MenuEntry(Icons.Outlined.SwapVert, s(R.string.sort_saves), value = state.sort.label) { showSort = true })
            },
        )
    }

    if (showAddLink) {
        AddLinkSheet(
            onDismiss = { showAddLink = false },
            onSave = { text -> viewModel.addLink(text) == SaveLinkResult.Saved },
        )
    }

    if (showSort) {
        SortSheet(
            title = s(R.string.sort_saves),
            subtitle = collection?.let { withNameFmt(R.string.remembered_for, it.name, Color(it.color)) },
            options = ItemSort.entries,
            selected = state.sort,
            optionTitle = { it.title },
            onSelect = viewModel::setSort,
            onDismiss = { showSort = false },
        )
    }

    if (showShareCollection && collection != null) {
        ShareCollectionSheet(
            name = collection.name,
            color = Color(collection.color),
            linkCount = state.items.count { it.url != null },
            fileCount = state.items.count { it.filePath != null },
            onDismiss = { showShareCollection = false },
            onShare = { shareCollection(context, collection.name, state.items) },
        )
    }

    if (showMove) {
        MoveSheet(
            collections = state.otherCollections,
            onDismiss = { showMove = false },
            onPick = viewModel::moveSelected,
        )
    }

    moveSingle?.let { target ->
        MoveSheet(
            collections = state.otherCollections,
            onDismiss = { moveSingle = null },
            onPick = { viewModel.moveItem(target.id, it) },
        )
    }

    if (showDeleteSelected) {
        val n = state.selected.size
        NeoDialog(
            title = if (n == 1) s(R.string.delete_this_save) else plural(R.plurals.delete_saves_title, n),
            message = s(
                if (n == 1) { if (driveConnected()) R.string.it_will_be_deleted_everywhere else R.string.it_will_be_removed_from_this_device }
                else { if (driveConnected()) R.string.they_will_be_deleted_everywhere else R.string.they_will_be_removed_from_this_device },
            ),
            icon = Icons.Outlined.DeleteOutline,
            iconTint = c.danger,
            confirmLabel = s(R.string.delete),
            confirmFill = c.danger,
            confirmContentColor = Color.White,
            dismissLabel = s(R.string.cancel),
            onConfirm = {
                viewModel.deleteSelected()
                true
            },
            onDismiss = { showDeleteSelected = false },
        )
    }

    pendingItemDelete?.let { target ->
        NeoDialog(
            title = s(R.string.delete_this_save),
            message = s(if (driveConnected()) R.string.it_will_be_deleted_everywhere else R.string.it_will_be_removed_from_this_device),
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
            onDismiss = { pendingItemDelete = null },
        )
    }
}

/** The actions on the chosen saves, at the bottom of the screen: share, download, move, tag. */
@Composable
private fun SelectionActions(
    enabled: Boolean,
    onShare: () -> Unit,
    /** Only when at least one chosen save has a file. */
    canDownload: Boolean,
    onDownload: () -> Unit,
    onMove: () -> Unit,
    onTag: () -> Unit,
) {
    val c = Neo.colors
    NeoCard(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            ActionCell(s(R.string.share), Icons.Outlined.Share, c.ink, onShare, Modifier.weight(1f), enabled)
            Box(Modifier.divider().background(c.border))
            ActionCell(s(R.string.save_to_phone), Icons.Outlined.Download, c.ink, onDownload, Modifier.weight(1f), canDownload)
            Box(Modifier.divider().background(c.border))
            ActionCell(s(R.string.move), Icons.AutoMirrored.Outlined.DriveFileMove, c.ink, onMove, Modifier.weight(1f), enabled)
            Box(Modifier.divider().background(c.border))
            ActionCell(s(R.string.tag_action), Icons.Outlined.Sell, c.ink, onTag, Modifier.weight(1f), enabled)
        }
    }
}

/** Replaces the header while choosing saves: "N selected", select all, delete and close. */
@Composable
private fun SelectionBar(
    count: Int,
    onAll: () -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
) {
    val c = Neo.colors
    val label = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp)
    // Every button is at least a square, the same size as the icon buttons.
    val pad = PaddingValues(12.dp)
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            s(R.string.selected_count, count),
            style = MaterialTheme.typography.titleMedium,
            color = c.ink,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        NeoButton(onClick = onAll, fill = c.surface, contentColor = c.ink, contentPadding = pad) {
            Text(
                s(R.string.all),
                style = label,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.defaultMinSize(minWidth = 24.dp, minHeight = 24.dp).wrapContentHeight(Alignment.CenterVertically),
            )
        }
        NeoIconButton(Icons.Outlined.DeleteOutline, s(R.string.delete), onClick = onDelete, enabled = count > 0, fill = c.danger, tint = Color.White)
        NeoIconButton(Icons.Filled.Close, s(R.string.cancel_selection), onClick = onCancel)
    }
}

/** Grid card for one saved item. While [selecting], a circle marks it and a yellow frame shows it is chosen. */
@Composable
fun ItemCard(
    item: ItemEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selecting: Boolean = false,
    selected: Boolean = false,
    /** Extra gestures on the card's content (the quick menu's long press). */
    contentModifier: Modifier = Modifier,
    /** False for the lifted copy shown by the quick menu, which must not react to touches. */
    clickable: Boolean = true,
    /** Name and colour of the collection, shown as a badge at the bottom of the picture (used by the search). */
    collectionBadge: Pair<String, Color>? = null,
) {
    val c = Neo.colors
    // A link with a known author shows it ("@name") next to the site's icon, which already says where it comes from.
    val site = if (item.kind == ItemKind.LINK && item.author != null) item.author else item.subtitle()
    val transfer = transferOf(item.id)
    NeoCard(
        modifier = modifier.fillMaxHeight(),
        onClick = if (clickable) onClick else null,
        contentModifier = contentModifier,
        fillHeight = true,
    ) {
        Box(Modifier.fillMaxHeight()) {
            Column(Modifier.fillMaxHeight()) {
                Box(
                    Modifier.fillMaxWidth().height(108.dp).background(c.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    // The initial sits under the image, so it stays visible while loading or if loading fails.
                    // Video links skip it: the translucent Play badge would show the letter through it.
                    if (item.usesSiteCover) {
                        SiteCover(item.favicon!!, size = 64.dp)
                    } else if (item.usesLetterPlaceholder) {
                        Text(
                            placeholderInitial(item.title, item.url, site),
                            style = MaterialTheme.typography.displayLarge,
                            color = c.onAccent,
                        )
                    } else {
                        Icon(item.placeholderIcon(), null, tint = c.onAccent, modifier = Modifier.size(48.dp))
                    }
                    if (item.previewModel() != null) {
                        // A 3D model's picture is shown whole, as the user framed it, on its own backdrop.
                        val isModel = viewableModelType(item.filePath) != null
                        AsyncImage(
                            model = item.stillPreview(),
                            contentDescription = null,
                            contentScale = if (isModel) ContentScale.Fit else ContentScale.Crop,
                            modifier = Modifier.matchParentSize().then(if (isModel) Modifier.background(ModelPreviewBackground) else Modifier),
                        )
                    }
                    // Link videos show the site's own picture as it is; only video files get the app's play badge.
                    if (item.kind == ItemKind.VIDEO) PlayBadge(Modifier.align(Alignment.Center), size = 44.dp)
                    if (collectionBadge != null && transfer == null) {
                        NeoChip(
                            collectionBadge.first,
                            fill = collectionBadge.second,
                            contentColor = Color(0xFF111111),
                            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp).widthIn(max = 130.dp),
                        )
                    }
                    item.durationMs?.takeIf { transfer == null }?.let { length ->
                        Text(
                            formatPlayTime(length),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(6.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xB3000000))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    transfer?.let { TransferBadge(it, Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(6.dp)) }
                    if (item.isPending && !selecting) {
                        NeoChip(
                            s(R.string.new_badge),
                            shimmer = true,
                            fill = c.ink,
                            contentColor = c.background,
                            modifier = Modifier.align(Alignment.TopStart).padding(6.dp).rotate(-8f),
                        )
                    }
                    if (item.isPinned && !selecting) PinNotch(Modifier.align(Alignment.TopEnd))
                    if (selecting) {
                        Box(
                            Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(if (selected) c.accent else Color.White)
                                .border(2.dp, Color(0xFF111111), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(Icons.Filled.Check, s(R.string.selected), tint = Color(0xFF111111), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                // Extra height from a taller neighbour goes between the title and the source line.
                Column(Modifier.weight(1f).padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        item.displayTitle(),
                        style = MaterialTheme.typography.titleMedium,
                        color = c.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (item.kind == ItemKind.LINK || item.kind == ItemKind.TEXT) {
                            Box(Modifier.size(14.dp).clip(CircleShape).background(c.surfaceMuted)) {
                                if (item.kind == ItemKind.LINK && item.favicon != null) {
                                    AsyncImage(
                                        model = item.favicon,
                                        contentDescription = null,
                                        modifier = Modifier.matchParentSize(),
                                    )
                                }
                            }
                        } else {
                            val groupIcon = item.fileGroup().icon
                            if (groupIcon != null) {
                                Icon(groupIcon, null, tint = c.inkMuted, modifier = Modifier.size(16.dp))
                            } else {
                                // Files of no known family: a dot in the app's yellow.
                                Box(Modifier.size(14.dp).clip(CircleShape).background(c.accent))
                            }
                        }
                        Text(
                            site,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (selected) {
                Box(Modifier.matchParentSize().border(4.dp, c.accent, NeoShapeLarge))
            }
        }
    }
}

class MenuEntry(
    val icon: ImageVector,
    val label: String,
    val value: String? = null,
    val danger: Boolean = false,
    val action: () -> Unit,
)

/** Bottom sheet listing the collection's actions: icon, label, optional current value with a chevron. */
@Composable
fun MenuSheet(onDismiss: () -> Unit, entries: List<MenuEntry>) {
    val c = Neo.colors
    NeoBottomSheet(onDismiss = onDismiss, skipPartiallyExpanded = false) { close ->
        Column(Modifier.navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            entries.forEachIndexed { index, entry ->
                val tint = if (entry.danger) c.danger else c.ink
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable {
                            close()
                            entry.action()
                        }
                        .padding(vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Icon(entry.icon, null, tint = tint, modifier = Modifier.size(26.dp))
                    Text(entry.label, style = MaterialTheme.typography.titleMedium, color = tint, modifier = Modifier.weight(1f))
                    if (entry.value != null) {
                        Text(entry.value, style = MaterialTheme.typography.bodyLarge, color = c.inkMuted)
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.inkMuted)
                    }
                }
                if (index < entries.lastIndex) {
                    Box(Modifier.fillMaxWidth().height(if (c.isDark) 1.dp else 2.dp).background(c.border))
                }
            }
        }
    }
}

/** "Add Link" sheet: one field with a paste button and a Save button, disabled until something is typed. */
@Composable
private fun AddLinkSheet(onDismiss: () -> Unit, onSave: (String) -> Boolean) {
    val c = Neo.colors
    val clipboard = LocalClipboardManager.current
    var text by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }
    NeoBottomSheet(onDismiss = onDismiss) { close ->
        Column(
            Modifier.imePadding().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SectionLabel(s(R.string.link_url))
            NeoTextField(
                value = text,
                onValueChange = {
                    text = it
                    invalid = false
                },
                placeholder = s(R.string.paste_link_to_save),
                isUrl = true,
                trailing = {
                    Icon(
                        Icons.Outlined.ContentPaste, s(R.string.paste_from_clipboard),
                        tint = c.ink,
                        modifier = Modifier.clickable {
                            clipboard.getText()?.text?.let {
                                text = it.trim()
                                invalid = false
                            }
                        },
                    )
                },
            )
            if (invalid) {
                Text(s(R.string.please_enter_a_valid_http_or_https_lin), style = MaterialTheme.typography.bodyMedium, color = c.danger)
            }
            NeoButton(
                onClick = { if (onSave(text)) close() else invalid = true },
                enabled = text.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(s(R.string.save_link), style = MaterialTheme.typography.labelLarge) }
        }
    }
}

/** Destination picker for moving the selected saves. */
@Composable
fun MoveSheet(collections: List<CollectionEntity>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val c = Neo.colors
    NeoBottomSheet(onDismiss = onDismiss) { close ->
        Column(
            Modifier
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(s(R.string.move_to), style = MaterialTheme.typography.headlineMedium, color = c.ink, modifier = Modifier.padding(bottom = 8.dp))
            if (collections.isEmpty()) {
                Text(s(R.string.there_are_no_other_collections_yet), style = MaterialTheme.typography.bodyLarge, color = c.inkMuted)
            }
            CollectionPicker(
                collections,
                onPick = {
                    onPick(it.id)
                    close()
                },
                maxHeight = 420.dp,
            )
        }
    }
}

/**
 * "Choose what to share" sheet. Both choices are the same until sub-collections exist; they are kept
 * so the sheet matches the reference app (see the TODO about reviewing collection sharing).
 */
@Composable
fun ShareCollectionSheet(
    name: String,
    color: Color,
    linkCount: Int,
    fileCount: Int,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
) {
    val c = Neo.colors
    var choice by remember { mutableStateOf<Int?>(null) }
    val countText = plural(R.plurals.links_count, linkCount)
    NeoBottomSheet(onDismiss = onDismiss) { close ->
        Column(
            Modifier.navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(s(R.string.choose_what_to_share), style = MaterialTheme.typography.headlineMedium, color = c.ink, textAlign = TextAlign.Center)
            NameText(
                withNameFmt(R.string.share_sharing, name, color),
                MaterialTheme.typography.bodyLarge,
                c.inkMuted,
                textAlign = TextAlign.Center,
            )
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ShareChoice(
                    selected = choice == 0,
                    iconFill = NeoPalette.Purple,
                    icon = Icons.Outlined.Folder,
                    title = s(R.string.root_only),
                    count = countText,
                    description = s(R.string.share_only_the_top_level_links_in_this),
                    onClick = { choice = 0 },
                    modifier = Modifier.weight(1f),
                )
                ShareChoice(
                    selected = choice == 1,
                    iconFill = NeoPalette.Yellow,
                    icon = Icons.Outlined.Layers,
                    title = s(R.string.all_links),
                    count = s(R.string.count_incl_sub, countText),
                    description = s(R.string.share_all_links_in_this_collection_and),
                    onClick = { choice = 1 },
                    modifier = Modifier.weight(1f),
                )
            }
            if (fileCount > 0) {
                Text(
                    plural(R.plurals.files_not_included, fileCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.inkMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            NeoButton(
                onClick = {
                    onShare()
                    close()
                },
                enabled = choice != null && linkCount > 0,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            ) { Text(s(R.string.share_now), style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@Composable
private fun ShareChoice(
    selected: Boolean,
    iconFill: Color,
    icon: ImageVector,
    title: String,
    count: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Neo.colors
    NeoCard(
        modifier = modifier,
        shape = NeoShape,
        fill = if (selected) c.accent.copy(alpha = 0.28f).compositeOver(c.surface) else c.surface,
        onClick = onClick,
    ) {
        Box(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)).background(iconFill).border(2.dp, Color(0xFF111111), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) { Icon(icon, null, tint = Color(0xFF111111), modifier = Modifier.size(30.dp)) }
                Text(title, style = MaterialTheme.typography.titleLarge, color = c.ink, textAlign = TextAlign.Center)
                Text(count, style = MaterialTheme.typography.bodyMedium, color = c.inkMuted, textAlign = TextAlign.Center, minLines = 3)
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.border.copy(alpha = 0.4f)))
                Text(description, style = MaterialTheme.typography.bodyMedium, color = c.inkMuted, textAlign = TextAlign.Center, minLines = 4)
            }
            if (selected) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(c.accent)
                        .border(2.dp, Color(0xFF111111), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Check, s(R.string.selected), tint = Color(0xFF111111), modifier = Modifier.size(18.dp)) }
            }
        }
    }
}

/** Sends the links of the whole collection as text (files are left out for now). */
fun shareCollection(context: android.content.Context, name: String, items: List<ItemEntity>) {
    val links = items.mapNotNull { it.url }
    if (links.isEmpty()) return
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, name)
        putExtra(Intent.EXTRA_TEXT, name + "\n\n" + links.joinToString("\n"))
    }
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** Shares the chosen saves: the links as text, or the files themselves when there are any. */
fun shareItems(context: android.content.Context, items: List<ItemEntity>, fileUri: (String) -> android.net.Uri) {
    if (items.isEmpty()) return
    val links = items.mapNotNull { it.url ?: it.description }
    val files = items.mapNotNull { it.filePath }
    val send = if (files.isEmpty()) {
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, links.joinToString("\n"))
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(files.map { fileUri(it) }))
            if (links.isNotEmpty()) putExtra(Intent.EXTRA_TEXT, links.joinToString("\n"))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** "Open" of the quick menu: a link opens its site, a file opens in the app that can read it, a note opens its page. */
fun openItem(context: android.content.Context, item: ItemEntity, fileUri: (String) -> android.net.Uri) {
    val intent = when {
        item.url != null -> Intent(Intent.ACTION_VIEW, android.net.Uri.parse(item.url))
        item.filePath != null -> Intent(Intent.ACTION_VIEW)
            .setDataAndType(fileUri(item.filePath), item.mime ?: "*/*")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        else -> return
    }
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
