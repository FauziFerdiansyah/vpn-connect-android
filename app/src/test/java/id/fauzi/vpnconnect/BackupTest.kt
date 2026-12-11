package id.fauzi.vpnconnect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BackupTest {
    private val pass = "correct horse battery staple"
    private fun fixture(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()

    private fun expectKind(kind: BackupException.Kind, block: () -> Unit) {
        try {
            block()
            fail("expected $kind")
        } catch (e: BackupException) {
            assertEquals(kind, e.kind)
        }
    }

    @Test
    fun opensTheReferenceFileMadeFromTheSpec() {
        val d = Backup.decrypt(fixture("reference.vpnc"), pass)
        assertEquals("vpn.example.com", d.host)
        assertEquals("443", d.port)
        assertEquals("tcp-client", d.proto)
        assertEquals("someone", d.username)
        assertEquals("p@ss=word#1", d.password)
        assertEquals("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", d.totpSeed)
        assertEquals("client.ovpn", d.profileName)
        assertTrue(d.profileContent!!.contains("<ca>"))
        assertTrue(d.autoConnect)
        assertEquals("dark", d.theme)
    }

    @Test
    fun opensFilesExportedByTheMacAndWindowsApps() {
        val mac = Backup.decrypt(fixture("mac.vpnc"), pass)
        assertEquals("macos", mac.exportedFrom)
        assertEquals("from-mac", mac.username)
        assertEquals("m@c pass", mac.password)
        assertEquals("work.ovpn", mac.profileName)
        assertEquals("light", mac.theme)

        val windows = Backup.decrypt(fixture("windows.vpnc"), pass)
        assertEquals("windows", windows.exportedFrom)
        assertEquals("udp", windows.proto)
        assertEquals("from-windows", windows.username)
        assertEquals("id", windows.language)

        // Written by this app's own encrypt; the macOS and Windows code were checked against the same file.
        val android = Backup.decrypt(fixture("android.vpnc"), pass)
        assertEquals("android", android.exportedFrom)
        assertEquals("from-android", android.username)
        assertNull(android.profileContent)
    }

    @Test
    fun rejectsWrongPassphraseAndForeignFiles() {
        expectKind(BackupException.Kind.WrongPassphrase) { Backup.decrypt(fixture("reference.vpnc"), "wrong passphrase!") }
        expectKind(BackupException.Kind.NotBackup) { Backup.decrypt("{}", pass) }
        expectKind(BackupException.Kind.NotBackup) { Backup.check("{}") }
        Backup.check(fixture("reference.vpnc"))
        expectKind(BackupException.Kind.NotBackup) { Backup.decrypt("client\nremote 1.2.3.4 1194", pass) }
        expectKind(BackupException.Kind.Unsupported) { Backup.decrypt(fixture("reference.vpnc").replace(Regex("\"version\"\\s*:\\s*1"), "\"version\": 2"), pass) }
    }

    @Test
    fun roundTripsAndDetectsTampering() {
        val data = BackupData(
            exportedAt = "2026-12-11T10:00:00Z", host = "vpn.example.com", port = "1194", proto = "udp",
            username = "u", password = "pässwörd ✓", totpSeed = "GEZDGNBVGY3TQOJQ", theme = "light", language = "id",
        )
        val file = Backup.encrypt(data, "long enough pass", iterations = 1000)
        val back = Backup.decrypt(file, "long enough pass")
        assertEquals(data, back)
        assertNull(back.profileContent)
        assertTrue("payload must not be readable", !file.contains("vpn.example.com") && !file.contains("GEZDGNBV"))

        val withProfile = data.copy(profileName = "work.ovpn", profileContent = "client\n<ca>\nX\n</ca>\n")
        assertEquals(withProfile, Backup.decrypt(Backup.encrypt(withProfile, "long enough pass", iterations = 1000), "long enough pass"))

        val tampered = file.replace(Regex("\"data\": \"(.)")) { m -> "\"data\": \"" + (if (m.groupValues[1] == "A") "B" else "A") }
        expectKind(BackupException.Kind.WrongPassphrase) { Backup.decrypt(tampered, "long enough pass") }
    }

    @Test
    fun pbkdf2MatchesRfc7914Vector() {
        // RFC 7914 section 11: PBKDF2-HMAC-SHA256("passwd", "salt", 1, 64).
        val out = Backup.pbkdf2("passwd".toByteArray(), "salt".toByteArray(), 1, 64).joinToString("") { "%02x".format(it) }
        assertEquals(
            "55ac046e56e3089fec1691c22544b605f94185216dde0465e68b9d57c20dacbc49ca9cccf179b645991664b39d77ef317c71b845b1e30bd509112041d3a19783",
            out,
        )
    }
}
