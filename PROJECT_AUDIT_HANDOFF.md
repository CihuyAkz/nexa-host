# NexaHost — Project Audit & Handoff

Last updated: 2026-12-01  
Application version: **0.1.0**  
Android application ID: `com.nexahost.app`  
Primary project folder: `NexaHostAndroid/`

## 1. Version policy

The user explicitly requested that the app remain on **v0.1.0**. Keep these values consistent unless the user explicitly asks to change them:

- `versionCode = 1`
- `versionName = "0.1.0"`
- About/version labels show `0.1.0`.
- The downloader User-Agent identifies as `NexaHost/0.1.0`.

The source contains more functionality than a first-week prototype, but do not bump the user-facing version. The user wants the app version to remain 0.1.0 while the source continues to receive features. Treat v0.1.0 as the active app version, not as a claim that the code contains only the initial prototype.

## 2. Product definition and non-negotiable UI direction

NexaHost is a native Android app for managing and hosting Java/Minecraft Java server processes directly on the user's Android device. It is written in Kotlin with Jetpack Compose, not a web hosting panel.

Creator credit supplied by the user:

- `Made By @CihuyAkzYT`
- https://youtube.com/@cihuyakzyt?si=QSb58O9ZliFwGas9

Visual and navigation requirements:

- Black surfaces with blue/cyan accents and a blue gradient theme.
- Bottom navigation destinations: Home, Dashboard, About.
- **Liquid Glass-inspired visual treatment only on the bottom navigation.** The rest of the buttons, forms, cards, and dialogs stay minimalist Material controls.
- Home title is exactly `Nexa : Local Hosting` and Home contains only the user's pinned server list.
- Dashboard creates and manages servers.
- About shows the creator credit and supplied YouTube channel.

Reference: https://github.com/ybouane/liquidglass. That repository is a web/WebGL implementation. NexaHost adapts the visual idea natively in Compose for bottom navigation only; it does not embed the web package.

## 3. Current source map

```text
NexaHostAndroid/
  app/src/main/AndroidManifest.xml
  app/src/main/java/com/nexahost/app/
    MainActivity.kt
    data/
      ServerConfig.kt
      ServerRepository.kt
    runtime/
      JavaRuntimeManager.kt
      ServerArtifactManager.kt
      ServerProcessEngine.kt
    service/
      ServerHostService.kt
    storage/
      WorkspaceManager.kt
    ui/
      NexaHostApp.kt
      ServerToolsDialogs.kt
  README.md
  PROJECT_AUDIT_HANDOFF.md
  NEXT_SESSION_PROMPT.txt
  CHANGELOG.md
  LIQUIDGLASS-REFERENCE.md
```

The archive `NexaHostAndroid_v0.1.0.zip` is the intended handoff artifact for this iteration. Verify the ZIP and source tree before editing; do not use old backups as the development base.

## 4. Implemented source features

### 4.1 Setup and storage

`storage/WorkspaceManager.kt` uses Android Storage Access Framework through `DocumentFile` to initialize a user-selected `.NexaHost/` workspace. It creates folders including:

- `core/runtime`, `core/libraries`, `core/tools`
- `servers`, `downloads`, `cache`, `profiles`, `backups`, `settings`
- Per-server visible workspace folders such as `config`, `plugins`, `mods`, `logs`, `backups`, and `world`

Important storage distinction: the selected SAF tree is currently a visible workspace structure and receives server icons, but it is **not** a full live mirror of the server's data. The actual server process working directory is app-private:

`filesDir/server-data/<server-id>/`

The File Manager added in this iteration intentionally manages that app-private directory because that is the directory used by `ProcessBuilder`.

### 4.2 Java runtime

`runtime/JavaRuntimeManager.kt`:

- Imports a user-selected ZIP into app-private `filesDir/runtimes`.
- Rejects path traversal archive entries and applies entry-count/unpacked-size limits.
- Searches for `bin/java`, makes it executable, and runs `java -version`.
- Stores runtime metadata.

This is only an initial execution check. The runtime must be built for Android and the device ABI. A standard desktop Linux JDK is generally not suitable. Successful `java -version` does not guarantee that Minecraft or every native library/loader will run.

### 4.3 Server profiles and persistence

`data/ServerConfig.kt` and `data/ServerRepository.kt` store profile data in SharedPreferences JSON:

- Server ID/name, Minecraft version, loader and loader version.
- Resource profile, Xms/Xmx, CPU processor-count hint.
- Port, max players, icon path, JAR path.
- EULA and pin state.
- Artifact source/version, required Java major, SHA-1/SHA-256 metadata.

The repository is suitable only as a prototype persistence layer. Formal schema migration and Room/SQLite storage are future work.

Server profile UI includes Paper as the default loader, server icon conversion to PNG 64 x 64, and Eco/Balanced/Performance/Custom resource profiles.

### 4.4 Artifact download and loader coverage

`runtime/ServerArtifactManager.kt` has source-level automatic resolution/download for:

| Loader | Current source behavior |
|---|---|
| Vanilla | Mojang version manifest and dedicated server JAR URL |
| Paper | PaperMC downloads API, stable builds |
| Folia | PaperMC downloads API, stable builds |
| Purpur | Official Purpur API latest build |
| Fabric | Fabric Meta version resolution and server bootstrap JAR |
| Spigot | Manual prebuilt runnable JAR import; BuildTools is not integrated |
| Forge | Installer-generated classpath/libraries/launch arguments not integrated |
| NeoForge | Installer-generated classpath/libraries/launch arguments not integrated |
| Quilt | Installer-generated launcher profile not integrated |

Downloader protections in source include HTTPS URL checks, provider User-Agent, request timeouts, 1.5 GB artifact ceiling, JAR/ZIP validation, available SHA-1/SHA-256 checks, `.server.jar.part` staging, rollback of prior JAR on replacement failure, and install metadata. Provider endpoints still need device/integration testing.

### 4.5 Process hosting and built-in service

`runtime/ServerProcessEngine.kt` and `service/ServerHostService.kt`:

- Launch through `ProcessBuilder`; no shell command concatenation.
- Launch command uses the selected Java executable, Xms/Xmx, JVM temp directory, a processor-count hint where supported, and `java -jar server.jar nogui`.
- Uses the app-private server directory as process working directory.
- Merges stderr into stdout, reads process output, appends to `logs/nexahost-console.log`, and exposes a rolling 350-line state buffer.
- Accepts one-line commands through process stdin.
- Attempts graceful `stop`, waits 18 seconds, then calls `destroy()`, waits another 5 seconds, and calls `destroyForcibly()` if necessary.
- Enforces the stored EULA acceptance at the process-engine boundary.
- Checks server ID, Java runtime version where known, heap range, current RAM headroom, port/player ranges, and local port availability.
- Defaults to one active server. A second needs explicit UI confirmation and an engine-level allow flag.
- Runs from a foreground service with an ongoing notification.

Newly received process output lines are prefixed with a local `HH:mm:ss` timestamp. The process engine's clear operation clears only the in-memory view and does not erase the persistent log file.

Resource-setting caveats:

- Xms/Xmx configure Java heap targets, not total JVM/native process RAM.
- `-XX:ActiveProcessorCount` is a JVM-visible processor hint, not a guaranteed hard CPU quota or percentage cap.
- Multi-server confirmation does not bypass Android thermal, memory, or OEM battery restrictions.

### 4.6 Built-in File Manager — added in this iteration

`ui/ServerToolsDialogs.kt` contains `ServerFileManagerDialog`. It is opened from Server Details and manages:

`filesDir/server-data/<server-id>/`

Implemented source operations:

- Browse server folders and return to parent/root.
- Upload/copy a file from Android's OpenDocument picker into the current folder.
- Upload limit is 1.5 GB; content is streamed with a size check.
- Read and edit supported text formats: `txt`, `properties`, `yml`, `yaml`, `json`, `conf`, `cfg`, `log`, `md`, `toml`, `xml`, `sh`, `list`, and `csv`.
- Text editor limit is 1 MB.
- Export files using Android's CreateDocument picker.
- Create empty files and folders.
- Rename files and folders.
- Delete files and directories recursively after confirmation.
- Canonical-path containment checks prevent navigation or file operations outside the server root.
- File changes (upload/create/edit/rename/delete) are disabled while the target server is running. Reading and export remain available.

Known File Manager limitations:

- It manages app-private server files, not the SAF `.NexaHost` tree.
- It does not provide binary image/audio preview, archive extraction, multi-select, move/copy between internal folders, search, or live workspace synchronization.
- The 1 MB text editor cap is intentional for this first iteration.
- Directory delete is recursive and destructive; UI confirmation is present, but device-side behavior still needs testing.

### 4.7 Dedicated server Console — expanded in this iteration

`ui/ServerToolsDialogs.kt` contains `ServerConsoleDialog`, opened from Server Details. It connects to `ServerProcessEngine.states` in the parent Compose UI and exposes:

- Live output with automatic scroll to latest line.
- One-line server command input and send action while the process is running.
- Timestamped new process output.
- Error/failure and warning visual emphasis.
- Copy the visible console buffer to clipboard.
- Save/export the full persistent console log via Android's CreateDocument picker.
- Clear the in-memory display only; the persisted log remains intact.
- Stop-server action.

The visible StateFlow buffer is capped at 350 lines. The full log is appended to `server-data/<server-id>/logs/nexahost-console.log`. Console command input is only available while the target process is running. This is source-level integration, not yet a device-tested feature.

## 5. Main UI and interaction wiring

`ui/NexaHostApp.kt` owns app navigation, setup, server detail selection, and the server tool dialog routing.

- Server Details -> Open File Manager opens `ServerFileManagerDialog`.
- Server Details -> Open Full Console opens `ServerConsoleDialog`.
- Closing either returns to the selected server Details dialog.
- File Manager detects the server's active state and locks mutating actions while it runs.
- Console reads the process snapshot StateFlow, sends commands through `ServerProcessEngine.sendCommand`, stops via `ServerHostService.stop`, and clears visible logs through `ServerProcessEngine.clearLogs`.

The Liquid Glass modifier remains confined to bottom navigation. Keep ordinary Material controls for all new File Manager and Console actions.

## 6. Build configuration

| Item | Current value |
|---|---|
| Application ID | `com.nexahost.app` |
| versionCode / versionName | **`1` / `0.1.0`** |
| minSdk | 26 |
| compileSdk / targetSdk | 36 / 28 (targetSdk lowered on purpose so the app may exec the Java runtime from private storage on Android 10 and newer; not Play Store compatible) |
| JDK | 17 |
| AGP | 9.3.1 |
| Kotlin | 2.4.21; AGP built-in Kotlin + Compose compiler plugin |
| Compose BOM | 2026.09.00 |
| Gradle distribution | 9.5.0 with SHA-256 pinned in wrapper properties and bootstrap scripts |

AGP 9 built-in Kotlin support is active. Do not re-add `org.jetbrains.kotlin.android`.

Build command:

```bash
./gradlew :app:assembleDebug
```

Expected output after a successful build: `app/build/outputs/apk/debug/app-debug.apk`.

The project uses custom `gradlew` and `gradlew.bat` bootstrap scripts rather than a checked-in standard Wrapper JAR. They use an installed Gradle only when the version exactly matches 9.5.0; otherwise they download the pinned distribution and verify its SHA-256 before extraction.

## 7. Audit / verification status

The following status reflects this handoff preparation only. Do not upgrade a static check into a successful build or runtime test.

| Check | Status | Notes |
|---|---|---|
| Latest source archive extracted | Passed | The latest complete source archive before the version reset was used as the source base. |
| Final project archive integrity | Passed | `unzip -t NexaHostAndroid_v0.1.0.zip` reported no compressed-data errors; SHA-256 is supplied beside the archive. |
| Source tree completeness | Passed | Expected Kotlin files, manifest, Gradle config and project documents present after extraction. |
| Version consistency | Static check | Gradle config and visible labels/User-Agent updated to 0.1.0; verify again before release. |
| File Manager source integration | Static inspection only | Dialog added and wired from server Details; no Android execution test. |
| Console UI integration | Static inspection only | Dedicated dialog wired to the process StateFlow and process-engine methods; no Android execution test. |
| File path containment logic | Static inspection only | Canonical root checks added; test symlink/corner cases on device. |
| Android manifest XML | Passed | Parsed successfully with Python XML parser after this iteration. |
| Gradle bootstrap shell syntax | Passed | `sh -n gradlew` completed successfully. |
| Kotlin parser scan | Partial static check | Standalone `kotlinc` reported no syntax diagnostics, but exits with unresolved Android/Compose references because their classpaths are unavailable. This is not an app compile. |
| Kotlin/Compose compile | Not run | Current environment has no Android SDK or Gradle distribution. A standalone parser scan cannot substitute for AGP/Compose compile. |
| APK build | Not run | No APK is claimed as built. |
| Android device test | Not run | No device test has been completed. |
| Minecraft server run | Not run | No claim that a real Minecraft server has successfully hosted on-device. |

### 7.1 Audit follow-up (static only)

Performed by reading all Kotlin sources, the manifest and Gradle files. No Android SDK, Gradle distribution, Kotlin compiler or network was available, so none of the fixes in the CHANGELOG "audit follow-up" entry have been compiled. Checks actually run: manifest XML parse, `sh -n gradlew`, a delimiter-balance scan of every `.kt` file. Treat the first real Gradle build as the first real compile of these edits too.

Still unreviewed in depth: most of `NexaHostApp.kt` (Setup, Home, Dashboard, CreateServer, About, Settings screens and the Liquid Glass modifier).

Unverified API assumptions to check at first compile: `LinearProgressIndicator(progress = { })` overload, `HorizontalDivider`, `Icons.Default.Terminal`/`PushPin`, and the new `SafeFiles` NIO usage.

### 7.2 Host Devices (static only)

Files: `data/HostTarget.kt`, `data/HostTargetRepository.kt`, `security/SecretStore.kt`, `runtime/SshClient.kt`, `runtime/RemoteServerEngine.kt`, `ui/HostDevicesScreen.kt`, plus wiring in `NexaHostApp.kt`, `ServerConfig.hostTargetId`, and `ServerProcessSnapshot.remote`.

Remote model: files in `<remote folder>/<server-id>/` on the host (`server.jar`, `console.log`, `in.fifo`, `server.pid`, `nexahost-start.sh`). Remote servers do not count toward the local multi-server warning and do not use the foreground service.

Unverified, check at first build and on a real SSH host: the JSch API calls (`HostKeyRepository` implementation, `addIdentity`, SFTP `put`/`get`), whether JSch works with Android's crypto providers for the key types and algorithms the host offers (RSA/ECDSA expected; ed25519 uncertain), and the pinned JSch version existing on Maven Central.

Known remote limits: exit code of the remote process is not available; crashes show as STOPPED with the console text; no remote RAM/port pre-checks; File Manager only shows the local staging copy; no SFTP browsing; connection loss shows DISCONNECTED and Start reattaches; remote `console.log` rotates only at start.

## 8. Known gaps and risks

0. **Exec-from-app-storage (mitigated, unverified).** targetSdk is now 28 to address the point below. Whether this actually works on each of Android 10 to 16 must be confirmed on devices with Settings > Android compatibility > Run compatibility check. If it fails: launch the runtime through the system linker, or ship the runtime inside the APK as native libraries. Original description: Runtimes are unpacked into `filesDir/runtimes` and launched with `ProcessBuilder`. On Android 10+ the platform generally refuses to exec files from an app's writable data directory for apps targeting API 29 or higher, and this app targets 36. `java -version` at import may fail with permission denied even for a correct arm64 runtime. This needs an early on-device test and a decision from the user: lower targetSdk (not Play-compatible, behavior differs by Android version), or ship the runtime as native libraries so it lives in the read-only native library directory. Neither has been changed.

1. **Full Android build is still unverified.** Run Gradle Sync and `:app:assembleDebug` in Android Studio with JDK 17 and Android SDK 36. Fix compile diagnostics from the actual AGP/Compose toolchain.
2. **File Manager device testing is outstanding.** Verify picker behavior, upload size rejection, text editing, export destinations, create/rename/delete, recursive directory deletion, path containment, and write locking while a server is running.
3. **Console device testing is outstanding.** Use a harmless dummy Java process first, then a Minecraft server. Verify merged stdout/stderr, timestamping, command delivery, auto-scroll, clear display, clipboard copy, full log export, and graceful stop.
4. **Workspace mirror is incomplete.** Live server files stay in private app storage. SAF folders are not synchronized with world/config/plugins/mods/JAR/logs.
5. **Runtime compatibility is not proven.** Only `java -version` is tested during import. A supported Android Java runtime package and each targeted Minecraft release need real-device tests.
6. **Loader launch model is incomplete.** The process engine uses `java -jar server.jar nogui`; Forge/NeoForge and some Quilt releases require installer-generated launch configurations.
7. **Process recovery is incomplete.** Process registry/state are in memory and the service uses `START_NOT_STICKY`. Automatic reattachment after app/service recreation is not implemented.
8. **Download durability is incomplete.** Downloads run in the app coroutine scope and are not WorkManager-backed or resumable.
9. **Networking is local-only.** Local port binding is checked, but public reachability, NAT traversal, router forwarding, firewall diagnosis, external address discovery, and remote-player connection tests are not implemented.
10. **Resource monitoring is incomplete.** No live per-process CPU/RAM graphs or thermal monitor. No hard CPU quota, disk quota, or bandwidth shaping.
11. **Operational tools remain incomplete.** Backup scheduling/restore, archive extraction, workspace synchronization, restart policy, startup scheduling, crash restart, and RCON are not implemented.
12. **Repository schema remains simple.** Server profile JSON uses SharedPreferences without formal schema migrations.
13. **Foreground-service policy needs review.** The manifest uses the `specialUse` foreground service type. Test on Android 14+ and review requirements for the intended distribution channel.

## 9. Recommended next development sequence

### Priority 1 — Build and static checks

1. Run `sh -n gradlew`.
2. Parse `app/src/main/AndroidManifest.xml`.
3. Open in Android Studio with JDK 17 and Android SDK 36.
4. Run Gradle Sync and `./gradlew :app:assembleDebug`.
5. Fix real compile errors before adding more features.

### Priority 2 — File Manager and Console tests

1. Test File Manager using a dummy server directory containing nested folders and a mix of text/binary files.
2. Test upload, 1.5 GB cap, reading, editing, export, create, rename, delete, and canonical-path containment.
3. Start a dummy process and confirm all modifying File Manager actions are disabled while it is running.
4. Test Console output, timestamps, command submission, warning/error emphasis, clear-display semantics, copy, full log export, and stop.
5. Repeat with a real supported Minecraft server only after the dummy process tests pass.

### Priority 3 — Android integration

1. Verify SAF persisted permission and workspace initialization.
2. Verify an Android-compatible Java runtime on arm64-v8a.
3. Test Vanilla and Paper first; then Folia, Purpur, and Fabric.
4. Test foreground service behavior and notification permission on Android 14+.
5. Test occupied port, low RAM, single-server restriction, multiple-server confirmation, and app backgrounding.

### Priority 4 — Next features

1. Decide and implement a safe workspace mirror or import/export model for live world/config/plugin/mod data.
2. Add backup creation, restore, and world export.
3. Add loader-specific installers/launch profiles for Spigot, Forge, NeoForge and Quilt.
4. Add persisted process state and safe recovery/reattachment.
5. Add durable/cancellable downloads.
6. Add tests for File Manager path safety, text editor size cap, and process state transitions.

## 10. Handoff rules

- Read this file, `README.md`, `CHANGELOG.md`, and `NEXT_SESSION_PROMPT.txt` first.
- Inspect actual source before editing. Do not assume an earlier planned feature is implemented.
- Preserve the app version at **0.1.0** unless the user explicitly requests a bump.
- Preserve Home pinned-only, Dashboard management, About creator details, and Liquid Glass only on bottom navigation.
- Keep app-private server files distinct from the SAF workspace until a real synchronization strategy exists.
- Do not claim successful build, APK, runtime compatibility, or Minecraft hosting without direct test evidence.
- User preference: provide complete source/script files when returning code; do not add comments to source code.
