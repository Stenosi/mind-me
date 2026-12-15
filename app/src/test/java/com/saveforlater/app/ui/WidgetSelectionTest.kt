package com.saveforlater.app.ui

import com.saveforlater.app.data.CollectionEntity
import com.saveforlater.app.data.ItemEntity
import com.saveforlater.app.data.ItemKind
import com.saveforlater.app.util.formatPlayTime
import com.saveforlater.app.widget.collectionTileHeight
import com.saveforlater.app.widget.collectionsShown
import com.saveforlater.app.widget.pinnedCollections
import com.saveforlater.app.widget.rediscover
import com.saveforlater.app.widget.reviewList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the widgets show, and the time written on the audio player. */
class WidgetSelectionTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 100 * day

    private fun collection(id: String, pinned: Boolean = false, secret: Boolean = false, name: String = id) =
        CollectionEntity(id = id, name = name, color = 0, icon = "folder", isPinned = pinned, isPrivate = secret, createdAt = 1, updatedAt = 1)

    private fun item(id: String, age: Int = 1, new: Boolean = true, pinnedAt: Long? = null, collectionId: String = "open") =
        ItemEntity(
            id = id, kind = ItemKind.LINK, url = "https://example.com/$id", collectionId = collectionId,
            isPinned = pinnedAt != null, pinnedAt = pinnedAt, isPending = new, createdAt = now - age * day, updatedAt = 1,
        )

    private val collections = listOf(collection("open"), collection("secret", pinned = true, secret = true))

    @Test fun pinnedCollectionsAreShownPrivateOnesToo() {
        val list = collections + collection("b", pinned = true, name = "beta") + collection("a", pinned = true, name = "Alpha")
        assertEquals(listOf("a", "b", "secret"), pinnedCollections(list).map { it.id })
    }

    @Test fun toReviewPutsPinnedFirstThenNewestUnopened() {
        val items = listOf(
            item("old-new", age = 9), item("fresh-new", age = 1), item("seen", new = false),
            item("pin-early", new = false, pinnedAt = 1), item("pin-late", pinnedAt = 2),
        )
        assertEquals(listOf("pin-late", "pin-early", "fresh-new", "old-new"), reviewList(items, collections).map { it.id })
    }

    @Test fun nothingSavedInAPrivateCollectionReachesAWidget() {
        val hidden = listOf(item("s", age = 30, pinnedAt = 3, collectionId = "secret"))
        assertEquals(emptyList<String>(), reviewList(hidden, collections).map { it.id })
        assertNull(rediscover(hidden, collections, now, 0))
    }

    @Test fun rediscoverPrefersOldSavesNeverOpenedAndChangesEachDay() {
        val items = listOf(item("a", age = 30), item("b", age = 20), item("seen", age = 40, new = false), item("fresh", age = 1))
        assertEquals("a", rediscover(items, collections, now, 0)?.id)
        assertEquals("b", rediscover(items, collections, now, 1)?.id)
        assertEquals("a", rediscover(items, collections, now, 2)?.id)
    }

    @Test fun rediscoverStillShowsSomethingInANewLibrary() {
        assertEquals("fresh", rediscover(listOf(item("fresh")), collections, now, 5)?.id)
        assertNull(rediscover(emptyList(), collections, now, 5))
    }

    @Test fun oneCellTallShowsOneRowThatFillsTheCardWithoutScrolling() {
        for (collections in listOf(1, 2, 4, 8)) assertEquals(69, collectionTileHeight(100, collections))
        // never taller than the room, even in the smallest one-cell widget
        for (height in 56..139) assertTrue("$height", collectionTileHeight(height, 4) <= height - 30)
    }

    @Test fun oneCellTallOffersOnlyTheRowThatFits() {
        assertEquals(1, collectionsShown(80, 1))
        assertEquals(2, collectionsShown(80, 2))
        assertEquals(2, collectionsShown(80, 7))
        assertEquals(0, collectionsShown(80, 0))
        // taller widgets, and a height the home screen did not tell, show them all
        assertEquals(7, collectionsShown(200, 7))
        assertEquals(7, collectionsShown(0, 7))
    }

    @Test fun upToThreeRowsFitATallerWidgetWithoutScrolling() {
        for (height in listOf(160, 200, 220, 330)) {
            for (collections in 1..6) {
                val rows = (collections + 1) / 2
                val used = rows * collectionTileHeight(height, collections) + (rows - 1) * 8
                assertTrue("$collections in $height dp use $used", used < height - 30)
            }
        }
        assertEquals(80, collectionTileHeight(200, 4))
        assertEquals(96, collectionTileHeight(400, 1))
    }

    @Test fun moreRowsShareTheRoomThenScroll() {
        assertEquals(69, collectionTileHeight(330, 8))
        assertEquals(44, collectionTileHeight(200, 12))
    }

    @Test fun playTimes() {
        assertEquals("0:00", formatPlayTime(0))
        assertEquals("0:07", formatPlayTime(7_200))
        assertEquals("12:34", formatPlayTime(754_000))
        assertEquals("1:02:03", formatPlayTime(3_723_000))
    }
}
