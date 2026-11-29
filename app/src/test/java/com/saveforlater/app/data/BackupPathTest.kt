package com.saveforlater.app.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** A restored backup may only write inside the folder of the saved files. */
class BackupPathTest {
    private val files = File("build/tmp/backup-test/files").canonicalFile
    private val items = File(files, "items")

    @Test fun aFileOfASaveIsWrittenInItsFolder() {
        assertEquals(File(items, "id-1/photo.jpg"), backupTarget(files, items, "items/id-1/photo.jpg"))
    }

    @Test fun namesThatClimbOutAreRefused() {
        assertNull(backupTarget(files, items, "items/../../shared_prefs/settings.xml"))
        assertNull(backupTarget(files, items, "items/id-1/../../../databases/app.db"))
        assertNull(backupTarget(files, items, "../outside.txt"))
    }

    @Test fun theFolderItselfOrALookalikeIsRefused() {
        assertNull(backupTarget(files, items, "items"))
        assertNull(backupTarget(files, items, "items-other/x"))
    }

    @Test fun aHarmlessDetourThatStaysInsideIsAccepted() {
        assertNotNull(backupTarget(files, items, "items/id-1/../id-2/a.txt"))
    }
}
