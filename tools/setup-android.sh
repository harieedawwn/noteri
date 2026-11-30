#!/usr/bin/env bash
# Installs the Android SDK for Claude Code sessions (idempotent). Needs network access to dl.google.com.
# Usage: bash tools/setup-android.sh   then: export ANDROID_HOME=$HOME/android-sdk
set -euo pipefail
SDK="${ANDROID_HOME:-$HOME/android-sdk}"
if [ ! -x "$SDK/cmdline-tools/latest/bin/sdkmanager" ]; then
  mkdir -p "$SDK/cmdline-tools"
  tmp=$(mktemp -d)
  curl -fsSL -o "$tmp/tools.zip" "https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip"
  unzip -q "$tmp/tools.zip" -d "$tmp"
  mv "$tmp/cmdline-tools" "$SDK/cmdline-tools/latest"
fi
yes | "$SDK/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK" --licenses >/dev/null || true
"$SDK/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK" "platform-tools" "platforms;android-37.1" "build-tools;37.0.0" >/dev/null
echo "sdk.dir=$SDK" > local.properties
echo "Android SDK ready at $SDK (local.properties written)"
