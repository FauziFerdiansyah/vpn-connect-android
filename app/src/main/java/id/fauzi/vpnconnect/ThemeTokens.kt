package id.fauzi.vpnconnect

/** The accent palette a profile uses; empty/unknown means the default orange brand theme. */
enum class AccentID(val id: String) {
    Orange("orange"), Blue("blue"), Purple("purple"), Red("red"), Yellow("yellow"), Green("green"), Gray("gray");

    companion object {
        fun of(raw: String?): AccentID = entries.firstOrNull { it.id == raw } ?: Orange
    }

    /** High-contrast download bars and download rate tint (ARGB), at least 4.5:1 on both backdrop ends. */
    fun downloadTrace(dark: Boolean): Long = when (this) {
        Orange -> if (dark) 0xFFFF9A3D else 0xFFAC4600
        Blue -> if (dark) 0xFF45B9FF else 0xFF005FBB
        Purple -> if (dark) 0xFFCE83FF else 0xFF7728C6
        Red -> if (dark) 0xFFFF7165 else 0xFFBD2632
        Yellow -> if (dark) 0xFFFFDB25 else 0xFF896400
        Green -> if (dark) 0xFF39EE81 else 0xFF00713D
        Gray -> if (dark) 0xFFF0F0F0 else 0xFF343434
    }
}

/**
 * Full token set for one accent in one mode. Values are the shared tokens used by the macOS and Windows apps
 * (ThemeTokens), so the three clients pick the same colors; the WCAG contrast test guards them.
 */
data class Tokens(
    val background: Long, val surface: Long,
    val ink: Long, val inkMuted: Long,
    val accent: Long, val accentEnd: Long, val accentStrong: Long, val onAccent: Long,
    val trackOff: Long, val knob: Long, val danger: Long,
    val blobs: List<Long>,
)

object ThemeTokens {
    val Light = Tokens(
        background = 0xFFFFF7E8, surface = 0xFFFFE6B8, ink = 0xFF2A1602, inkMuted = 0xFF5C4426,
        accent = 0xFFFF7A00, accentEnd = 0xFFFFC400, accentStrong = 0xFFD9480F, onAccent = 0xFF2A1602,
        trackOff = 0xFF8A8076, knob = 0xFFFFFFFF, danger = 0xFFB32222,
        blobs = listOf(0xB3FF8A1F, 0xCCFFD23F, 0x80FFB36B),
    )
    val Dark = Tokens(
        background = 0xFF1A0F05, surface = 0xFF0B0704, ink = 0xFFFFF4E3, inkMuted = 0xFFC9BBA6,
        accent = 0xFFFF7A00, accentEnd = 0xFFFFC400, accentStrong = 0xFFFF9A3D, onAccent = 0xFF2A1602,
        trackOff = 0xFF8A8076, knob = 0xFFFFFFFF, danger = 0xFFFF8787,
        blobs = listOf(0x73FF7A00, 0x40FFB300, 0x59C2410C),
    )

    fun tokens(id: AccentID, dark: Boolean): Tokens = when (id) {
        AccentID.Orange -> if (dark) Dark else Light
        AccentID.Blue -> if (dark) Tokens(
            background = 0xFF0A1220, surface = 0xFF060B14, ink = 0xFFE6F0FF, inkMuted = 0xFF9FB4D6,
            accent = 0xFF388BFD, accentEnd = 0xFF58A6FF, accentStrong = 0xFF79B8FF, onAccent = 0xFF08111F,
            trackOff = 0xFF7C8797, knob = 0xFFFFFFFF, danger = 0xFFFF8787,
            blobs = listOf(0x731F6FEB, 0x4058A6FF, 0x59123A77),
        ) else Tokens(
            background = 0xFFEAF3FF, surface = 0xFFC9DEFF, ink = 0xFF0E1F3D, inkMuted = 0xFF3D537A,
            accent = 0xFF1F6FEB, accentEnd = 0xFF2A6FDE, accentStrong = 0xFF0B4DA8, onAccent = 0xFFFFFFFF,
            trackOff = 0xFF5F5F66, knob = 0xFFFFFFFF, danger = 0xFFB32222,
            blobs = listOf(0xB33D86FF, 0xCC58A6FF, 0x801F6FEB),
        )
        AccentID.Purple -> if (dark) Tokens(
            background = 0xFF120A1E, surface = 0xFF0B0614, ink = 0xFFF1E8FF, inkMuted = 0xFFB7A6D6,
            accent = 0xFFA78BFA, accentEnd = 0xFFC4B5FD, accentStrong = 0xFFC4B5FD, onAccent = 0xFF14092B,
            trackOff = 0xFF8A8099, knob = 0xFFFFFFFF, danger = 0xFFFF8787,
            blobs = listOf(0x738B5CF6, 0x40A78BFA, 0x59412096),
        ) else Tokens(
            background = 0xFFF4EDFF, surface = 0xFFE2D2FF, ink = 0xFF241238, inkMuted = 0xFF5A4478,
            accent = 0xFF7C3AED, accentEnd = 0xFF9333EA, accentStrong = 0xFF6D28D9, onAccent = 0xFFFFFFFF,
            trackOff = 0xFF5F5F66, knob = 0xFFFFFFFF, danger = 0xFFB32222,
            blobs = listOf(0xB3A078FF, 0xCCC084FC, 0x808B5CF6),
        )
        AccentID.Red -> if (dark) Tokens(
            background = 0xFF1C0B08, surface = 0xFF120604, ink = 0xFFFFE9E4, inkMuted = 0xFFD6AFA4,
            accent = 0xFFFF6B62, accentEnd = 0xFFFF9E7A, accentStrong = 0xFFFF8A80, onAccent = 0xFF2B0A06,
            trackOff = 0xFF9C857C, knob = 0xFFFFFFFF, danger = 0xFFFF8787,
            blobs = listOf(0x73E5484D, 0x40FF8A65, 0x59701F1B),
        ) else Tokens(
            background = 0xFFFFF0EC, surface = 0xFFFFD7CC, ink = 0xFF3D140C, inkMuted = 0xFF7A4636,
            accent = 0xFFD32F2F, accentEnd = 0xFFC94028, accentStrong = 0xFFC62828, onAccent = 0xFFFFFFFF,
            trackOff = 0xFF5F5F66, knob = 0xFFFFFFFF, danger = 0xFFB32222,
            blobs = listOf(0xB3FF8A65, 0xCCFF9E7A, 0x80E5484D),
        )
        AccentID.Yellow -> if (dark) Tokens(
            background = 0xFF191204, surface = 0xFF100B02, ink = 0xFFFFF6D9, inkMuted = 0xFFD6C69B,
            accent = 0xFFFFD84D, accentEnd = 0xFFFFE896, accentStrong = 0xFFFFE896, onAccent = 0xFF241A03,
            trackOff = 0xFF99907A, knob = 0xFFFFFFFF, danger = 0xFFFF8787,
            blobs = listOf(0x73D9A000, 0x40FFD84D, 0x59664A00),
        ) else Tokens(
            background = 0xFFFFF8DF, surface = 0xFFFFEEB0, ink = 0xFF33270A, inkMuted = 0xFF6B5A2E,
            accent = 0xFFF5B800, accentEnd = 0xFFFFD84D, accentStrong = 0xFF8F6A00, onAccent = 0xFF2A1F02,
            trackOff = 0xFF5F5F66, knob = 0xFFFFFFFF, danger = 0xFFB32222,
            blobs = listOf(0xB3FFD84D, 0xCCFFE896, 0x80F5B800),
        )
        AccentID.Green -> if (dark) Tokens(
            background = 0xFF0A170C, surface = 0xFF060F07, ink = 0xFFE4F5E5, inkMuted = 0xFFA9C9AC,
            accent = 0xFF3FB950, accentEnd = 0xFF7BC96F, accentStrong = 0xFF7BD88F, onAccent = 0xFF06170A,
            trackOff = 0xFF7E9482, knob = 0xFFFFFFFF, danger = 0xFFFF8787,
            blobs = listOf(0x732FA44F, 0x407BC96F, 0x59174A1C),
        ) else Tokens(
            background = 0xFFEDF7EC, surface = 0xFFCFE9CC, ink = 0xFF123016, inkMuted = 0xFF3F5C43,
            accent = 0xFF1E7A38, accentEnd = 0xFF2F7A34, accentStrong = 0xFF1E7A38, onAccent = 0xFFFFFFFF,
            trackOff = 0xFF5F5F66, knob = 0xFFFFFFFF, danger = 0xFFB32222,
            blobs = listOf(0xB37BC96F, 0xCC9DE896, 0x802FA44F),
        )
        AccentID.Gray -> if (dark) Tokens(
            background = 0xFF141416, surface = 0xFF0C0C0E, ink = 0xFFF2F2F4, inkMuted = 0xFFA8A8B0,
            accent = 0xFF8A8A94, accentEnd = 0xFFB9B9C0, accentStrong = 0xFFC9C9D1, onAccent = 0xFF101012,
            trackOff = 0xFF8E8E93, knob = 0xFFFFFFFF, danger = 0xFFFF8787,
            blobs = listOf(0x735A5A66, 0x408A8A94, 0x59383842),
        ) else Tokens(
            background = 0xFFF2F2F4, surface = 0xFFDCDCE0, ink = 0xFF1D1D22, inkMuted = 0xFF5A5A64,
            accent = 0xFF5F5F66, accentEnd = 0xFF6E6E78, accentStrong = 0xFF4C4C52, onAccent = 0xFFFFFFFF,
            trackOff = 0xFF5F5F66, knob = 0xFFFFFFFF, danger = 0xFFB32222,
            blobs = listOf(0xB3AEAEB6, 0xCCC9C9D1, 0x807A7A85),
        )
    }
}
