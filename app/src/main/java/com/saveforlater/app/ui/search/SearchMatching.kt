package com.saveforlater.app.ui.search

import com.saveforlater.app.data.ItemEntity
import com.saveforlater.app.data.ItemKind
import com.saveforlater.app.ui.FileGroup
import com.saveforlater.app.ui.fileGroup
import com.saveforlater.app.ui.isVideo
import java.text.Normalizer

private val DOCUMENT_GROUPS = setOf(FileGroup.DOCUMENTS, FileGroup.SPREADSHEETS, FileGroup.PRESENTATIONS, FileGroup.EBOOKS)

/** Lower case and without accents, so "citta" finds "Città". */
internal fun foldText(text: String): String =
    Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

/** The words of a search, ready to compare. */
internal fun searchWords(query: String): List<String> = foldText(query).split(' ').filter { it.isNotEmpty() }

/** A save matches when every word is somewhere in its title, address, description, notes, site, author or tags. */
internal fun itemMatches(item: ItemEntity, tagNames: List<String>, words: List<String>): Boolean {
    val hay = foldText(
        listOfNotNull(item.title, item.url, item.description, item.notes, item.siteName, item.author)
            .plus(tagNames)
            .joinToString("\n"),
    )
    return words.all { it in hay }
}

/** A collection or a tag matches when every word is in its name. */
internal fun nameMatches(name: String, words: List<String>): Boolean = foldText(name).let { hay -> words.all { it in hay } }

/** Whether a save belongs under one of the pills above the list of saves. */
internal fun passesFilter(item: ItemEntity, filter: SaveFilter): Boolean = when (filter) {
    SaveFilter.ALL -> true
    SaveFilter.PHOTOS -> item.kind == ItemKind.IMAGE
    SaveFilter.VIDEOS -> item.kind == ItemKind.VIDEO // saved video files only: a reel is a link, so it sits under Social
    SaveFilter.MUSIC -> item.kind == ItemKind.AUDIO || (item.kind == ItemKind.LINK && isMusicLink(item.url))
    SaveFilter.SOCIAL -> item.kind == ItemKind.LINK && !isMusicLink(item.url) && isSocialLink(item.url)
    SaveFilter.WEB -> item.kind == ItemKind.LINK && !isMusicLink(item.url) && !isSocialLink(item.url)
    SaveFilter.DOCUMENTS -> item.kind != ItemKind.LINK && item.fileGroup() in DOCUMENT_GROUPS
    SaveFilter.OTHER -> item.kind != ItemKind.LINK && item.kind != ItemKind.IMAGE && item.kind != ItemKind.AUDIO && !item.isVideo && item.fileGroup() !in DOCUMENT_GROUPS
}
