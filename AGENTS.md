# AGENTS.md - vpn-connect-apps

## Overview
Android app (Kotlin, Jetpack Compose, single `:app` module, package `id.fauzi.vpnconnect`) for the OpenVPN SCRV1 + TOTP setup that the `vpn-m1` CLI in `../vpn-connect` and the Mac app in `../vpn-connect-mac` drive.

- `Ovpn.kt`: pure logic (TOTP, SCRV1, config builder, management parsing, route math). Unit tested.
- `OvpnService.kt`: `VpnService` that execs `libovpnexec.so` (OpenVPN 2.7 from the ics-openvpn 0.7.69 F-Droid APK, GPLv2, arm64 only, in `app/src/main/jniLibs`) and drives it over a management unix socket in `cacheDir`. Credentials go over that socket, never an auth file.
- `ProfileStore.kt`: profile lives in app-private `files/vpn.properties` + `files/client.ovpn`, filled from the in-app Pengaturan screen.
- `Ui.kt`, `Settings.kt`, `LogScreen.kt`, `MainActivity.kt`: Compose UI, glass style, orange/yellow, light + dark + auto theme. `AppLog` (in `VpnState.kt`) is the in-memory session log.

## Commands
- Tests + release APK (what is installed on the phone): `./gradlew :app:testDebugUnitTest :app:assembleRelease`
- Install: `adb install -r app/build/outputs/apk/release/app-release.apk`
- Debug APK: `./gradlew :app:assembleDebug`
- Fill settings on the phone from the CLI folder (needs the debug build installed, because it uses `run-as`; values never printed): `scripts/push-profile.sh`
- OpenVPN log on device: `adb logcat -s VpnConnect`

## Notes
- Toolchain: AGP 9.4.0 (built-in Kotlin), Gradle 9.6.0, compileSdk 37, minSdk 31, JDK 17.
- `jniLibs.useLegacyPackaging = true` is required: `libovpnexec.so` is an executable and must be extracted to `nativeLibraryDir`.
- Never commit, log, or print secrets from `../vpn-connect/auto-connect-vpn.sh`, `client.ovpn`, or the on-device profile files. Nothing secret belongs in the APK.
- UI copy lives in `res/values/strings.xml` (English, also the fallback) and `res/values-in/strings.xml` (Indonesian); lint fails on a missing translation. Default language follows the phone; `AppLanguage.kt` handles the in-app choice (per-app locales via `LocaleManager` on Android 13+, prefs + `attachBaseContext` wrap on Android 12). The traffic chart mirrors the Mac app: one bar per second, download above the baseline, upload below, square-root scale.
- No symbol characters in the UI (arrows, middle dots, check marks, chevrons, bullets): draw them as icons (`ArrowIcon`, `DotIcon`, Canvas glyphs). Release notes shown in the update popup turn `->` arrows and `- ` bullets into icons too. No em dashes in UI text.
- Taking over from another VPN app is Android's own behavior: `VpnService.prepare()` + `establish()` revoke the previous VPN.
- The launcher icon is the colorful snail on a light plate (adaptive: `ic_launcher_bg` gradient + `ic_launcher_fg`), matching the Mac app icon; the owner wants it kept that way. vivo draws the app icon, not the notification small icon, in the status bar and shade, and its SystemUI caches that icon until the phone restarts.
- The foreground notification exists only while a session runs, so nothing shows in the status bar when disconnected.
- The `dist` build (`./gradlew :app:assembleDist`) is the minified release code signed with the dedicated key in `keystore/release.keystore` (credentials in `keystore.properties`, both gitignored). This is the single track now: it is both the shareable APK and what is installed on the owner's phone, so phone updates are `adb install -r app/build/outputs/apk/dist/app-dist.apk`.
- `distDebug` (`./gradlew :app:assembleDistDebug`) is a debuggable build signed with the same release key. It exists so `scripts/push-profile.sh` (run-as) can refill the profile after a signature-change reinstall; install the `dist` APK on top afterwards.
- The `release`/`debug` tracks are signed with the debug key and can no longer install over the phone's `dist` install (signature mismatch — do not try `install -r` with them; it will fail, it will not erase data).
- If `keystore/release.keystore` or `keystore.properties` is ever lost, all future updates must go through uninstall + reinstall on every device.
- Reconnect policy lives in `OvpnService`: a different underlying network (interface + IPv4) restarts the tunnel with SIGUSR1; with no network openvpn is parked in management hold until one returns; the watchdog switches the VPN off after 2 minutes without a first connection or 5 minutes without a reconnect, and posts a notification saying so. Hold releases are rate-limited so a dead link cannot spin.
- Traffic chart (`TrafficCard`/`drawTraffic` in `Ui.kt`, geometry in `ChartMath.kt`): bars are placed by sample time, not index, and the right edge shows `DELAY_NANOS` ago so bars slide out from under the card edge already at full height. The frame clock is read only in the draw phase. Two canvases draw the same content: a sharp one masked to the middle and a blurred one masked to the edges.
- GitHub: `FauziFerdiansyah/vpn-connect-android` (public; ruleset on `main`: PR + 1 review + CI, admin can bypass). Releases carry the `dist` APK: bump `versionCode`/`versionName`, `./gradlew :app:assembleDist`, then `gh release create vX.Y <apk> --title ... --notes ...`. Signing material stays out of git, so releases are built locally, not in CI.
- The `.ovpn` file is optional: without one `Ovpn.buildConfig` starts from `BARE_CLIENT`; an openvpn `Options error:` on stdout becomes the user-facing error.
- Community setup: GPL-3.0 (`LICENSE`), `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, `SECURITY.md`, issue/PR templates, `FUNDING.yml` (Saweria). CI (`.github/workflows/ci.yml`, job "Test, lint, build") runs unit tests, `lintDebug`, and `assembleDebug` on every push and PR; lint errors fail the build. Dependabot checks Gradle and Actions weekly with a 7-day cooldown.
- In-app updates (`Updater.kt`, `UpdateDialog.kt`): reads GitHub `releases/latest`, takes the `.apk` asset and its SHA-256 (asset `digest`, else the `SHA-256: \`...\`` line in the notes, so keep that line in every release), downloads to `cacheDir`, verifies, installs with `PackageInstaller` (status comes back to `UpdateReceiver`). Release notes shown in the popup: Indonesian part, then a `---` line, then English. Checks: fresh install/update, cold start if >1 h, else daily; toggle in Settings.
- Backup (`Backup.kt`, `BackupDialog.kt`): encrypted `.vpnc` export/import, the same format as `../vpn-connect-mac` and `../vpn-connect-win` (spec: `docs/vpnc-format.md` in those repos). PBKDF2 is hand-rolled over the UTF-8 bytes so every platform derives the same key. `app/src/test/resources/{reference,mac,windows,android}.vpnc` (passphrase `correct horse battery staple`, fake data) must keep opening; `android.vpnc` was also verified with the Mac `Backup.swift` and Windows `Backup.cs` code. Import replaces the whole setup, including theme and language.
- After an update (any route), `Updater.announceIfUpdated` compares the running version with `last_run_version` and shows `UpdatedDialog` once: "Update complete", version, and the release notes in the app language (saved before an in-app install, else fetched from the GitHub release tag), like the macOS and Windows apps.
