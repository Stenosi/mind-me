package com.saveforlater.app.ui.settings

import com.saveforlater.app.R
import com.saveforlater.app.util.s

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoCard
import com.saveforlater.app.ui.components.NeoIconButton
import com.saveforlater.app.ui.components.NeoBottomSheet
import com.saveforlater.app.ui.components.SectionLabel
import com.saveforlater.app.ui.components.neoSurface
import com.saveforlater.app.ui.theme.Neo

private data class Guide(
    val section: String,
    val icon: ImageVector,
    val title: String,
    val summary: String,
    val intro: String,
    val steps: List<String>,
    /** Show the drawn "Share with" menu under the steps. */
    val shareMenu: Boolean = false,
)

private fun guides() = listOf(
    Guide(
        section = s(R.string.guides_saving),
        icon = Icons.Outlined.Share,
        title = s(R.string.save_links_from_any_app),
        summary = s(R.string.use_the_android_share_menu_to_save_lin),
        intro = s(R.string.sharing_to_the_app_opens_a_small_sheet),
        steps = listOf(
            s(R.string.open_a_link_in_chrome_instagram_youtub),
            s(R.string.tap_that_app_s_share_button),
            s(R.string.choose_the_app_in_the_android_share_me),
            s(R.string.pick_a_collection_optionally_pin_the_l),
        ),
        shareMenu = true,
    ),
    Guide(
        section = s(R.string.guides_saving),
        icon = Icons.Outlined.Image,
        title = s(R.string.save_photos_videos_and_files),
        summary = s(R.string.keep_media_and_documents_in_one_place),
        intro = s(R.string.files_you_share_are_copied_into_the_ap),
        steps = listOf(
            s(R.string.open_the_gallery_files_or_any_app_that),
            s(R.string.select_one_or_more_items_and_tap_share),
            s(R.string.choose_the_app_pick_a_collection_then),
            s(R.string.open_the_save_later_to_view_it_with_an),
        ),
        shareMenu = true,
    ),
    Guide(
        section = s(R.string.organizing),
        icon = Icons.Outlined.CreateNewFolder,
        title = s(R.string.create_and_use_collections),
        summary = s(R.string.group_saves_by_topic_trip_or_project),
        intro = s(R.string.collections_work_like_folders_with_the),
        steps = listOf(
            s(R.string.on_the_home_screen_tap_the_new_folder),
            s(R.string.type_a_name_choose_a_colour_and_an_ico),
            s(R.string.press_and_hold_a_collection_to_rename),
            s(R.string.open_a_save_and_tap_move_to_send_it_to),
        ),
    ),
    Guide(
        section = s(R.string.organizing),
        icon = Icons.Outlined.Sell,
        title = s(R.string.add_tags_and_notes),
        summary = s(R.string.find_things_again_with_your_own_words),
        intro = s(R.string.tags_are_shared_across_all_your_saves),
        steps = listOf(
            s(R.string.open_a_save),
            s(R.string.under_tags_tap_add_and_pick_an_existin),
            s(R.string.write_anything_you_want_to_remember_in),
            s(R.string.tap_the_cross_on_a_tag_to_remove_it_fr),
            s(R.string.to_delete_a_tag_from_every_save_press),
        ),
    ),
    Guide(
        section = s(R.string.organizing),
        icon = Icons.Outlined.PushPin,
        title = s(R.string.pin_and_review_new_saves),
        summary = s(R.string.keep_important_items_first),
        intro = s(R.string.new_saves_carry_a_new_badge_until_you),
        steps = listOf(
            s(R.string.tap_the_pin_on_a_save_or_turn_on_pin_w),
            s(R.string.open_a_save_to_clear_its_new_badge),
            s(R.string.use_the_sort_option_in_the_collection),
        ),
    ),
    Guide(
        section = s(R.string.guides_finding),
        icon = Icons.Outlined.Lock,
        title = s(R.string.private_guide_title),
        summary = s(R.string.private_guide_summary),
        intro = s(R.string.private_guide_intro),
        steps = listOf(
            s(R.string.private_guide_step1),
            s(R.string.private_guide_step2),
            s(R.string.private_guide_step3),
            s(R.string.private_guide_step4),
        ),
    ),
    Guide(
        section = s(R.string.guides_finding),
        icon = Icons.Outlined.Search,
        title = s(R.string.search_guide_title),
        summary = s(R.string.search_guide_summary),
        intro = s(R.string.search_guide_intro),
        steps = listOf(
            s(R.string.search_guide_step1),
            s(R.string.search_guide_step2),
            s(R.string.search_guide_step3),
            s(R.string.search_guide_step4),
        ),
    ),
    Guide(
        section = s(R.string.guides_finding),
        icon = Icons.Outlined.TouchApp,
        title = s(R.string.quick_menu_with_a_long_press),
        summary = s(R.string.edit_share_pin_or_delete_without_openi),
        intro = s(R.string.press_and_hold_a_collection_or_a_save),
        steps = listOf(
            s(R.string.press_and_hold_a_collection_on_the_hom),
            s(R.string.press_and_hold_a_save_inside_a_collect),
            s(R.string.keep_your_finger_down_and_slide_onto_a),
            s(R.string.lift_your_finger_away_from_the_buttons),
            s(R.string.while_you_are_choosing_several_saves_t),
        ),
    ),
    Guide(
        section = s(R.string.guides_data),
        icon = Icons.Outlined.FileUpload,
        title = s(R.string.backup_guide_title),
        summary = s(R.string.backup_guide_summary),
        intro = s(R.string.backup_guide_intro),
        steps = listOf(
            s(R.string.backup_guide_step1),
            s(R.string.backup_guide_step2),
            s(R.string.backup_guide_step3),
            s(R.string.backup_guide_step4),
        ),
    ),
    Guide(
        section = s(R.string.guides_data),
        icon = Icons.Outlined.CloudDone,
        title = s(R.string.cloud_guide_title),
        summary = s(R.string.cloud_guide_summary),
        intro = s(R.string.cloud_guide_intro),
        steps = listOf(
            s(R.string.cloud_guide_step1),
            s(R.string.cloud_guide_step2),
            s(R.string.cloud_guide_step3),
            s(R.string.cloud_guide_step4),
            s(R.string.cloud_guide_step5),
        ),
    ),
)

@Composable
fun HowToScreen(onBack: () -> Unit) {
    val c = Neo.colors
    var open by remember { mutableStateOf<Guide?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NeoIconButton(Icons.AutoMirrored.Filled.ArrowBack, s(R.string.back), onClick = onBack)
            Text(
                s(R.string.how_to),
                style = MaterialTheme.typography.titleLarge,
                color = c.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Box(Modifier.size(48.dp))
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            guides().groupBy { it.section }.forEach { (section, guides) ->
                SectionLabel(section, Modifier.padding(top = 10.dp))
                guides.forEach { guide -> GuideCard(guide, onClick = { open = guide }) }
            }
        }
    }

    open?.let { GuideSheet(it, onDismiss = { open = null }) }
}

@Composable
private fun GuideCard(guide: Guide, onClick: () -> Unit) {
    val c = Neo.colors
    NeoCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(c.surfaceMuted),
                contentAlignment = Alignment.Center,
            ) { Icon(guide.icon, null, tint = c.ink) }
            Column(Modifier.weight(1f)) {
                Text(guide.title, style = MaterialTheme.typography.titleMedium, color = c.ink)
                Text(guide.summary, style = MaterialTheme.typography.bodyMedium, color = c.inkMuted)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.inkMuted)
        }
    }
}

@Composable
private fun GuideSheet(guide: Guide, onDismiss: () -> Unit) {
    val c = Neo.colors
    NeoBottomSheet(onDismiss = onDismiss) { close ->
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Text(guide.title, style = MaterialTheme.typography.headlineMedium, color = c.ink, modifier = Modifier.weight(1f))
                NeoIconButton(Icons.Filled.Close, s(R.string.close), onClick = close)
            }
            Text(guide.intro, style = MaterialTheme.typography.bodyLarge, color = c.inkMuted)
            guide.steps.forEachIndexed { index, step ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .neoSurface(shape = RoundedCornerShape(14.dp), shadowOffset = androidx.compose.ui.unit.Dp.Hairline, borderWidth = 1.5.dp)
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text("${index + 1}", style = MaterialTheme.typography.headlineMedium, color = c.ink)
                    Text(step, style = MaterialTheme.typography.titleMedium, color = c.ink, modifier = Modifier.weight(1f))
                }
                if (guide.shareMenu && index == 2) ShareMenuIllustration()
            }
            NeoButton(onClick = close, fill = c.surface, contentColor = c.ink, modifier = Modifier.fillMaxWidth()) {
                Text(s(R.string.done), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** A drawn stand-in for the Android share menu, with this app highlighted. */
@Composable
private fun ShareMenuIllustration() {
    val c = Neo.colors
    Column(
        Modifier
            .fillMaxWidth()
            .neoSurface(fill = c.surfaceMuted, shape = RoundedCornerShape(16.dp), shadowOffset = androidx.compose.ui.unit.Dp.Hairline, borderWidth = 1.5.dp)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).size(width = 40.dp, height = 4.dp).clip(RoundedCornerShape(50)).background(c.inkMuted.copy(alpha = 0.4f)))
        Text(s(R.string.share_with), style = MaterialTheme.typography.titleMedium, color = c.ink)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Top) {
            ShareTarget(s(R.string.messages), highlighted = false)
            ShareTarget(s(R.string.notes), highlighted = false)
            ShareTarget(s(R.string.this_app), highlighted = true)
            ShareTarget(s(R.string.more), highlighted = false)
        }
        Text(
            s(R.string.the_position_can_vary_by_device_scroll),
            style = MaterialTheme.typography.bodyMedium,
            color = c.inkMuted,
        )
    }
}

@Composable
private fun ShareTarget(label: String, highlighted: Boolean) {
    val c = Neo.colors
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .clip(shape)
            .background(if (highlighted) c.accent.copy(alpha = 0.3f) else Color.Transparent)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(if (highlighted) c.accent else c.inkMuted.copy(alpha = 0.25f)),
            contentAlignment = Alignment.Center,
        ) {
            if (highlighted) Icon(Icons.Outlined.PushPin, null, tint = c.onAccent)
        }
        Text(label, style = MaterialTheme.typography.bodyMedium, color = c.ink)
    }
}
