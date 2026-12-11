package id.fauzi.vpnconnect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    @Test
    fun comparesVersionsNumerically() {
        assertTrue(Updater.isNewer("1.9", "1.8"))
        assertTrue(Updater.isNewer("1.10", "1.9"))
        assertTrue(Updater.isNewer("2.0", "1.99"))
        assertTrue(Updater.isNewer("1.8.1", "1.8"))
        assertFalse(Updater.isNewer("1.8", "1.8"))
        assertFalse(Updater.isNewer("1.8", "1.8.0"))
        assertFalse(Updater.isNewer("1.7", "1.8"))
    }

    @Test
    fun readsChecksumFromReleaseNotes() {
        val sha = "cd715b3c5d4c76805fc45ecad46dc276040443f49841755cbc6420b40d4f22b2"
        assertEquals(sha, Updater.shaFromNotes("**Instal** ...\\n\\nSHA-256: `$sha`\\n"))
        assertEquals(sha, Updater.shaFromNotes("SHA-256: $sha"))
        assertNull(Updater.shaFromNotes("no checksum here"))
        assertNull(Updater.shaFromNotes("SHA-256: `abc123`"))
    }

    @Test
    fun showsReleaseNotesInTheAppLanguage() {
        val body = "**Baru**\n- Cari di log.\n\n**Instal**: unduh APK.\n\nAndroid 12 ke atas, arm64.\n\n---\n\n**New**\n- Search the log.\n\nSHA-256: `" + "a".repeat(64) + "`"
        assertEquals("Baru\n- Cari di log.", Updater.notesFor(body, indonesian = true))
        assertEquals("New\n- Search the log.", Updater.notesFor(body, indonesian = false))
        assertEquals("Fix\n- One.", Updater.notesFor("**Fix**\n- One.", indonesian = false))
    }
}
