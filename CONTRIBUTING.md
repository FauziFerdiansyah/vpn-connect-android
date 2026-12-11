# Berkontribusi ke VPN Connect

Terima kasih sudah mau ikut membangun aplikasi ini. Laporan bug, ide, terjemahan, perbaikan kode, dan bantuan menjawab pertanyaan orang lain semuanya berarti.

## Cara ikut serta

- **Menemukan bug?** Buka [issue baru](../../issues/new/choose) dengan template "Laporan bug".
- **Punya ide?** Pakai template "Usulan fitur". Untuk ide besar, diskusikan dulu di issue sebelum menulis kode supaya tidak ada kerja yang terbuang.
- **Butuh bantuan memakai aplikasi?** Tanyakan di [Discussions](../../discussions).
- **Menemukan celah keamanan?** Jangan buka issue publik; ikuti [SECURITY.md](SECURITY.md).
- **Ingin mulai dari yang kecil?** Cari issue berlabel `good first issue`.

## Menyiapkan proyek

Butuh JDK 17 dan Android SDK dengan platform API 37 (Android Studio versi terbaru sudah cukup).

```bash
git clone https://github.com/<akun-anda>/vpn-connect-android.git
cd vpn-connect-android
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

APK debug ditandatangani kunci debug Anda sendiri. Kalau di HP sudah ada versi rilis dari halaman Releases, hapus dulu (data Pengaturan ikut terhapus), karena tanda tangannya berbeda.

Binary OpenVPN hanya tersedia untuk arm64, jadi aplikasi perlu diuji di HP arm64 atau emulator arm64.

## Alur pull request

1. Fork repo ini dan buat branch dari `main`, misalnya `fix/reconnect-loop` atau `feat/widget`.
2. Buat perubahan sekecil mungkin yang menyelesaikan satu hal.
3. Jalankan `./gradlew :app:testDebugUnitTest :app:lintDebug` sampai lolos.
4. Buka pull request ke `main` dan isi templatenya.

Setiap pull request otomatis dicek CI: unit test, Android lint, dan build APK. APK debug hasil build bisa diunduh dari halaman run CI untuk dicoba reviewer. Pull request digabung setelah CI hijau dan disetujui maintainer.

## Panduan kode

- Kotlin dengan gaya resmi (`kotlin.code.style=official`), UI dengan Jetpack Compose.
- Logika murni (TOTP, parser, perhitungan) taruh di file tanpa ketergantungan Android seperti `Ovpn.kt` atau `ChartMath.kt`, lalu beri unit test di `app/src/test`.
- Teks di UI berbahasa Indonesia.
- Hindari menambah library baru tanpa diskusi. Kalau memang perlu, pilih versi yang sudah rilis minimal 7 hari.
- Warna diambil dari `Palette` di `Ui.kt` supaya tema terang dan gelap tetap konsisten.

## Data pribadi

Aplikasi ini mengurus kredensial VPN. Jangan pernah memasukkan password, TOTP seed, isi file `.ovpn`, atau alamat server sungguhan ke kode, test, issue, maupun screenshot. Pakai nilai contoh seperti `vpn.example.com` dan seed test RFC 6238.

## Lisensi

Dengan mengirim kontribusi, Anda setuju kontribusi itu dirilis di bawah lisensi [GPL-3.0](LICENSE) yang sama dengan proyek ini.
