# VPN Connect untuk Android

<p align="center"><b>Bahasa Indonesia</b> · <a href="README.en.md">English</a></p>

[![CI](https://github.com/FauziFerdiansyah/vpn-connect-android/actions/workflows/ci.yml/badge.svg)](https://github.com/FauziFerdiansyah/vpn-connect-android/actions/workflows/ci.yml)
[![Rilis](https://img.shields.io/github/v/release/FauziFerdiansyah/vpn-connect-android)](https://github.com/FauziFerdiansyah/vpn-connect-android/releases/latest)
[![Lisensi: GPL v3](https://img.shields.io/badge/lisensi-GPL--3.0-blue)](LICENSE)

Aplikasi VPN satu ketuk untuk server OpenVPN yang meminta password **dan** kode TOTP setiap login. Kode 6 digitnya dihitung sendiri oleh aplikasi, jadi Anda tidak perlu membuka aplikasi authenticator, menyalin kode, lalu menempelkannya sebelum 30 detik habis.

<p>
  <img src="docs/disconnected.png" width="260" alt="Layar utama saat terputus">
  &nbsp;
  <img src="docs/connected.png" width="260" alt="Layar utama saat terhubung, dengan grafik lalu lintas">
</p>

[Unduh APK terbaru](../../releases/latest) · Android 12 ke atas · arm64

## Versi lain

| Platform | Repo | Unduh |
| --- | --- | --- |
| Android | [vpn-connect-android](https://github.com/FauziFerdiansyah/vpn-connect-android) (repo ini) | [APK](https://github.com/FauziFerdiansyah/vpn-connect-android/releases/latest) |
| macOS | [vpn-connect-mac](https://github.com/FauziFerdiansyah/vpn-connect-mac) | [DMG](https://github.com/FauziFerdiansyah/vpn-connect-mac/releases/latest) |
| Windows | [vpn-connect-win](https://github.com/FauziFerdiansyah/vpn-connect-win) | [Installer .exe](https://github.com/FauziFerdiansyah/vpn-connect-win/releases/latest) |

Ketiganya memakai cara login, perilaku sambung ulang, dan tampilan yang sama.

## Masalah yang diselesaikan

Server OpenVPN dengan TOTP biasanya membuat setiap sambungan jadi ritual kecil: buka aplikasi VPN, ketik password, pindah ke Google Authenticator, hafalkan 6 digit, kembali, ketik, dan berharap kodenya belum berganti. Kalau sinyal putus di jalan, ulangi lagi.

VPN Connect menyimpan TOTP seed di HP dan mengurus semua itu sendiri. Anda cukup menekan satu tombol.

## Kelebihan

- **Tanpa salin-tempel OTP.** Kode TOTP (RFC 6238) dibuat saat menyambung dan dikirim bersama password dalam format SCRV1 (static challenge OpenVPN).
- **Paham aturan "kode sekali pakai".** Kalau server menolak kode yang baru saja dipakai, aplikasi menunggu jendela 30 detik berikutnya lalu mencoba lagi, bukan mengulang kode yang sama. Setelah 3 kali ditolak, aplikasi berhenti dan memberi tahu alasannya.
- **Sambung ulang otomatis.** Pindah dari Wi-Fi ke data seluler (atau sebaliknya) langsung memicu sambung ulang lewat jaringan baru. Saat tidak ada jaringan sama sekali, aplikasi menunggu tanpa membuang baterai, lalu tersambung lagi begitu jaringan kembali.
- **Tahu kapan menyerah.** Kalau sambungan pertama tidak berhasil dalam 2 menit, atau sambung ulang tidak berhasil dalam 5 menit, VPN dimatikan dan muncul notifikasi. HP tidak tertahan offline tanpa batas.
- **Mengambil alih VPN lain.** VPN lain yang sedang aktif otomatis diputus saat Anda menyambung.
- **Kode TOTP tetap bisa dilihat.** Butuh kodenya untuk keperluan lain, misalnya login web? Halaman Pengaturan menampilkan kode saat ini, sisa detiknya, dan tombol Salin.
- **File .ovpn opsional.** Cukup isi alamat server, port, dan protokol. Impor file `.ovpn` hanya kalau server Anda memakai sertifikat.
- **Grafik lalu lintas langsung.** Unduh dan unggah 60 detik terakhir, bergerak mulus di 90/120 Hz.
- **Log aplikasi.** Catatan OpenVPN dan kejadian aplikasi bisa dilihat dan disalin dari dalam aplikasi, berguna saat bertanya ke admin VPN.
- **Bahasa Indonesia dan Inggris.** Bawaannya mengikuti bahasa HP, dan bisa diganti lewat menu Bahasa di Pengaturan atau di menu sistem "Bahasa aplikasi" (Android 13+).
- **Cadangan terenkripsi `.vpnc`.** Ekspor seluruh pengaturan (akun, server, file .ovpn, tema, bahasa) ke satu file bersandi, lalu impor di HP baru. File yang sama bisa dibuka VPN Connect untuk Mac dan Windows, begitu pula sebaliknya.
- **Pembaruan dari dalam aplikasi.** Popup memberi tahu saat ada versi baru; satu ketukan untuk mengunduh dan memasang.
- **Tema terang, gelap, dan otomatis.**

## Privasi

- Tidak ada akun, analitik, iklan, atau pelacak. Dependensinya hanya Jetpack Compose.
- Username, password, TOTP seed, dan file `.ovpn` disimpan di folder privat aplikasi dan tidak ikut backup Android (`allowBackup="false"`).
- Kredensial dikirim ke OpenVPN lewat socket management lokal, tidak pernah ditulis sebagai file auth.
- APK di halaman Releases kosong: tidak berisi akun, server, atau sertifikat siapa pun.
- Satu-satunya koneksi selain VPN adalah cek versi ke GitHub (`api.github.com`) untuk pembaruan otomatis: saat aplikasi dibuka, paling sering sejam sekali. Tidak ada data Anda yang dikirim, dan bisa dimatikan di Pengaturan → Pembaruan.

Catatan jujur: data di folder privat itu belum dienkripsi dengan Android Keystore. HP yang di-root bisa membacanya.

## Cara pakai

1. Unduh APK dari [Releases](../../releases/latest), buka di HP, lalu izinkan instal dari sumber tersebut.
2. Buka **Pengaturan** (ikon di kanan atas) dan isi:
   - Username dan password VPN
   - TOTP seed (base32, huruf A-Z dan angka 2-7), yaitu kunci yang sama dengan yang dipindai Google Authenticator dari QR code
   - Alamat server, port, dan protokol (TCP/UDP)
   - File `.ovpn` dari admin VPN, kalau server memakai sertifikat
3. Tekan **Simpan**, kembali, lalu ketuk tombol besar di tengah.

Saat pertama menyambung, Android akan meminta izin VPN dan izin notifikasi.

## Pembaruan

Mulai v1.9 aplikasi memberi tahu lewat popup saat ada versi baru di GitHub. Tekan **Perbarui**: APK diunduh, dicocokkan checksum SHA-256-nya, lalu Android meminta konfirmasi pasang. Pengaturan tidak hilang. Pertama kali, Android meminta izin "Instal aplikasi tidak dikenal" untuk VPN Connect.

Pengecekan bisa dimatikan atau dijalankan manual di Pengaturan → Pembaruan. Lebih suka memantau rilis dengan aplikasi terpisah? [Obtainium](https://github.com/ImranR98/Obtainium) juga bisa dipakai dengan link repo ini.

## Kebutuhan

- Android 12 (API 31) atau lebih baru
- Prosesor arm64 (64-bit)
- Server OpenVPN yang memakai password + TOTP lewat static challenge (SCRV1)

## Build dari source

Butuh JDK 17 dan Android SDK (compileSdk 37).

```bash
./gradlew :app:testDebugUnitTest      # unit test
./gradlew :app:assembleDebug          # APK debug
./gradlew :app:assembleRelease        # APK rilis, ditandatangani kunci debug
./gradlew :app:assembleDist           # APK rilis dengan kunci Anda sendiri
```

`assembleDist` membaca `keystore.properties` di root proyek (tidak ikut ke git):

```properties
storeFile=keystore/release.keystore
storePassword=...
keyAlias=...
keyPassword=...
```

## Cara kerjanya

`OvpnService` (sebuah `VpnService`) menjalankan binary OpenVPN 2.7 dan mengendalikannya lewat management interface di socket unix lokal. Aplikasi menjawab permintaan OpenVPN untuk membuka tunnel, memasang route dan DNS, melindungi socket agar tidak masuk ke tunnel sendiri, dan menyerahkan username serta password SCRV1 saat diminta. Logika TOTP, SCRV1, penyusun konfigurasi, dan parser management ada di `Ovpn.kt` dan diuji unit.

## Berkontribusi

Laporan bug, ide, dan pull request sangat diterima. Baca [CONTRIBUTING.md](CONTRIBUTING.md) untuk cara memulai, dan [Discussions](../../discussions) untuk bertanya. Setiap pull request otomatis diuji CI.

## Dukung proyek ini

Kalau aplikasi ini menghemat waktu Anda, dukungan lewat [Saweria](https://saweria.co/fauzi18) membantu pengembangannya tetap jalan.

## Lisensi

Kode aplikasi ini berlisensi [GNU GPL v3](LICENSE). Anda boleh memakai, mengubah, dan mendistribusikannya, termasuk untuk komersial, dengan syarat mencantumkan hak cipta asli dan merilis source code versi turunan di bawah lisensi yang sama.

## Lisensi pihak ketiga

`app/src/main/jniLibs/arm64-v8a/libopenvpn.so` dan `libovpnexec.so` berasal dari APK [OpenVPN for Android (ics-openvpn)](https://github.com/schwabe/ics-openvpn) versi 0.7.69 yang didistribusikan F-Droid. Keduanya adalah build [OpenVPN](https://github.com/OpenVPN/openvpn) dan berlisensi GNU GPL v2. Source code lengkapnya tersedia di kedua repositori tersebut.

VPN Connect tidak berafiliasi dengan OpenVPN Inc. maupun proyek ics-openvpn.

---

Dibuat oleh [fauzi-is-a.dev](https://fauzi-is-a.dev)
