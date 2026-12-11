package id.fauzi.vpnconnect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OvpnTest {
    @Test
    fun totpMatchesRfc6238Vectors() {
        val seed = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"
        assertEquals("287082", Totp.code(seed, 59))
        assertEquals("081804", Totp.code(seed, 1_111_111_109))
        assertEquals("005924", Totp.code(seed, 1_234_567_890))
        assertEquals("279037", Totp.code(seed, 2_000_000_000))
    }

    @Test
    fun scrv1MatchesCliPayload() {
        assertTrue(Totp.scrv1("s3cr3t!", "123456").startsWith("SCRV1:czNjcjN0IQ==:"))
        assertEquals("SCRV1:czNjcjN0IQ==:MTIzNDU2", Totp.scrv1("s3cr3t!", "123456"))
    }

    @Test
    fun configReplacesRemotesAndKeepsInlineBlocks() {
        val profile = "client\nremote 1.2.3.4 1194 udp\nremote 1.2.3.4 9443 tcp\nverb 3\n<ca>\nremoteABC\n</ca>\n"
        val cfg = Ovpn.buildConfig(profile, "1.2.3.4", "9443", "tcp-client", "/data/x/mgmt.sock")
        assertEquals(listOf("remote 1.2.3.4 9443 tcp-client"), cfg.lines().filter { it.startsWith("remote ") })
        assertTrue(cfg.contains("<ca>\nremoteABC\n</ca>"))
        assertTrue(cfg.contains("management /data/x/mgmt.sock unix"))
        assertEquals(1, cfg.lines().count { it.startsWith("verb ") })
    }

    @Test
    fun parsesNeedOk() {
        assertEquals(
            NeedOk("IFCONFIG", "10.8.3.252 255.255.252.0 1500 subnet"),
            Ovpn.parseNeedOk("Need 'IFCONFIG' confirmation MSG:10.8.3.252 255.255.252.0 1500 subnet"),
        )
        assertEquals(NeedOk("PROTECTFD", "protect_fd_nonlocal"), Ovpn.parseNeedOk("Need 'PROTECTFD' confirmation MSG:protect_fd_nonlocal"))
    }

    @Test
    fun routesAreMaskedAndFilteredByGateway() {
        assertEquals(Cidr("128.0.0.0", 1), Ovpn.route("128.0.0.0", "128.0.0.0"))
        assertEquals(Cidr("10.1.0.0", 16), Ovpn.route("10.1.2.3", "255.255.0.0"))
        assertEquals(22, Ovpn.maskToPrefix("255.255.252.0"))
        assertTrue(Ovpn.sameSubnet("10.8.0.1", "10.8.3.252", "255.255.252.0"))
        assertFalse(Ovpn.sameSubnet("192.168.1.1", "10.8.3.252", "255.255.252.0"))
    }

    @Test
    fun quotesManagementArguments() {
        assertEquals("\"a\\\\b\\\"c\"", Ovpn.quote("a\\b\"c"))
    }

    @Test
    fun chartLensKeepsEndsAndOrder() {
        assertEquals(0f, ChartMath.lens(0f), 1e-5f)
        assertEquals(1f, ChartMath.lens(1f), 1e-5f)
        assertEquals(0.5f, ChartMath.lens(0.5f), 1e-5f)
        var last = ChartMath.lens(-0.05f)
        for (i in -4..105) {
            val x = ChartMath.lens(i / 100f)
            assertTrue("lens must keep bars in time order", x > last)
            last = x
        }
        // A second is wider in the middle than at the sides.
        val middle = ChartMath.lens(0.51f) - ChartMath.lens(0.49f)
        val side = ChartMath.lens(0.03f) - ChartMath.lens(0.01f)
        assertTrue(middle > side * 1.2f)
    }

    @Test
    fun chartBarsGrowInAndSinkAway() {
        assertEquals(0f, ChartMath.envelope(1f), 1e-5f)
        assertEquals(0f, ChartMath.envelope(0f), 1e-5f)
        assertEquals(1f, ChartMath.envelope(0.5f), 1e-5f)
        assertEquals(1f, ChartMath.position(5_000_000_000L, 5_000_000_000L), 1e-5f)
        assertEquals(0f, ChartMath.position(0L, 60_000_000_000L), 1e-5f)
    }

    @Test
    fun configWorksWithoutOvpnFile() {
        val cfg = Ovpn.buildConfig("", "vpn.example.com", "1194", "udp", "/data/x/mgmt.sock")
        assertTrue(cfg.startsWith("client\n"))
        assertTrue(cfg.contains("remote vpn.example.com 1194 udp"))
        assertTrue(cfg.contains("auth-user-pass"))
    }

    @Test
    fun profileWithoutOvpnIsReady() {
        val p = Profile(username = "u", password = "p", totpSeed = "GEZDGNBVGY3TQOJQ", host = "vpn.example.com", port = "1194")
        assertEquals(null, p.problem())
    }
}
