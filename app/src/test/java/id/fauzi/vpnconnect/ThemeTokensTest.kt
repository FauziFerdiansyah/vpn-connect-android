package id.fauzi.vpnconnect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTokensTest {

    private fun channel(v: Int): Double {
        val c = v / 255.0
        return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
    }

    private fun luminance(argb: Long): Double =
        0.2126 * channel((argb shr 16 and 0xFF).toInt()) +
            0.7152 * channel((argb shr 8 and 0xFF).toInt()) +
            0.0722 * channel((argb and 0xFF).toInt())

    private fun contrast(a: Long, b: Long): Double {
        val (hi, lo) = listOf(luminance(a), luminance(b)).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    @Test
    fun displayNameFallsBackToUserAtHost() {
        assertEquals("VPN", Profile().displayName)
        assertEquals("vpn.example.com", Profile(host = "vpn.example.com").displayName)
        assertEquals("andi@vpn.example.com", Profile(host = "vpn.example.com", username = "andi").displayName)
        assertEquals("Kantor", Profile(name = "Kantor", host = "vpn.example.com", username = "andi").displayName)
    }

    @Test
    fun accentIdParsing() {
        assertEquals(AccentID.Orange, AccentID.of(null))
        assertEquals(AccentID.Orange, AccentID.of(""))
        assertEquals(AccentID.Orange, AccentID.of("black"))
        assertEquals(AccentID.Green, AccentID.of("green"))
        assertEquals(7, AccentID.entries.size)
    }

    @Test
    fun themeContrastMeetsWCAG() {
        for (accent in AccentID.entries) {
            for (dark in listOf(false, true)) {
                val t = ThemeTokens.tokens(accent, dark)
                val name = "${accent.id} ${if (dark) "dark" else "light"}"
                for (bg in listOf(t.background, t.surface)) {
                    assertTrue("$name ink", contrast(t.ink, bg) >= 4.5)
                    assertTrue("$name inkMuted", contrast(t.inkMuted, bg) >= 4.5)
                    assertTrue("$name danger", contrast(t.danger, bg) >= 4.5)
                    assertTrue("$name trackOff", contrast(t.trackOff, bg) >= 3.0)
                }
                assertTrue("$name text on accent", contrast(t.onAccent, t.accent) >= 4.5)
                assertTrue("$name text on accent end", contrast(t.onAccent, t.accentEnd) >= 4.5)
                assertTrue("$name knob on track", contrast(t.knob, t.trackOff) >= 3.0)
                for (bg in listOf(t.background, t.surface)) {
                    assertTrue("$name download bars", contrast(accent.downloadTrace(dark), bg) >= 4.5)
                }
            }
        }
    }
}
