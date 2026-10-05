#!/usr/bin/env bash
set -euo pipefail

ANDROID_SDK_ROOT="${ANDROID_HOME:-/home/codespace/android-sdk}"

if [ ! -d "${ANDROID_SDK_ROOT}/cmdline-tools/latest" ]; then
    echo "Installing Android SDK Command-line Tools..."
    mkdir -p "${ANDROID_SDK_ROOT}/cmdline-tools"
    TMP_ZIP="/tmp/cmdline-tools.zip"
    curl -sSLo "${TMP_ZIP}" "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"
    unzip -q "${TMP_ZIP}" -d /tmp
    rm -rf "${ANDROID_SDK_ROOT}/cmdline-tools/latest"
    mv /tmp/cmdline-tools "${ANDROID_SDK_ROOT}/cmdline-tools/latest"
    rm -f "${TMP_ZIP}"
fi

export PATH="${ANDROID_SDK_ROOT}/cmdline-tools/latest/bin:${ANDROID_SDK_ROOT}/platform-tools:${PATH}"

echo "Accepting Android SDK licenses..."
yes | sdkmanager --licenses > /dev/null || true

echo "Installing Android platform and build tools..."
sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0"

if [ ! -f "local.properties" ]; then
    echo "sdk.dir=${ANDROID_SDK_ROOT}" > local.properties
fi

echo "DevContainer setup completed successfully."
