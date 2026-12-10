package com.saveforlater.app.ui.item

import com.saveforlater.app.util.viewableModelType
import com.saveforlater.app.util.MODEL_AUTO_PREVIEW_MAX_BYTES
import androidx.compose.material.icons.outlined.ViewInAr
import com.saveforlater.app.ui.components.driveConnected
import com.saveforlater.app.ui.components.ItemDriveStatus
import com.saveforlater.app.ui.components.transferOf
import com.saveforlater.app.ui.components.rememberDownloader
import androidx.compose.material.icons.outlined.Download
import com.saveforlater.app.ui.components.FLAT_PRESS_SHIFT
import com.saveforlater.app.ui.components.rememberTapPress
import com.saveforlater.app.ui.components.LocalPrivacy
import com.saveforlater.app.ui.components.PrivateLockedPane
import com.saveforlater.app.ui.components.SecureWindowWhile
import com.saveforlater.app.ui.components.withNameFmt

import com.saveforlater.app.util.plural

import com.saveforlater.app.util.s

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import com.saveforlater.app.ui.components.FlightPhase
import com.saveforlater.app.ui.components.LandingSlot
import com.saveforlater.app.ui.components.TagFlight
import com.saveforlater.app.ui.components.TagFlightLayer
import com.saveforlater.app.ui.components.TagLabel
import com.saveforlater.app.ui.components.tagColor
import com.saveforlater.app.ui.components.TagDeleteLayer
import com.saveforlater.app.ui.components.rememberTagDeleteState
import kotlinx.coroutines.launch
import android.view.LayoutInflater
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.saveforlater.app.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Share
import com.saveforlater.app.ui.components.NeoDialog
import com.saveforlater.app.ui.components.withName
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saveforlater.app.data.CollectionEntity
import com.saveforlater.app.data.ItemEntity
import com.saveforlater.app.data.ItemKind
import com.saveforlater.app.ui.displayTitle
import com.saveforlater.app.ui.icon
import com.saveforlater.app.ui.isVideo
import com.saveforlater.app.ui.placeholderIcon
import com.saveforlater.app.ui.isDrawablePicture
import com.saveforlater.app.ui.previewModel
import com.saveforlater.app.ui.subtitle
import com.saveforlater.app.ui.usesLetterPlaceholder
import com.saveforlater.app.ui.usesSiteCover
import com.saveforlater.app.ui.components.SiteCover
import com.saveforlater.app.ui.label
import com.saveforlater.app.data.Repository
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import com.saveforlater.app.ui.components.PlayBadge
import com.saveforlater.app.data.TagEntity
import com.saveforlater.app.ui.components.TextPromptDialog
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoCard
import com.saveforlater.app.ui.components.NeoIconButton
import com.saveforlater.app.ui.components.NeoBottomSheet
import com.saveforlater.app.ui.components.NeoTextField
import com.saveforlater.app.ui.components.SectionLabel
import com.saveforlater.app.ui.components.neoSurface
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.ui.theme.NeoPalette
import com.saveforlater.app.util.formatPlayTime
import com.saveforlater.app.util.hostOf
import com.saveforlater.app.util.placeholderInitial
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ItemScreen(viewModel: ItemViewModel, onBack: () -> Unit) {
    val c = Neo.colors
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val item = state.item
    val context = LocalContext.current

    var showTitleEdit by remember { mutableStateOf(false) }
    var showMove by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showAddTag by remember { mutableStateOf(false) }
    var showNoApp by remember { mutableStateOf(false) }
    var showViewer by remember { mutableStateOf(false) }
    // Tag being deleted: the label flies from the page into a confirmation dialog (see TagFlight).
    val tagDelete = rememberTagDeleteState()
    val scope = rememberCoroutineScope()
    val download = rememberDownloader()

    val privacy = LocalPrivacy.current
    val privateHere = state.collection?.isPrivate == true
    SecureWindowWhile(enabled = privateHere && !privacy.appLockOn)

    if (item == null) {
        // Deleted or not yet loaded.
        Box(Modifier.fillMaxSize().background(c.background))
        return
    }

    // The page of a save in a private collection stays closed too, even when it was left open before the app was put away.
    if (privacy.closed && privateHere) {
        Column(Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.statusBars)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                NeoIconButton(Icons.AutoMirrored.Filled.ArrowBack, s(R.string.back), onClick = onBack)
            }
            PrivateLockedPane(onUnlock = privacy.unlock)
        }
        return
    }

    val site = item.subtitle()
    // Pictures and video files get their own bordered media box instead of the colored header.
    // So do 3D models the app can show.
    val modelType = viewableModelType(item.filePath)
    val mediaItem = item.isDrawablePicture || item.kind == ItemKind.VIDEO || modelType != null

    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding(),
    ) {
        if (mediaItem) MediaHeader(item, viewModel, onBack, onEnlarge = { showViewer = true }) else Box(
            Modifier
                .fillMaxWidth()
                // A sound file needs room for its player.
                .height(if (item.isPlayableAudio) 400.dp else 260.dp)
                .background(c.accent)
                .border(c.borderWidth, if (c.isDark) c.accent else c.border),
        ) {
            if (item.isPlayableAudio) {
                AudioPlayer(
                    viewModel.fileUri(item.filePath!!),
                    // Above the card that overlaps the bottom of the header.
                    Modifier.align(Alignment.BottomCenter).padding(start = 32.dp, end = 32.dp, bottom = 56.dp),
                )
            } else if (item.usesSiteCover) {
                SiteCover(item.favicon!!, size = 112.dp, modifier = Modifier.align(Alignment.Center))
            } else if (item.usesLetterPlaceholder) {
                Text(
                    placeholderInitial(item.title, item.url, site),
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 88.sp),
                    color = c.onAccent,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                Icon(item.placeholderIcon(), null, tint = c.onAccent, modifier = Modifier.align(Alignment.Center).size(96.dp))
            }
            if (item.previewModel() != null && !item.isPlayableAudio) {
                AsyncImage(
                    model = item.previewModel(),
                    contentDescription = null,
                    // Pictures are shown whole; link previews, video frames and PDF pages fill the header.
                    contentScale = if (item.kind == ItemKind.IMAGE) ContentScale.Fit else ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                NeoIconButton(Icons.AutoMirrored.Filled.ArrowBack, s(R.string.back), onClick = onBack)
                NeoIconButton(
                    if (item.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    if (item.isPinned) s(R.string.unpin) else s(R.string.pin),
                    onClick = viewModel::togglePin,
                )
            }
        }

        NeoCard(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(top = if (mediaItem) 20.dp else 0.dp)
                .offset(y = if (mediaItem) 0.dp else (-40).dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
        ) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    listOfNotNull(site, item.author, item.durationMs?.let(::formatPlayTime)).joinToString(" · "),
                    style = MaterialTheme.typography.labelLarge,
                    color = c.ink,
                )

                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        item.displayTitle(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = c.ink,
                        modifier = Modifier.weight(1f),
                    )
                    NeoIconButton(Icons.Filled.Edit, s(R.string.edit_title), onClick = { showTitleEdit = true })
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.collection?.let { CollectionChip(it) }
                    Text(
                        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(item.createdAt)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.inkMuted,
                    )
                }

                // A file that was saved on another device and is not here (too big to sync, or not yet received).
                if (item.filePath == null && item.kind != ItemKind.LINK && item.kind != ItemKind.TEXT && transferOf(item.id) == null) {
                    Text(s(R.string.file_is_on_another_device), style = MaterialTheme.typography.bodyMedium, color = c.inkMuted)
                }

                if (item.kind != ItemKind.LINK && item.kind != ItemKind.TEXT) ItemDriveStatus(item)

                // A picture is opened by tapping it (full screen), so it has no "Open" button.
                if (item.filePath != null && item.kind != ItemKind.IMAGE) {
                    NeoButton(
                        onClick = { if (!openFile(context, viewModel, item)) showNoApp = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(s(R.string.open_kind, item.kind.label().lowercase()), style = MaterialTheme.typography.titleLarge)
                            Text(
                                item.subtitle(),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF111111)),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                    }
                }

                if (item.url != null) {
                    NeoButton(
                        onClick = { openUrl(context, item.url) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(s(R.string.open_link), style = MaterialTheme.typography.titleLarge)
                            Text(
                                item.url.removePrefix("https://").removePrefix("http://"),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF111111)),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                    }
                }

                ActionRow(
                    onShare = { shareItem(context, viewModel, item) },
                    onDownload = if (item.filePath != null) { { download(listOf(item)) } } else null,
                    onMove = { showMove = true },
                    onDelete = { showDelete = true },
                )

                item.description?.takeIf { it.isNotBlank() }?.let {
                    SectionLabel(s(R.string.description))
                    Text(it, style = MaterialTheme.typography.bodyLarge, color = c.ink)
                }

                SectionLabel(s(R.string.tags))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.tags.forEach { tag ->
                        TagLabel(
                            name = tag.name,
                            color = tagColor(tag),
                            // Its copy is flying, so the original is invisible while the dialog is open.
                            modifier = Modifier.graphicsLayer { alpha = if (tagDelete.isFlying(tag.id)) 0f else 1f },
                            onRemove = { viewModel.removeTag(tag.id) },
                            onLongPress = { bounds ->
                                scope.launch { tagDelete.begin(tag.id, tag.name, tagColor(tag), viewModel.tagUsage(tag.id), bounds) }
                            },
                        )
                    }
                    AddTagChip(onClick = { showAddTag = true })
                }

                SectionLabel(s(R.string.notes))
                NotesField(initial = item.notes.orEmpty(), onChange = viewModel::setNotes)
            }
        }
    }

    AnimatedVisibility(showViewer, enter = fadeIn(tween(160)), exit = fadeOut(tween(140))) {
        if (modelType != null) {
            ModelScreen(
                item.filePath!!, modelType, previewPath = item.thumbnailLocal, onClose = { showViewer = false },
                onPreview = { picture, view -> viewModel.saveModelPreview(picture, chosen = true, view = view) },
            )
        } else {
            ImageViewer(mediaModel(item, viewModel) ?: "", onClose = { showViewer = false })
        }
    }
    }

    TagDeleteLayer(tagDelete, onConfirm = viewModel::deleteTag)

    if (showTitleEdit) {
        TextPromptDialog(
            title = s(R.string.edit_title),
            placeholder = s(R.string.title),
            initial = item.displayTitle(),
            confirmLabel = s(R.string.save),
            onDismiss = { showTitleEdit = false },
            onConfirm = {
                if (it.isBlank()) {
                    false
                } else {
                    viewModel.setTitle(it)
                    true
                }
            },
        )
    }

    if (showMove) {
        // Same sheet as everywhere else: the collections in two columns, the current one highlighted.
        com.saveforlater.app.ui.components.NeoBottomSheet(onDismiss = { showMove = false }) { close ->
            Column(
                Modifier.navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(s(R.string.move_to), style = MaterialTheme.typography.headlineMedium, color = c.ink, modifier = Modifier.padding(bottom = 8.dp))
                com.saveforlater.app.ui.components.CollectionPicker(
                    state.collections,
                    onPick = {
                        viewModel.move(it.id)
                        close()
                    },
                    selectedId = item.collectionId,
                    maxHeight = 420.dp,
                )
            }
        }
    }

    if (showAddTag) {
        AddTagSheet(
            suggestions = state.suggestions,
            onDismiss = { showAddTag = false },
            onAdd = viewModel::addTag,
        )
    }

    if (showNoApp) {
        NeoDialog(
            title = s(R.string.can_t_open_this_file),
            message = s(R.string.no_app_on_this_phone_can_open_it),
            onDismiss = { showNoApp = false },
        )
    }

    if (showDelete) {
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
                viewModel.delete(onDone = onBack)
                true
            },
            onDismiss = { showDelete = false },
        )
    }
}

private fun openUrl(context: android.content.Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Returns false when no app on the phone can open the file. */
private fun openFile(context: android.content.Context, viewModel: ItemViewModel, item: ItemEntity): Boolean {
    val path = item.filePath ?: return true
    val view = Intent(Intent.ACTION_VIEW)
        .setDataAndType(viewModel.fileUri(path), item.mime ?: "*/*")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching { context.startActivity(view) }.isSuccess
}

private fun shareItem(context: android.content.Context, viewModel: ItemViewModel, item: ItemEntity) {
    val send = Intent(Intent.ACTION_SEND)
    val path = item.filePath
    if (path != null) {
        send.type = item.mime ?: "*/*"
        send.putExtra(Intent.EXTRA_STREAM, viewModel.fileUri(path))
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    } else {
        send.type = "text/plain"
        // A text is shared as the text, with the address of its page below it when it has one.
        val shared = if (item.kind == ItemKind.TEXT) {
            listOfNotNull(item.description ?: item.title, item.url).joinToString("\n\n")
        } else {
            item.url ?: item.description ?: item.title
        }
        send.putExtra(Intent.EXTRA_TEXT, shared)
    }
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Composable
internal fun CollectionChip(collection: CollectionEntity) {
    val c = Neo.colors
    Row(
        Modifier
            .neoSurface(shape = RoundedCornerShape(12.dp), shadowOffset = androidx.compose.ui.unit.Dp.Hairline, borderWidth = 1.5.dp)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).background(Color(collection.color)))
        Text(collection.name, style = MaterialTheme.typography.labelLarge, color = c.ink)
    }
}

@Composable
internal fun ActionRow(onShare: () -> Unit, onMove: () -> Unit, onDelete: () -> Unit, onDownload: (() -> Unit)? = null) {
    val c = Neo.colors
    NeoCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            ActionCell(s(R.string.share), Icons.Outlined.Share, c.ink, onShare, Modifier.weight(1f))
            Box(Modifier.divider().background(c.border))
            if (onDownload != null) {
                ActionCell(s(R.string.save_to_phone), Icons.Outlined.Download, c.ink, onDownload, Modifier.weight(1f))
                Box(Modifier.divider().background(c.border))
            }
            ActionCell(s(R.string.move), Icons.AutoMirrored.Outlined.DriveFileMove, c.ink, onMove, Modifier.weight(1f))
            Box(Modifier.divider().background(c.border))
            ActionCell(s(R.string.delete), Icons.Outlined.Delete, c.danger, onDelete, Modifier.weight(1f))
        }
    }
}

internal fun Modifier.divider(): Modifier = this.width(1.dp).fillMaxHeight()

@Composable
internal fun ActionCell(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean = true,
) {
    val c = Neo.colors
    val interaction = remember { MutableInteractionSource() }
    val tap = rememberTapPress(interaction)
    val shift = if (tap.pressed) FLAT_PRESS_SHIFT else 0.dp
    // Delete lights up in its own red; the others in the accent colour.
    val danger = tint == c.danger
    val fill = if (danger) c.danger else c.accent
    val content = if (!tap.pressed) tint else if (danger) Color.White else c.onAccent
    // Pressed, the cell fills with colour and slides down and right, leaving a dark edge above and to the left.
    Box(
        modifier
            .fillMaxHeight()
            .background(if (tap.pressed) c.border else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = { tap.tap(onClick) }),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(start = shift, top = shift)
                .background(if (tap.pressed) fill else Color.Transparent)
                .padding(top = 12.dp, bottom = 12.dp - shift),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, null, tint = if (enabled) content else content.copy(alpha = 0.35f))
            Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, letterSpacing = 0.sp), color = if (enabled) content else content.copy(alpha = 0.35f), maxLines = 1, softWrap = false)
        }
    }
}

@Composable
internal fun AddTagChip(onClick: () -> Unit) {
    val c = Neo.colors
    Row(
        Modifier
            .neoSurface(shape = RoundedCornerShape(10.dp), shadowOffset = androidx.compose.ui.unit.Dp.Hairline, borderWidth = 1.5.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(Icons.Filled.Add, null, tint = c.ink, modifier = Modifier.size(18.dp))
        Text(s(R.string.add), style = MaterialTheme.typography.labelLarge, color = c.ink)
    }
}

/** Notes persist as you type, after a short pause. */
@Composable
private fun NotesField(initial: String, onChange: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    var touched by remember { mutableStateOf(false) }
    LaunchedEffect(text) {
        if (touched) {
            delay(400)
            onChange(text)
        }
    }
    NeoTextField(
        value = text,
        onValueChange = {
            touched = true
            text = it
        },
        placeholder = s(R.string.tap_to_add_notes),
        singleLine = false,
        minHeight = 120.dp,
    )
}

@Composable
private fun PickerSheet(title: String, onDismiss: () -> Unit, content: @Composable (close: () -> Unit) -> Unit) {
    val c = Neo.colors
    NeoBottomSheet(onDismiss = onDismiss, skipPartiallyExpanded = false) { close ->
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = c.ink, modifier = Modifier.padding(bottom = 8.dp))
            content(close)
        }
    }
}

@Composable
private fun CollectionRow(collection: CollectionEntity, selected: Boolean, onClick: () -> Unit) {
    val c = Neo.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) c.accent.copy(alpha = 0.25f) else Color.Transparent)
            .border(if (selected) 2.dp else 0.dp, if (selected) c.accent else Color.Transparent, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(Color(collection.color)).border(1.5.dp, c.border, RoundedCornerShape(8.dp)))
        Text(collection.name, style = MaterialTheme.typography.titleMedium, color = c.ink)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddTagSheet(suggestions: List<TagEntity>, onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    val c = Neo.colors
    var name by remember { mutableStateOf("") }
    PickerSheet(title = s(R.string.add_tag), onDismiss = onDismiss) { close ->
        if (suggestions.isNotEmpty()) {
            SectionLabel(s(R.string.your_tags))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                suggestions.forEach { tag ->
                    TagLabel(
                        name = tag.name,
                        color = tagColor(tag),
                        modifier = Modifier.clickable {
                            onAdd(tag.name)
                            close()
                        },
                    )
                }
            }
        }
        SectionLabel(s(R.string.create_new_tag))
        NeoTextField(value = name, onValueChange = { name = it.take(30) }, placeholder = s(R.string.e_g_design_inspiration))
        NeoButton(
            onClick = {
                onAdd(name)
                close()
            },
            enabled = name.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(s(R.string.create_tag), style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Picture to show for a picture or video file: the original for images, the saved frame for videos. */
private fun mediaModel(item: ItemEntity, viewModel: ItemViewModel): Any? {
    val path = item.filePath
    return if (item.kind == ItemKind.IMAGE && path != null) viewModel.fileUri(path) else item.previewModel()
}

/** Width divided by height of the picture, or a portrait default when it cannot be read. */
private fun mediaAspect(context: android.content.Context, model: Any?): Float {
    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    runCatching {
        when (model) {
            is Uri -> context.contentResolver.openInputStream(model)?.use {
                android.graphics.BitmapFactory.decodeStream(it, null, bounds)
            }
            is java.io.File -> android.graphics.BitmapFactory.decodeFile(model.path, bounds)
        }
    }
    return if (bounds.outWidth > 0 && bounds.outHeight > 0) bounds.outWidth.toFloat() / bounds.outHeight else 0.75f
}

/**
 * Top of the page for pictures and video files: back and pin buttons, then the media in a bordered box.
 * The picture fills the box (cropped, never black bands); the box follows the picture's shape within limits.
 */
@Composable
private fun MediaHeader(item: ItemEntity, viewModel: ItemViewModel, onBack: () -> Unit, onEnlarge: () -> Unit) {
    val c = Neo.colors
    val context = LocalContext.current
    val model = mediaModel(item, viewModel)
    val modelType = viewableModelType(item.filePath)
    // A model's pictures are square, and the box keeps that shape while the first one is being taken.
    val aspect = remember(item.id, item.thumbnailLocal) { if (modelType != null) 1f else mediaAspect(context, model) }
    var modelState by remember(item.id) { mutableStateOf(ModelState()) }
    val opensViewer = item.kind == ItemKind.IMAGE || modelType != null
    Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            NeoIconButton(Icons.AutoMirrored.Filled.ArrowBack, s(R.string.back), onClick = onBack)
            NeoIconButton(
                if (item.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                if (item.isPinned) s(R.string.unpin) else s(R.string.pin),
                onClick = viewModel::togglePin,
            )
        }
        BoxWithConstraints(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
            val boxHeight = (maxWidth / aspect).coerceIn(maxWidth * 0.75f, maxWidth * 1.5f)
            NeoCard(
                modifier = Modifier.fillMaxWidth().height(boxHeight),
                shape = RoundedCornerShape(24.dp),
                onClick = if (opensViewer) onEnlarge else null,
            ) {
                Box(Modifier.fillMaxSize().background(c.accent)) {
                    if (model != null) {
                        AsyncImage(
                            model = model,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                    val videoUri = if (item.kind == ItemKind.VIDEO) item.filePath?.let { viewModel.fileUri(it) } else null
                    if (videoUri != null) VideoPlayer(videoUri)
                    if (modelType != null && model == null) {
                        val automatic = (item.size ?: 0L) <= MODEL_AUTO_PREVIEW_MAX_BYTES
                        // The first time, the viewer draws the model here and takes its picture.
                        if (automatic && modelState.failure == null) {
                            ModelWebView(
                                item.filePath!!, modelType, preview = true, background = ModelPreviewBackground,
                                onState = { modelState = it }, onSnapshot = { picture, _ -> viewModel.saveModelPreview(picture) }, modifier = Modifier.matchParentSize(),
                            )
                            // The picture is only looked at: a tap opens the viewer.
                            Box(Modifier.matchParentSize().clickable(onClick = onEnlarge))
                        } else {
                            Column(
                                Modifier.align(Alignment.Center).padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(Icons.Outlined.ViewInAr, null, tint = c.onAccent, modifier = Modifier.size(96.dp))
                                Text(
                                    s(modelState.message ?: R.string.model_tap_to_open),
                                    style = MaterialTheme.typography.bodyMedium, color = c.onAccent, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                )
                            }
                        }
                    }
                    if (opensViewer) {
                        // The app's own button, like the video's sound one.
                        NeoIconButton(
                            Icons.Outlined.Fullscreen,
                            s(R.string.enlarge),
                            onClick = onEnlarge,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
                        )
                    }
                }
            }
        }
    }
}
