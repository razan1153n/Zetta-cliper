#!/usr/bin/env bash
set -euo pipefail

gradle assembleDebug
mkdir -p src
cp app/build/outputs/apk/debug/app-debug.apk src/Zetta-Clipper-debug.apk
echo "APK created at: src/Zetta-Clipper-debug.apk"
