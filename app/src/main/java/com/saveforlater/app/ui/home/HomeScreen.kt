package com.saveforlater.app.ui.home

import com.saveforlater.app.ui.components.driveConnected
import com.saveforlater.app.ui.components.LocalPrivacy
import com.saveforlater.app.ui.components.withNameFmt

import com.saveforlater.app.util.plural

import com.saveforlater.app.R
import com.saveforlater.app.util.s

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saveforlater.app.data.CollectionWithCount
import com.saveforlater.app.ui.IconCatalog
import com.saveforlater.app.ui.components.CollectionTile
import com.saveforlater.app.ui.components.RadialAction
import com.saveforlater.app.ui.components.RadialMenu
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Share
import kotlinx.coroutines.launch
import com.saveforlater.app.ui.components.NeoBottomSheet
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoCard
import com.saveforlater.app.ui.components.NeoDialog
import com.saveforlater.app.ui.components.withName
import com.saveforlater.app.ui.components.SortSheet
import com.saveforlater.app.ui.components.NeoIconButton
import com.saveforlater.app.ui.components.NeoTextField
import com.saveforlater.app.ui.theme.Neo

@Composable
fun HomeScreen(viewModel: HomeViewModel, onOpenCollection: (String) -> Unit, onOpenSettings: () -> Unit, onOpenSearch: () -> Unit) {
    val c = Neo.colors
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var link by rememberSaveable { mutableStateOf("") }
    var showNewCollection by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<CollectionWithCount?>(null) }

    var showSort by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<com.saveforlater.app.data.CollectionEntity?>(null) }
    var shareTarget by remember { mutableStateOf<Pair<com.saveforlater.app.data.CollectionEntity, List<com.saveforlater.app.data.ItemEntity>>?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // Title and text of the error dialog currently shown, if any.
    var problem by remember { mutableStateOf<Pair<String, String>?>(null) }

    /** Saves [text] to Unsorted, or explains in a dialog why it cannot. Returns true when saved. */
    fun quickSave(text: String, whenEmpty: Pair<String, String>, whenInvalid: Pair<String, String>): Boolean {
        if (text.isBlank()) {
            problem = whenEmpty
            return false
        }
        return when (viewModel.saveLink(text)) {
            SaveLinkResult.Saved -> {
                Toast.makeText(context, s(R.string.link_saved_to_unsorted), Toast.LENGTH_SHORT).show()
                true
            }
            SaveLinkResult.InvalidUrl -> {
                problem = whenInvalid
                false
            }
        }
    }

    fun saveTypedLink() {
        if (quickSave(link, s(R.string.no_url) to s(R.string.please_enter_a_link_to_save), s(R.string.invalid_url) to s(R.string.please_enter_a_valid_http_or_https_lin))) {
            link = ""
        }
    }

    fun saveFromClipboard() {
        quickSave(
            clipboard.getText()?.text.orEmpty(),
            s(R.string.no_url) to s(R.string.nothing_to_paste_copy_a_link_first),
            s(R.string.invalid_url) to s(R.string.please_copy_a_valid_url_first),
        )
    }

    // Everything above the collections stays in place; only the grid of collections scrolls.
    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                NeoIconButton(Icons.Outlined.Settings, s(R.string.settings), onClick = onOpenSettings)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeoIconButton(
                        Icons.Outlined.CreateNewFolder, s(R.string.new_collection),
                        onClick = { showNewCollection = true },
                    )
                    NeoIconButton(Icons.Outlined.Search, s(R.string.search), onClick = onOpenSearch)
                }
            }
            Column {
                Text(s(R.string.save_now), style = MaterialTheme.typography.displayLarge, color = c.ink)
                Text(s(R.string.find_anytime), style = MaterialTheme.typography.displayLarge, color = c.ink)
            }
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NeoTextField(
                    value = link,
                    onValueChange = { link = it },
                    placeholder = s(R.string.paste_link_to_quick_save),
                    isUrl = true,
                    modifier = Modifier.weight(1f).padding(end = c.shadowOffset),
                    leading = { Text("#", style = MaterialTheme.typography.titleLarge, color = c.ink) },
                    trailing = {
                        Icon(
                            Icons.Outlined.ContentPaste, s(R.string.paste_link_from_clipboard_and_save),
                            tint = c.ink,
                            modifier = Modifier.clickable(onClick = ::saveFromClipboard),
                        )
                    },
                )
                NeoButton(onClick = ::saveTypedLink, contentPadding = PaddingValues(18.dp)) {
                    Icon(Icons.Filled.Add, s(R.string.save_link_2))
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(s(R.string.my_collections), style = MaterialTheme.typography.titleLarge, color = c.ink)
                Row(
                    Modifier.clickable { showSort = true },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(state.sort.label, style = MaterialTheme.typography.labelLarge, color = c.ink)
                    Icon(Icons.Filled.ArrowDropDown, null, tint = c.ink)
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
        if (state.loaded && state.collections.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyCollections(onCreate = { showNewCollection = true })
            }
        }

        items(state.collections, key = { it.collection.id }) { entry ->
            val col = entry.collection
            val privacy = LocalPrivacy.current
            // A private collection that is closed shows no count and no "new" mark, and cannot be shared.
            val veiled = privacy.closed && col.isPrivate
            Box(Modifier.animateItem(placementSpec = com.saveforlater.app.ui.components.ReorderSpec)) {
            RadialMenu(
                actions = buildList {
                    add(
                        RadialAction(
                            if (col.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            if (col.isPinned) s(R.string.unpin) else s(R.string.pin),
                        ) { viewModel.toggleCollectionPin(col) },
                    )
                    if (!col.isSystem) add(RadialAction(Icons.Outlined.Edit, s(R.string.edit)) { editTarget = col })
                    if (!veiled) add(
                        RadialAction(Icons.Outlined.Share, s(R.string.share)) {
                            scope.launch { shareTarget = col to viewModel.itemsIn(col.id) }
                        },
                    )
                    if (!col.isSystem) add(RadialAction(Icons.Outlined.DeleteOutline, s(R.string.delete), danger = true) { pendingDelete = entry })
                },
                enabled = true,
                labelBeside = true,
                preview = {
                    CollectionTile(
                        name = col.name,
                        countLabel = if (veiled) s(R.string.private_label) else plural(R.plurals.saves_short, entry.itemCount),
                        color = Color(col.color),
                        icon = IconCatalog.get(col.icon),
                        isNew = entry.pendingCount > 0 && !veiled,
isPinned = col.isPinned,
                        modifier = Modifier.fillMaxSize(),
                    )
                },
            ) { card, gesture ->
                CollectionTile(
                    name = col.name,
                    countLabel = if (veiled) s(R.string.private_label) else plural(R.plurals.saves_short, entry.itemCount),
                    color = Color(col.color),
                    icon = IconCatalog.get(col.icon),
                    isNew = entry.pendingCount > 0 && !veiled,
isPinned = col.isPinned,
                    modifier = card,
                    contentModifier = gesture,
                    onClick = { onOpenCollection(col.id) },
                )
            }
            }
        }
    }
    }

    editTarget?.let { target ->
        NewCollectionSheet(
            initial = target,
            onDismiss = { editTarget = null },
            onCreate = { name, color, icon, isPrivate -> viewModel.updateCollection(target.id, name, color, icon, isPrivate) },
        )
    }

    shareTarget?.let { (col, items) ->
        com.saveforlater.app.ui.collection.ShareCollectionSheet(
            name = col.name,
            color = Color(col.color),
            linkCount = items.count { it.url != null },
            fileCount = items.count { it.filePath != null },
            onDismiss = { shareTarget = null },
            onShare = { com.saveforlater.app.ui.collection.shareCollection(context, col.name, items) },
        )
    }

    if (showSort) {
        SortSheet(
            title = s(R.string.sort_collections),
            options = CollectionSort.entries,
            selected = state.sort,
            optionTitle = { it.title },
            onSelect = viewModel::setSort,
            onDismiss = { showSort = false },
        )
    }

    problem?.let { (title, text) ->
        NeoDialog(title = title, message = text, onDismiss = { problem = null })
    }

    if (showNewCollection) {
        NewCollectionSheet(
            onDismiss = { showNewCollection = false },
            onCreate = { name, color, icon, _ -> viewModel.createCollection(name, color, icon) },
        )
    }

    pendingDelete?.let { target ->
        NeoDialog(
            title = "",
            titleText = withNameFmt(R.string.delete_named, target.collection.name, androidx.compose.ui.graphics.Color(target.collection.color)),
            message = s(if (driveConnected()) R.string.delete_collection_message_everywhere else R.string.delete_collection_message, plural(R.plurals.saves_count, target.itemCount)),
            icon = Icons.Outlined.DeleteOutline,
            iconTint = c.danger,
            confirmLabel = s(R.string.delete),
            confirmFill = c.danger,
            confirmContentColor = Color.White,
            dismissLabel = s(R.string.cancel),
            onConfirm = {
                viewModel.deleteCollection(target.collection.id)
                true
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@Composable
private fun EmptyCollections(onCreate: () -> Unit) {
    val c = Neo.colors
    Column(
        Modifier.fillMaxWidth().padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NeoCard(fill = c.surfaceMuted) {
            Box(Modifier.padding(24.dp)) {
                Icon(Icons.Outlined.Folder, null, tint = c.inkMuted, modifier = Modifier.padding(8.dp))
            }
        }
        Text(s(R.string.no_collections_yet), style = MaterialTheme.typography.titleLarge, color = c.ink)
        Text(
            s(R.string.start_organizing_your_saves_by_creatin),
            style = MaterialTheme.typography.bodyMedium,
            color = c.inkMuted,
        )
        NeoButton(onClick = onCreate) {
            Text(s(R.string.create_now), style = MaterialTheme.typography.labelLarge)
        }
    }
}
