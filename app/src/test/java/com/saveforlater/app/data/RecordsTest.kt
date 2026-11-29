package com.saveforlater.app.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordsTest {
    private val records = Records(File("/data/files"))

    private fun collection(isPrivate: Boolean) = CollectionEntity(
        id = "c1", name = "Music", color = -256, icon = "headphones", parentId = null, isPinned = true,
        isPrivate = isPrivate, isSystem = false, sortOrder = 3, createdAt = 10, updatedAt = 20,
    )

    @Test fun collection_survivesAJsonRoundTrip() {
        for (flag in listOf(true, false)) {
            val back = records.collectionFromJson(records.collectionToJson(collection(flag)))
            assertEquals(collection(flag), back)
        }
    }

    @Test fun collection_fromAnOlderRecordIsNotPrivate() {
        // Records written before the "private" switch existed (or by the browser extension) have no such field.
        val old = records.collectionToJson(collection(true))
        old.remove("isPrivate")
        assertFalse(records.collectionFromJson(old).isPrivate)
    }

    @Test fun everySyncedCollectionFieldIsWrittenInTheRecord() {
        // A field that is synchronised but not written in the record would silently never arrive on the other device.
        val keys = records.collectionToJson(collection(false)).keys().asSequence().toSet()
        val missing = SyncTracker.COLLECTION_FIELDS.filter { it !in keys }
        assertTrue("Fields missing from the record: $missing", missing.isEmpty())
    }

    @Test fun item_survivesAJsonRoundTrip() {
        val item = ItemEntity(
            id = "i1", kind = ItemKind.LINK, url = "https://example.com", title = "T", description = "D", author = "@me", durationMs = 635_000,
            collectionId = "c1", isPinned = true, pinnedAt = 5, isPending = false, createdAt = 1, updatedAt = 2,
        )
        assertEquals(item, records.itemFromJson(records.itemToJson(item)))
    }

    @Test fun everySyncedItemFieldIsWrittenInTheRecord() {
        val item = ItemEntity(id = "i1", kind = ItemKind.LINK, url = "https://example.com", collectionId = "c1", createdAt = 1, updatedAt = 2)
        val keys = records.itemToJson(item).keys().asSequence().toSet()
        val missing = SyncTracker.ITEM_FIELDS.filter { it !in keys }
        assertTrue("Fields missing from the record: $missing", missing.isEmpty())
    }
}
