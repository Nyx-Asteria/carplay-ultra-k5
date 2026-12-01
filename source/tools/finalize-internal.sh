#!/usr/bin/env bash
# Owner-local fallback; uses existing authenticated gh, not private mod keys.
set -euo pipefail
run=${1:?workflow run ID}
output=${2:?new output directory}
root="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$root"
sha=$(git rev-parse HEAD)
repo=Nyx-Asteria/carplay-ultra-k5
test ! -e "$output"
actual=$(gh run view "$run" --repo "$repo" --json headSha --jq .headSha)
test "$actual" = "$sha" || { echo "Run SHA does not match checkout" >&2; exit 1; }
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
gh run download "$run" --repo "$repo" --name "ncpu-SIGNED-INTERNAL-$sha" --dir "$work/ncpu"
gh run download "$run" --repo "$repo" --name "ncpu-bundle-sdk-$sha" --dir "$work/sdk"
python3 source/tools/download-companions.py "$work/companions"
python3 source/tools/assemble-bundles.py --inputs "$work/companions" --ncpu "$work/ncpu" --sdk "$work/sdk" --output "$output"
(cd "$output" && sha256sum --strict -c SHA256SUMS)
