package com.saveforlater.app.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rules for a record changed on two devices, tried without needing a second device. */
class SyncMergeTest {
    private fun revs(vararg fields: Pair<String, Long>) = JSONObject().also { o -> fields.forEach { o.put(it.first, it.second) } }

    private fun known(rev: Long, fields: JSONObject = JSONObject(), deleted: Boolean = false, dirty: Boolean = false) =
        SyncMetaEntity("item", "i1", deleted = deleted, rev = rev, device = "phone", fieldRevs = fields.toString(), dirty = dirty)

    private fun merge(local: SyncMetaEntity?, remoteRev: Long, remoteRevs: JSONObject = JSONObject(), remoteDeleted: Boolean = false) =
        planMerge("item", "i1", local, remoteDeleted, remoteRev, "pc", remoteRevs)

    @Test fun aRecordNeverSeenIsTakenWhole() {
        val plan = merge(null, 10, revs("title" to 10L, "notes" to 8L)) as MergePlan.Update
        assertEquals(setOf("title", "notes"), plan.winning)
        assertEquals(10L, plan.meta.rev)
        assertEquals("pc", plan.meta.device)
        assertFalse(plan.meta.dirty)
    }

    @Test fun differentFieldsChangedOnTheTwoDevicesBothSurvive() {
        // The title was changed on the PC, the notes on the phone.
        val local = known(30, revs("title" to 5L, "notes" to 30L), dirty = true)
        val plan = merge(local, 20, revs("title" to 20L, "notes" to 5L)) as MergePlan.Update
        assertEquals(setOf("title"), plan.winning)
        assertTrue("the notes changed here still have to be sent", plan.meta.dirty)
        val merged = JSONObject(plan.meta.fieldRevs)
        assertEquals(20L, merged.getLong("title"))
        assertEquals(30L, merged.getLong("notes"))
        assertEquals(30L, plan.meta.rev)
        assertEquals("phone", plan.meta.device)
    }

    @Test fun theSameFieldChangedTwiceKeepsTheNewerChange() {
        val newerHere = merge(known(40, revs("title" to 40L)), 20, revs("title" to 20L)) as MergePlan.Update
        assertTrue(newerHere.winning.isEmpty())
        val newerThere = merge(known(20, revs("title" to 20L)), 40, revs("title" to 40L)) as MergePlan.Update
        assertEquals(setOf("title"), newerThere.winning)
        assertFalse(newerThere.meta.dirty)
    }

    @Test fun aDeletionThereRemovesARecordNotTouchedSince() {
        val plan = merge(known(10), 20, remoteDeleted = true) as MergePlan.Remove
        assertTrue(plan.meta.deleted)
        assertFalse(plan.meta.dirty)
        assertEquals(20L, plan.meta.rev)
    }

    @Test fun anEditMadeAfterADeletionBringsTheRecordBack() {
        val plan = merge(known(30, revs("title" to 30L)), 20, remoteDeleted = true) as MergePlan.Record
        assertFalse(plan.meta.deleted)
        assertTrue("it has to be sent again", plan.meta.dirty)
    }

    @Test fun aDeletionHereBeatsAnOlderEditThere() {
        val plan = merge(known(30, deleted = true), 20, revs("title" to 20L)) as MergePlan.Record
        assertTrue(plan.meta.deleted)
        assertTrue(plan.meta.dirty)
    }

    @Test fun anEditThereAfterADeletionHereRestoresEveryField() {
        val plan = merge(known(20, revs("title" to 5L, "notes" to 18L), deleted = true), 30, revs("title" to 30L, "notes" to 5L)) as MergePlan.Update
        assertEquals(setOf("title", "notes"), plan.winning)
        assertFalse(plan.meta.deleted)
    }

    @Test fun aDeletionOfSomethingNeverSeenIsOnlyRemembered() {
        val plan = merge(null, 15, remoteDeleted = true) as MergePlan.Record
        assertTrue(plan.meta.deleted)
        assertFalse(plan.meta.dirty)
        assertEquals(15L, plan.meta.rev)
    }

    @Test fun twoDeletionsStayDeleted() {
        val plan = merge(known(25, deleted = true), 30, remoteDeleted = true) as MergePlan.Remove
        assertEquals(30L, plan.meta.rev)
        assertFalse(plan.meta.dirty)
    }
}
