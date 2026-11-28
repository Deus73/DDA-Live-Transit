#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APK="$ROOT/releases/DDA-Live-Transit-v1.0.0-debug.apk"
adb install -r "$APK"
