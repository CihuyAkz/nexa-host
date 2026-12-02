#!/usr/bin/env sh
set -eu
GRADLE_VERSION="9.5.0"
EXPECTED_SHA256="553c78f50dafcd54d65b9a444649057857469edf836431389695608536d6b746"
if command -v gradle >/dev/null 2>&1; then
  SYSTEM_GRADLE_VERSION="$(gradle --version 2>/dev/null | sed -n 's/^Gradle \([0-9][^ ]*\).*/\1/p' | head -n 1)"
  if [ "$SYSTEM_GRADLE_VERSION" = "$GRADLE_VERSION" ]; then
    exec gradle "$@"
  fi
fi
GRADLE_HOME_BASE="${GRADLE_USER_HOME:-$HOME/.gradle}/nexahost-bootstrap"
GRADLE_HOME="$GRADLE_HOME_BASE/gradle-$GRADLE_VERSION"
if [ ! -x "$GRADLE_HOME/bin/gradle" ]; then
  mkdir -p "$GRADLE_HOME_BASE"
  ZIP_PATH="$GRADLE_HOME_BASE/gradle-$GRADLE_VERSION-bin.zip"
  if ! command -v curl >/dev/null 2>&1; then
    echo "Gradle $GRADLE_VERSION is not installed and curl is unavailable. Install Gradle $GRADLE_VERSION or use Android Studio." >&2
    exit 1
  fi
  if ! command -v unzip >/dev/null 2>&1; then
    echo "unzip is required to unpack Gradle." >&2
    exit 1
  fi
  curl -fL "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip" -o "$ZIP_PATH"
  if command -v sha256sum >/dev/null 2>&1; then
    printf '%s  %s\n' "$EXPECTED_SHA256" "$ZIP_PATH" | sha256sum -c -
  elif command -v shasum >/dev/null 2>&1; then
    ACTUAL_SHA256="$(shasum -a 256 "$ZIP_PATH" | awk '{print $1}')"
    [ "$ACTUAL_SHA256" = "$EXPECTED_SHA256" ] || { echo "Gradle distribution SHA-256 verification failed." >&2; rm -f "$ZIP_PATH"; exit 1; }
  else
    echo "sha256sum or shasum is required to verify the Gradle distribution." >&2
    exit 1
  fi
  unzip -q -o "$ZIP_PATH" -d "$GRADLE_HOME_BASE"
fi
exec "$GRADLE_HOME/bin/gradle" "$@"
