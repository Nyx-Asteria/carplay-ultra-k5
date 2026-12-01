#!/usr/bin/env bash
# Verify an actual matched HMG-API key pair without exporting key material.
# Usage: verify-signer.sh SDK KEY EXPECTED_UUID
set -euo pipefail
umask 077
sdk=${1:?SDK required}
key=${2:?key required}
expected=${3:?expected UUID required}
test "$(cat "$sdk/BUILD")" = "03e6f251f9abb61b140ee46b4a29876ebd1de541"
test "$(cat "$sdk/VERSION")" = "1.1.0"
test -s "$key" && test -s "$key.pub"
signing(){ java -cp "$sdk/lib/hmgapi-engine.jar" hmgapi.engine.Signing "$@"; }
actual=$(signing uuid "$key.pub")
if [ "$actual" != "$expected" ]; then
    printf 'Signer UUID mismatch: expected %s, actual %s\n' "$expected" "$actual" >&2
    exit 1
fi
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
printf '{"id":"ncpu-signer-preflight","version":"1.0.0"}\n' > "$work/mod.json"
printf 'Signing pair challenge, not an installable candidate.\n' > "$work/challenge.txt"
signing sign "$work" "$key" >/dev/null
signing verify "$work" "$expected"
printf 'Matched signing key pair verified: %s\n' "$actual"
