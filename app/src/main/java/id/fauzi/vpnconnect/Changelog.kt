package id.fauzi.vpnconnect

/** One release in the changelog: version plus its highlights in both app languages. */
data class ChangelogEntry(val version: String, val english: List<String>, val indonesian: List<String>) {
    fun lines(indonesian: Boolean) = if (indonesian) this.indonesian else english
}

/**
 * The app's own release history, embedded so it works offline and shows real entries even without an update check.
 * Newest first; add an entry at the top on each release.
 */
object Changelog {
    val entries = listOf(
        ChangelogEntry(
            "1.21",
            english = listOf("Profiles survive a force stop: they are written safely and restored from the previous copy if a write was cut off"),
            indonesian = listOf("Profil tetap aman saat aplikasi dihentikan paksa: disimpan dengan aman dan dipulihkan dari salinan sebelumnya bila penyimpanan terpotong"),
        ),
        ChangelogEntry(
            "1.20",
            english = listOf(
                "Multiple VPN profiles: add servers in Settings > Profile, give each an optional name, and switch from the main panel or Settings",
                "Each profile can pick its own color theme (orange, blue, purple, red, yellow, green, gray) that the whole app follows, and changes apply instantly",
                "Switching profiles while connected disconnects and reconnects to the chosen profile",
            ),
            indonesian = listOf(
                "Multi profil VPN: tambah server di Pengaturan > Profil, beri nama opsional, dan pindah dari panel utama atau Pengaturan",
                "Setiap profil bisa memilih warna tema sendiri (oren, biru, ungu, merah, kuning, hijau, abu) yang diikuti seluruh aplikasi, dan perubahannya langsung terlihat",
                "Pindah profil saat tersambung akan memutus lalu menyambung ke profil yang dipilih",
            ),
        ),
        ChangelogEntry(
            "1.19",
            english = listOf(
                "Optional fingerprint or PIN check before the VPN connects",
            ),
            indonesian = listOf(
                "Opsi verifikasi sidik jari atau PIN sebelum VPN tersambung",
            ),
        ),
        ChangelogEntry(
            "1.18",
            english = listOf(
                "Settings scrolling is smoother while the VPN is connected",
            ),
            indonesian = listOf(
                "Gulir Pengaturan lebih halus saat VPN tersambung",
            ),
        ),
        ChangelogEntry(
            "1.17",
            english = listOf(
                "The Settings backdrop animates like the main screen while the VPN is connected",
            ),
            indonesian = listOf(
                "Latar Pengaturan ikut bergerak seperti layar utama saat VPN tersambung",
            ),
        ),
        ChangelogEntry(
            "1.16",
            english = listOf(
                "Smooth animated color transitions when switching between Light, Dark, and Auto themes",
                "Settings section cards are more clearly visible with larger titles and accent icons",
            ),
            indonesian = listOf(
                "Transisi warna mulus saat mengganti tema Terang, Gelap, dan Auto",
                "Kartu bagian Pengaturan lebih jelas terlihat dengan judul lebih besar dan ikon aksen",
            ),
        ),
        ChangelogEntry(
            "1.15",
            english = listOf(
                "Settings > Help opens the FAQ, privacy policy, and terms in your browser",
            ),
            indonesian = listOf(
                "Pengaturan > Bantuan membuka FAQ, kebijakan privasi, dan ketentuan di browser",
            ),
        ),
        ChangelogEntry(
            "1.14",
            english = listOf(
                "App exclusions: checked apps bypass the VPN and use the normal connection, like split tunneling",
                "A Changelog section at the bottom of Settings opens this history as a popup",
            ),
            indonesian = listOf(
                "Pengecualian aplikasi: aplikasi yang dicentang melewati VPN dan memakai koneksi biasa, seperti split tunneling",
                "Bagian Catatan perubahan di paling bawah Pengaturan membuka riwayat ini sebagai popup",
            ),
        ),
        ChangelogEntry(
            "1.13",
            english = listOf(
                "The update, \"Updated\", and backup popups share one card style with the Mac and Windows apps",
                "Settings > Network > \"Restore internet\" re-validates the network and confirms the internet answers",
                "The main README is now in English",
            ),
            indonesian = listOf(
                "Popup pembaruan, \"Berhasil diperbarui\", dan cadangan memakai satu gaya seperti app Mac dan Windows",
                "Pengaturan > Jaringan > \"Pulihkan koneksi\" menilai ulang jaringan dan memastikan internet menjawab",
                "README utama sekarang bahasa Inggris",
            ),
        ),
        ChangelogEntry(
            "1.12",
            english = listOf(
                "The \"Update complete\" popup appears once after an update and shows what changed, in the app's language",
            ),
            indonesian = listOf(
                "Popup \"Berhasil diperbarui\" muncul sekali setelah pembaruan dan menampilkan yang baru, dalam bahasa aplikasi",
            ),
        ),
        ChangelogEntry(
            "1.11",
            english = listOf(
                "Encrypted .vpnc backups: export and import the whole setup to move phones; opens in VPN Connect on Mac and Windows too",
                "Backup popup with a single passphrase field, a show/hide button, and animation while working",
            ),
            indonesian = listOf(
                "Cadangan terenkripsi .vpnc: ekspor dan impor seluruh pengaturan untuk pindah HP; bisa dibuka VPN Connect di Mac dan Windows juga",
                "Popup cadangan dengan satu kolom kata sandi, tombol tampilkan, dan animasi saat bekerja",
            ),
        ),
        ChangelogEntry(
            "1.10",
            english = listOf(
                "Log search: matching lines are highlighted and counted",
                "The Copy button copies only the search results",
            ),
            indonesian = listOf(
                "Cari di log: baris yang cocok disorot dan jumlahnya ditampilkan",
                "Tombol Salin hanya menyalin hasil pencarian",
            ),
        ),
        ChangelogEntry(
            "1.9",
            english = listOf(
                "In-app updates: a popup announces a new version, then one tap downloads and installs it",
                "Animated turbo snail logo while the VPN is connected",
            ),
            indonesian = listOf(
                "Pembaruan dari dalam aplikasi: popup memberi tahu saat ada versi baru, lalu satu ketukan untuk mengunduh dan memasang",
                "Logo siput turbo beranimasi saat VPN terhubung",
            ),
        ),
    )
}
