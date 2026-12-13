# VPN Connect for Android

<p align="center"><a href="README.id.md">Bahasa Indonesia</a> · <b>English</b></p>

[![CI](https://github.com/FauziFerdiansyah/vpn-connect-android/actions/workflows/ci.yml/badge.svg)](https://github.com/FauziFerdiansyah/vpn-connect-android/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/FauziFerdiansyah/vpn-connect-android)](https://github.com/FauziFerdiansyah/vpn-connect-android/releases/latest)
[![License: GPL v3](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE)

A one-tap VPN app for OpenVPN servers that ask for a password **and** a TOTP code at every login. The app computes the 6-digit code itself, so you never open an authenticator app, copy the code, and paste it before the 30 seconds run out.

<p>
  <img src="docs/disconnected.png" width="260" alt="Main screen while disconnected">
  &nbsp;
  <img src="docs/connected.png" width="260" alt="Main screen while connected, with the traffic chart">
</p>

[Download the latest APK](../../releases/latest) · Android 12 and later · arm64

## Other versions

| Platform | Repo | Download |
| --- | --- | --- |
| Android | [vpn-connect-android](https://github.com/FauziFerdiansyah/vpn-connect-android) (this repo) | [APK](https://github.com/FauziFerdiansyah/vpn-connect-android/releases/latest) |
| macOS | [vpn-connect-mac](https://github.com/FauziFerdiansyah/vpn-connect-mac) | [DMG](https://github.com/FauziFerdiansyah/vpn-connect-mac/releases/latest) |
| Windows | [vpn-connect-win](https://github.com/FauziFerdiansyah/vpn-connect-win) | [Installer .exe](https://github.com/FauziFerdiansyah/vpn-connect-win/releases/latest) |

All three share the same login method, reconnect behavior, and look.

## The problem it solves

An OpenVPN server with TOTP usually turns every connection into a small ritual: open the VPN app, type the password, switch to Google Authenticator, memorize 6 digits, switch back, type them, and hope the code has not changed. If the signal drops on the way, do it all again.

VPN Connect keeps the TOTP seed on the phone and handles all of that. You press one button.

## Features

- **No OTP copy and paste.** The TOTP code (RFC 6238) is generated when connecting and sent with the password in SCRV1 format (OpenVPN static challenge).
- **Understands one-time codes.** If the server rejects a code that was just used, the app waits for the next 30-second window and tries again instead of repeating the same code. After 3 rejections it stops and tells you why.
- **Automatic reconnect.** Moving from Wi-Fi to mobile data (or back) immediately reconnects over the new network. With no network at all, the app waits without draining the battery and reconnects as soon as the network returns.
- **Knows when to give up.** If the first connection does not succeed within 2 minutes, or a reconnect within 5 minutes, the VPN is turned off and a notification appears. The phone is never stuck offline indefinitely.
- **Takes over from other VPNs.** Any other active VPN is disconnected when you connect.
- **The TOTP code stays visible.** Need the code for something else, like a web login? Settings shows the current code, the seconds left, and a Copy button.
- **.ovpn file optional.** Server address, port, and protocol are enough. Import a `.ovpn` file only if your server uses certificates.
- **Live traffic chart.** Download and upload for the last 60 seconds, moving smoothly at 90/120 Hz.
- **App log.** OpenVPN output and app events can be viewed and copied inside the app, handy when asking the VPN admin for help.
- **Indonesian and English.** Follows the phone language by default, and can be changed in the Language menu in Settings or in the system "App languages" menu (Android 13+).
- **Light, dark, and automatic theme.**

## Privacy

- No accounts, analytics, ads, or trackers. The only dependency is Jetpack Compose.
- Username, password, TOTP seed, and the `.ovpn` file are stored in the app's private folder and excluded from Android backup (`allowBackup="false"`).
- Credentials reach OpenVPN over a local management socket and are never written to an auth file.
- The APK on the Releases page is empty: it contains nobody's account, server, or certificates.

Honest note: the data in that private folder is not yet encrypted with the Android Keystore. A rooted phone can read it.

## How to use

1. Download the APK from [Releases](../../releases/latest), open it on the phone, and allow installs from that source.
2. Open **Settings** (icon at the top right) and fill in:
   - VPN username and password
   - TOTP seed (base32, letters A-Z and digits 2-7), the same key Google Authenticator scans from the QR code
   - Server address, port, and protocol (TCP/UDP)
   - The `.ovpn` file from the VPN admin, if the server uses certificates
3. Tap **Save**, go back, and tap the big button in the middle.

On the first connection, Android asks for VPN and notification permission.

## Requirements

- Android 12 (API 31) or later
- arm64 (64-bit) processor
- An OpenVPN server that uses password + TOTP through static challenge (SCRV1)

## Build from source

Requires JDK 17 and the Android SDK (compileSdk 37).

```bash
./gradlew :app:testDebugUnitTest      # unit tests
./gradlew :app:assembleDebug          # debug APK
./gradlew :app:assembleRelease        # release APK, signed with the debug key
./gradlew :app:assembleDist           # release APK with your own key
```

`assembleDist` reads `keystore.properties` in the project root (not in git):

```properties
storeFile=keystore/release.keystore
storePassword=...
keyAlias=...
keyPassword=...
```

## How it works

`OvpnService` (a `VpnService`) runs the OpenVPN 2.7 binary and drives it through the management interface on a local unix socket. The app answers OpenVPN's requests to open the tunnel, sets up routes and DNS, protects sockets so they stay out of the tunnel, and hands over the username and SCRV1 password when asked. TOTP, SCRV1, the config builder, and the management parser live in `Ovpn.kt` and are unit tested.

## Contributing

Bug reports, ideas, and pull requests are very welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) to get started, and ask questions in [Discussions](../../discussions). Every pull request is tested by CI.

## Support the project

If the app saves you time, support through [Saweria](https://saweria.co/fauzi18) helps keep development going.

## License

The app code is licensed under the [GNU GPL v3](LICENSE). You may use, change, and distribute it, commercially too, as long as you keep the original copyright and release the source of derived versions under the same license.

## Third-party licenses

`app/src/main/jniLibs/arm64-v8a/libopenvpn.so` and `libovpnexec.so` come from the [OpenVPN for Android (ics-openvpn)](https://github.com/schwabe/ics-openvpn) 0.7.69 APK distributed by F-Droid. Both are builds of [OpenVPN](https://github.com/OpenVPN/openvpn) licensed under the GNU GPL v2. Their full source code is available in those repositories.

VPN Connect is not affiliated with OpenVPN Inc. or the ics-openvpn project.

---

Made by [fauzi-is-a.dev](https://fauzi-is-a.dev)
