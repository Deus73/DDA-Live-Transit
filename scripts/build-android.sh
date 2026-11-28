#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
export JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk-amd64}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
cd "$ROOT/android"
./gradlew assembleDebug test lint
mkdir -p "$ROOT/releases"
cp app/build/outputs/apk/debug/app-debug.apk "$ROOT/releases/DDA-Live-Transit-v1.0.0-debug.apk"
cd "$ROOT/releases"
sha256sum DDA-Live-Transit-v1.0.0-debug.apk > DDA-Live-Transit-v1.0.0-debug.apk.sha256
echo "APK: $ROOT/releases/DDA-Live-Transit-v1.0.0-debug.apk"
