#!/usr/bin/env bash
set -euo pipefail
echo "== DDA Live Transit Linux setup =="
if command -v apt-get >/dev/null; then
  SUDO=""
  if command -v sudo >/dev/null; then SUDO="sudo"; fi
  $SUDO apt-get update
  $SUDO apt-get install -y openjdk-21-jdk git curl unzip nodejs npm
fi
echo "Check Java:"; java -version || true
echo "Check Node:"; node -v || true
echo "ANDROID_HOME=${ANDROID_HOME:-$HOME/Android/Sdk}"
echo "Install Android cmdline-tools/SDK manually if missing: https://developer.android.com/studio#command-tools"
