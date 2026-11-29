package com.saveforlater.app.ui

import com.saveforlater.app.data.ItemEntity
import com.saveforlater.app.data.ItemKind
import com.saveforlater.app.ui.search.SaveFilter
import com.saveforlater.app.ui.search.itemMatches
import com.saveforlater.app.ui.search.nameMatches
import com.saveforlater.app.ui.search.passesFilter
import com.saveforlater.app.ui.search.searchWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchMatchingTest {
    private fun item(
        kind: ItemKind = ItemKind.LINK,
        url: String? = "https://www.example.com/page",
        title: String = "Weekend in the mountains",
        mime: String? = null,
    ) = ItemEntity(
        id = "i1", kind = kind, url = url, title = title, description = "Trails and huts", notes = "Bring boots",
        siteName = "Hiking Notes", author = "@sam", mime = mime, collectionId = "c1", createdAt = 1, updatedAt = 1,
    )

    private fun found(query: String, tags: List<String> = emptyList()) = itemMatches(item(), tags, searchWords(query))

    @Test fun everyPartOfASaveIsSearched() {
        listOf("weekend", "example.com", "huts", "boots", "hiking", "@sam").forEach { assertTrue(it, found(it)) }
    }

    @Test fun tagsAreSearchedToo() {
        assertFalse(found("summer"))
        assertTrue(found("summer", listOf("summer")))
    }

    @Test fun everyWordHasToBeThereInAnyOrder() {
        assertTrue(found("boots weekend"))
        assertFalse(found("weekend beach"))
    }

    @Test fun capitalsAccentsAndExtraSpacesDoNotMatter() {
        assertEquals(listOf("citta", "perche"), searchWords("  Città   PERCHÉ "))
        assertTrue(nameMatches("Città d'arte", searchWords("citta")))
        assertTrue(nameMatches("Citta d'arte", searchWords("CITTÀ")))
    }

    @Test fun anEmptySearchHasNoWords() {
        assertTrue(searchWords("   ").isEmpty())
    }

    @Test fun aLinkSitsUnderExactlyOneOfMusicSocialAndWeb() {
        fun pills(url: String) = listOf(SaveFilter.MUSIC, SaveFilter.SOCIAL, SaveFilter.WEB).filter { passesFilter(item(url = url), it) }
        assertEquals(listOf(SaveFilter.MUSIC), pills("https://open.spotify.com/track/1"))
        assertEquals(listOf(SaveFilter.SOCIAL), pills("https://www.instagram.com/reel/1"))
        assertEquals(listOf(SaveFilter.WEB), pills("https://example.com"))
    }

    @Test fun savedFilesSitUnderTheirOwnKind() {
        val photo = item(ItemKind.IMAGE, url = null, title = "a.jpg", mime = "image/jpeg")
        val video = item(ItemKind.VIDEO, url = null, title = "a.mp4", mime = "video/mp4")
        val pdf = item(ItemKind.PDF, url = null, title = "a.pdf", mime = "application/pdf")
        val zip = item(ItemKind.FILE, url = null, title = "a.zip", mime = "application/zip")
        assertTrue(passesFilter(photo, SaveFilter.PHOTOS))
        assertTrue(passesFilter(video, SaveFilter.VIDEOS))
        assertTrue(passesFilter(pdf, SaveFilter.DOCUMENTS))
        assertTrue(passesFilter(zip, SaveFilter.OTHER))
        listOf(photo, video, pdf).forEach { assertFalse(passesFilter(it, SaveFilter.OTHER)) }
        listOf(photo, video, pdf, zip).forEach { assertTrue(passesFilter(it, SaveFilter.ALL)) }
    }

    @Test fun anInstagramTitleShowsOnlyTheCaption() {
        val post = item(title = "Sam on Instagram: \"Sunset at the lake.\"")
        assertEquals("Sunset at the lake", post.displayTitle())
        assertEquals("Weekend in the mountains", item().displayTitle())
        assertEquals("https://www.example.com/page", item(title = "").displayTitle())
    }
}
