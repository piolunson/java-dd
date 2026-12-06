#!/usr/bin/env bash
# Fetches the pinned upstream Java Deobfuscator source and applies the Android port patch.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENGINE="$ROOT/engine"
REF="2ed16f81a1c3e88118997e70c33f501aaf34bbfb"

if [ -d "$ENGINE/src/main/java" ]; then
  exit 0
fi

echo "  fetching engine source @ $REF"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

curl -fsSL -o "$TMP/engine.tar.gz" \
  "https://codeload.github.com/gmh5225/Java-decompiler-deobfuscator/tar.gz/$REF"
tar xzf "$TMP/engine.tar.gz" -C "$TMP"

rm -rf "$ENGINE"
mkdir -p "$ENGINE"
cp -r "$TMP"/*/src "$ENGINE/src"
cp "$TMP"/*/pom.xml "$ENGINE/pom.xml"
cp "$TMP"/*/LICENSE "$ENGINE/LICENSE"

patch -p1 -d "$ENGINE" < "$ROOT/patches/android-port.patch"
