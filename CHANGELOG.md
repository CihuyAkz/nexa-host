# Changelog

## 0.1.0 — 2026-12-02 (CI build diagnostics)

The first GitHub Actions CI run exposed compile-time issues across all four ABI jobs. The run failed before producing APK artifacts.

- Updated `compileSdk` and CI/Release SDK installation from API 36 to API 37 to satisfy the Compose 1.12.1 AAR metadata requirement. Build Tools remain at 36.0.0 for AGP 9.3.1.
- Changed child-process PID lookup to reflection so Kotlin compilation does not require a direct `Process.pid()` reference from the Android compile stubs; the PID remains optional when that method is unavailable at runtime.
- Updated README, build workflow documentation, and audit handoff to reflect the API 37 compile toolchain while keeping `targetSdk` at 28.
- A successful Gradle build is still pending; rerun GitHub Actions to validate these fixes.

## 0.1.0 — 2026-12-02 (automated signing and CI workflows)

Source-only workflow/configuration update; Android compilation and device installation remain unverified.

- Added independent GitHub Actions ABI jobs for Debug and Release APKs.
- Added automatic first-run Release keystore generation using the `REPO_TOKEN` repository secret, then persisted the stable signing material as GitHub Actions secrets.
- Added a stable signing-key restore path so subsequent Release builds keep the same certificate and can update the same app installation when `applicationId` and `versionCode` requirements are met.
- Replaced the README with the current NexaHost feature, setup, testing-status, and workflow documentation.

## 0.1.0 — 2026-12-01 (Android 10 to 16 compatibility)

Source-only; not compiled or run.

- targetSdk lowered from 36 to 28 so the platform's exec restriction for apps targeting API 29+ does not block launching the Java runtime from private storage. Consequence: not eligible for Play Store distribution; `ExpiredTargetSdkVersion` lint is disabled. minSdk stays 26.
- Foreground service now passes the `specialUse` type explicitly on Android 14+, and holds a partial wake lock while a local server runs.
- Added WAKE_LOCK and REQUEST_IGNORE_BATTERY_OPTIMIZATIONS permissions.
- Settings > Android compatibility: device report (Android version, CPU, runtime execution test, battery exemption), battery optimization shortcut, and a help dialog for Android 12+ child process killing.

## 0.1.0 — 2026-12-01 (host devices and app icon)

Source-only; not compiled or run.

- Added Host Devices: each server now has a host device. "This device (Local)" is the built-in default and uses the existing local engine. Remote host devices connect over SSH (JSch, `com.github.mwiede:jsch:0.2.20`) to a PC, Linux server, VPS, Raspberry Pi, or another Android with an SSH server.
- Remote flow: trust the host key (fingerprint shown to the user, stored per host, connection refused if it changes), upload the server JAR from this device, start Java detached on the host with a stdin FIFO, stream the console log over SSH, send commands, stop gracefully. The process keeps running if the app closes; Start reconnects to it.
- Host credentials (password, private key, passphrase) are encrypted with an Android Keystore AES-GCM key (`SecretStore`).
- Host device is selectable when creating a server and in server Details; management is under Dashboard > Settings > Host Devices.
- App icon replaced with the supplied image (adaptive icon, `res/mipmap-*`), referenced from the manifest.

## 0.1.0 — 2026-12-01 (audit follow-up)

Source-only fixes from a static code audit. Nothing here was compiled or run on a device.

- Console auto-scroll no longer stops once the 350-line buffer is full (`ServerProcessSnapshot.totalLines` drives the scroll effect).
- `server.properties` handling moved to `ServerPropertiesWriter`: `server-port` and `max-players` still follow the profile, while `motd`, `online-mode` and `enable-rcon` are only set when absent, so edits made in the File Manager are no longer overwritten at every start or install.
- Console log file is now written through one writer per process run instead of reopening it per line, and is rotated to `nexahost-console.log.1` at start when larger than 5 MB.
- Process exit handling checks that the exiting process is still the registered one, so a quick restart is not marked STOPPED/FAILED by the old process.
- `Process.pid()` is only called on API 33+.
- Server start now runs on a worker thread inside `ServerHostService` instead of the service main thread.
- File Manager: directory delete no longer follows symlinks, text saves are atomic, console copy uses the framework clipboard API.
- Java runtime import marks every file in `bin/` and `jspawnhelper` executable and removes a half-installed runtime on late failure.
- UI: status-bar and keyboard insets are applied to screens (needed with targetSdk 36 edge-to-edge); `LinearProgressIndicator` uses the lambda `progress` overload.

## 0.1.0 — 2026-12-01

The application version is intentionally held at 0.1.0. This build consolidates the existing prototype work under that version label and adds the following source features:

- Added a built-in server File Manager for browsing directories, uploading files, reading and editing supported text files, exporting files, creating folders/files, renaming, and deleting items.
- Restricted File Manager write operations while the target server is running and added canonical-path containment checks.
- Added a dedicated server Console dialog with live process output, command input, auto-scroll, error/warning emphasis, copy, full-log export, display clearing, and stop control.
- Added timestamps to newly received server process output and a process-engine method to clear the in-memory console display without erasing the persisted log file.
- Kept the app version at 0.1.0 (`versionCode = 1`, `versionName = "0.1.0"`) in the Gradle configuration, visible app labels, and downloader User-Agent.
- Updated the project README, audit handoff, and next-session prompt with the current implementation status and remaining limitations.

This changelog does not mean the app has been compiled into an APK or tested on a physical Android device. See `PROJECT_AUDIT_HANDOFF.md` for validation status.
