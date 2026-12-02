# NexaHost Android build workflows

## Pipeline layout

| Workflow | Trigger | Jobs | Output |
|---|---|---|---|
| Android CI | Push, pull request, manual dispatch | Four independent Debug jobs | Four Debug APK artifacts and SHA-256 files |
| Android Release | `v*` tag, manual dispatch | One keystore preparation job, then four independent signed Release jobs | Four signed Release APK artifacts and SHA-256 files |
| GitHub Release publishing | A successful tag-triggered Release workflow | One publish job after all four ABI builds succeed | APKs and SHA-256 files attached to the GitHub Release |

Each ABI is a separate matrix job on an isolated hosted runner. `fail-fast: false` allows the remaining architecture builds to finish if one job fails. `max-parallel: 4` allows the four builds to run concurrently. The CI workflow cancels older runs for the same ref, so commits pushed in quick succession do not create a long queue of obsolete builds.

## Build toolchain

- JDK: 17
- Android Gradle Plugin: 9.3.1
- Compile SDK: Android API 37
- SDK Build Tools: 36.0.0 (AGP 9.3.1 default)
- Gradle: 9.5.0

The CI and Release jobs install `platforms;android-37` and `build-tools;36.0.0`. The app's `targetSdk` remains 28; changing `compileSdk` does not opt the app into newer runtime behavior.

## Supported ABI targets

| Display name | Gradle `targetAbi` value |
|---|---|
| Android ARM 64-bit | `arm64-v8a` |
| Android ARM 32-bit | `armeabi-v7a` |
| Android x86 64-bit | `x86_64` |
| Android x86 32-bit | `x86` |

The ABI split is enabled only when `-PtargetAbi` is supplied. This preserves the existing universal APK behavior for normal local builds.

## Automatic release signing

The first Release workflow run creates a PKCS12 signing keystore with `keytool`, then saves these repository Actions secrets using the `REPO_TOKEN` secret:

| Secret | Purpose |
|---|---|
| `REPO_TOKEN` | GitHub token used to store the generated signing secrets; its SHA-256 hash supplies the first-run keystore password |
| `ANDROID_KEYSTORE_BASE64` | Persistent PKCS12 keystore encoded as Base64 |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROID_KEY_ALIAS` | Alias of the signing key |
| `ANDROID_KEY_PASSWORD` | Private-key password |

Only `REPO_TOKEN` needs to be added manually before the first Release run. A fine-grained token needs **Secrets: write** permission for this repository. A classic personal access token needs the `repo` scope. The token owner needs adequate repository access. The workflow does not write the token to the repository or pass it to Gradle.

For the first run, the generated keystore is transferred to the four ABI jobs as a one-day artifact. The password is derived from the SHA-256 hash of `REPO_TOKEN` for that initial run, while the password and signing identity are saved as Actions secrets for later runs. Subsequent Release workflow runs restore the saved keystore and use the saved credentials. Each ABI job signs with the same certificate.

Do not delete or replace the generated signing secrets after distributing Release APKs. Replacing the signing key changes the certificate and prevents Android from accepting later APKs as updates to installations signed with the old key. The temporary keystore artifact contains the encrypted keystore file but not its signing password.

## Same-version app updates

The application keeps `applicationId = "com.nexahost.app"`, `versionCode = 1`, and `versionName = "0.1.0"`. A Release APK can update an installed Release APK without changing the version fields, provided the application ID and signing certificate remain the same and the new `versionCode` is not lower than the installed one. Keep the old app installed and choose the Android install/update action to preserve app data.

Use Release APKs to update previous Release APKs. Debug APKs use the Android debug certificate and are not compatible update packages for Release APKs.

## Local commands

Universal Debug APK:

```bash
./gradlew :app:assembleDebug
```

Single-ABI Debug APK:

```bash
./gradlew :app:assembleDebug -PtargetAbi=arm64-v8a
```

Single-ABI Release APK with the signing environment configured:

```bash
./gradlew :app:assembleRelease -PtargetAbi=arm64-v8a
```

## Current packaging boundary

The current project is Kotlin/Compose-only and does not declare native NDK targets or contain `.so` libraries. Each ABI job therefore creates a separate APK artifact for distribution and CI isolation, but the Kotlin application code is the same in each APK. These workflows do not build, download, or package the Android-compatible Java runtime used to launch hosted game servers.
