package com.saveforlater.app.share

import com.saveforlater.app.util.plural

import com.saveforlater.app.R
import com.saveforlater.app.util.s

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saveforlater.app.data.CollectionEntity
import com.saveforlater.app.data.Repository
import coil.compose.AsyncImage
import androidx.compose.foundation.layout.height
import androidx.compose.ui.layout.ContentScale
import com.saveforlater.app.ui.IconCatalog
import com.saveforlater.app.util.formatSize
import com.saveforlater.app.ui.components.CollectionPicker
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoCard
import com.saveforlater.app.ui.components.NeoShapeSheet
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.ui.theme.NeoPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * When true, after saving the sheet stays up for a second showing a check mark and "Saved" (see [SavedPanel]) before it
 * slides down. It is off so that sharing is as quick as possible: the sheet closes straight away. The confirmation is kept
 * here, ready to be switched back on.
 */
private const val SHOW_SAVED_CONFIRMATION = false

/** Bottom sheet shown when the user shares something to the app: pick a collection, optionally pin, save. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareScreen(
    repository: Repository,
    payload: SharePayload,
    onFinished: () -> Unit,
) {
    val c = Neo.colors
    val scope = rememberCoroutineScope()
    val collections by repository.collectionsByRecentChange.collectAsStateWithLifecycle(initialValue = emptyList())
    var selectedId by rememberSaveable { mutableStateOf(Repository.UNSORTED_ID) }
    var pinned by rememberSaveable { mutableStateOf(false) }
    var saved by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val noun = when (payload) {
        is SharePayload.Link -> s(R.string.noun_link)
        is SharePayload.Links -> s(R.string.noun_link)
        is SharePayload.Note -> s(R.string.noun_note)
        is SharePayload.Files -> s(R.string.noun_file)
    }

    // The collection list only has Unsorted until the user creates others; fall back if the selection vanished.
    val selected = collections.firstOrNull { it.id == selectedId } ?: collections.firstOrNull()

    // A swipe that starts on the list of collections never closes the sheet (the rest of the sheet still drags down):
    // while a finger is on the list, and for a moment after it lifts (the sheet settles then), closing is refused.
    var touchingCollections by remember { mutableStateOf(false) }
    var touchToken by remember { mutableStateOf(0) }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target -> !(target == androidx.compose.material3.SheetValue.Hidden && touchingCollections) },
    )

    // After saving, the sheet slides down and the activity closes. With [SHOW_SAVED_CONFIRMATION] it first stays up
    // for a second showing the confirmation.
    LaunchedEffect(saved) {
        if (saved) {
            if (SHOW_SAVED_CONFIRMATION) delay(1000)
            sheetState.hide()
            onFinished()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onFinished,
        sheetState = sheetState,
        containerColor = c.surface,
        shape = NeoShapeSheet,
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .size(width = 48.dp, height = 5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(c.ink),
            )
        },
    ) {
        // One sheet for both states: only its content cross-fades while the sheet itself grows or shrinks.
        AnimatedContent(
            targetState = saved && SHOW_SAVED_CONFIRMATION,
            transitionSpec = {
                fadeIn(tween(220, delayMillis = 60)) togetherWith fadeOut(tween(140)) using
                    SizeTransform(clip = true) { _, _ -> tween(320) }
            },
            label = "shareSheetContent",
        ) { isSaved ->
        if (isSaved) {
            SavedPanel(message = if (payload is SharePayload.Links) plural(R.plurals.links_saved, payload.urls.size) else if (payload is SharePayload.Files && payload.files.size > 1) plural(R.plurals.files_saved, payload.files.size) else s(R.string.item_saved, noun.replaceFirstChar { it.uppercase() }))
        } else {
            Column(
                Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(s(R.string.save_to_saveforlater), style = MaterialTheme.typography.headlineMedium, color = c.ink)
                SharePreview(payload)

                Row(
                    Modifier
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                        ) { pinned = !pinned }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        null,
                        tint = if (pinned) c.ink else c.inkMuted,
                    )
                    Text(
                        if (payload is SharePayload.Links) s(R.string.pin_these_links) else s(R.string.pin_this, noun),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (pinned) c.ink else c.inkMuted,
                    )
                }

                CollectionPicker(
                    collections,
                    onPick = { selectedId = it.id },
                    selectedId = selected?.id,
                    onTouching = { down ->
                        touchToken += 1
                        val token = touchToken
                        if (down) touchingCollections = true
                        else scope.launch { delay(500); if (token == touchToken) touchingCollections = false }
                    },
                )

                NeoButton(
                    onClick = {
                        val target = selected?.id ?: Repository.UNSORTED_ID
                        saving = true
                        failed = false
                        scope.launch {
                            runCatching {
                                when (payload) {
                                    is SharePayload.Link -> repository.addLink(payload.url, target, pinned)
                                    is SharePayload.Links -> payload.urls.forEach { repository.addLink(it, target, pinned) }
                                    is SharePayload.Note -> repository.addText(payload.text, target, pinned)
                                    is SharePayload.Files -> payload.files.forEach { repository.addFile(it, target, pinned) }
                                }
                            }.onSuccess {
                                // The form stays as it is (and inert) while the sheet slides away.
                                saved = true
                            }.onFailure {
                                failed = true
                                saving = false
                            }
                        }
                    },
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (saving) s(R.string.saving) else s(R.string.save_to_collection, selected?.name ?: s(R.string.unsorted)),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                if (failed) {
                    Text(s(R.string.could_not_save_check_that_the_file_can), style = MaterialTheme.typography.bodyMedium, color = c.danger)
                }
            }
        }
        }
    }
}

@Composable
private fun SavedPanel(message: String) {
    val c = Neo.colors
    // The check pops in with a little overshoot, like a stamp landing.
    val scale = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) { scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 300f)) }

    Column(
        Modifier.fillMaxWidth().padding(vertical = 36.dp).navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        NeoCard(fill = NeoPalette.Green, shape = CircleShape, modifier = Modifier.scale(scale.value)) {
            Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(52.dp))
            }
        }
        Text(s(R.string.saved), style = MaterialTheme.typography.headlineMedium, color = c.ink)
        Text(message, style = MaterialTheme.typography.bodyLarge, color = c.inkMuted)
    }
}

/** What is about to be saved: the link, the note text, or a picture / list of file names. */
@Composable
private fun SharePreview(payload: SharePayload) {
    val c = Neo.colors
    when (payload) {
        is SharePayload.Link -> PreviewText(payload.url)
        is SharePayload.Links -> PreviewText(
            plural(R.plurals.links_one_save_each, payload.urls.size) + payload.urls.joinToString("") { "\n$it" },
            maxLines = 5,
        )
        is SharePayload.Note -> PreviewText(payload.text)
        is SharePayload.Files -> {
            val first = payload.files.first()
            if (first.mime?.startsWith("image/") == true) {
                AsyncImage(
                    model = first.uri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(c.borderWidth, c.border, RoundedCornerShape(14.dp)),
                )
            }
            PreviewText(
                if (payload.files.size == 1) {
                    listOfNotNull(first.name, formatSize(first.size)).joinToString(" · ")
                } else {
                    plural(R.plurals.files_with_names, payload.files.size, payload.files.joinToString(", ") { it.name })
                },
            )
        }
    }
}

@Composable
private fun PreviewText(text: String, maxLines: Int = 3) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = Neo.colors.inkMuted,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}
