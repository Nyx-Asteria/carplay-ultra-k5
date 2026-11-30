#!/usr/bin/env bash
# Host-only historical research fixtures; not part of NCPU runtime.
set -euo pipefail
root="$(cd "$(dirname "$0")" && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
javac --release 8 -d "$work" "$root"/src/*.java "$root"/tests/*.java
for test in ThemeArchiveCaptureTest ThemeTransferSessionTest ThemeOpackTest ThemeCaptureMetadataTest ThemeQuarantinePairTest ThemeQuarantineBudgetTest; do
  java -cp "$work" "hmgapi.mods.wireless.$test"
done
