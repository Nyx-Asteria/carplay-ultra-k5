#!/usr/bin/env bash
# Package only NCPU. The compiled hooks and exact native recipe must be from
# the same successful development workflow. No companion rebuild or publication.
set -euo pipefail
umask 077
sdk=${1:?SDK}; key=${2:?key}; uuid=${3:?UUID}; core=${4:?compiled core}; native=${5:?native artifact}; dest=${6:?output}
cd "$(dirname "$0")/../.."
root="$PWD"
test -d "$core" && test -s "$core/hooks.jar"
test ! -e "$dest" || { echo 'Refusing to overwrite output' >&2; exit 1; }
test -z "$(git status --porcelain --untracked-files=no)" || { echo 'Tracked source changed' >&2; exit 1; }
sha=$(git rev-parse HEAD)
test "$(grep '^source_commit=' "$native/BUILD-PROVENANCE.txt")" = "source_commit=$sha"
(cd "$native" && sha256sum --strict -c SHA256SUMS.txt)
bash source/tools/verify-signer.sh "$sdk" "$key" "$uuid"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
git archive "$sha" source/mod | tar -xf - -C "$work"
stage="$work/source/mod"
cp "$native/carplay-climate-m1.recipe" "$stage/recipes/carplay-climate-m1.recipe"
rm -f "$stage/build.sh"
export OUT="$work/out"
export HMGAPI_MOD_BUILD="$core"
sh "$sdk/bin/mkmodpkg.sh" "$stage" "$key"
version=$(python3 -c 'import json,sys,re; m=json.load(open(sys.argv[1])); assert m["id"]=="nyx-carplay-ultra"; v=m["version"]; assert re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+",v); print(v)' "$stage/mod.json")
zip="$OUT/packages/nyx-carplay-ultra-$version.zip"
test -s "$zip"
mkdir "$work/verify"
unzip -q "$zip" -d "$work/verify"
java -cp "$sdk/lib/hmgapi-engine.jar" hmgapi.engine.Signing verify "$work/verify" "$uuid"
cmp "$work/verify/recipes/carplay-climate-m1.recipe" "$native/carplay-climate-m1.recipe"
cmp "$work/verify/hooks.jar" "$core/hooks.jar"
mkdir -p "$dest"
cp "$zip" "$dest/"
cp "$native/BUILD-PROVENANCE.txt" "$dest/NATIVE-PROVENANCE.txt"
python3 - "$dest" "$sha" "$uuid" "$sdk" "$version" <<'PY'
import hashlib,json,sys,zipfile
from pathlib import Path
dest,sha,uuid,sdk,version=sys.argv[1:]
d=Path(dest); z=d/f"nyx-carplay-ultra-{version}.zip"
with zipfile.ZipFile(z) as f:
    manifest=json.loads(f.read("mod.json"))
    assert manifest["id"]=="nyx-carplay-ultra" and manifest["version"]==version
    recipe=hashlib.sha256(f.read("recipes/carplay-climate-m1.recipe")).hexdigest()
    hooks=hashlib.sha256(f.read("hooks.jar")).hexdigest()
info=dict(source_commit=sha,author_uuid=uuid,sdk_build=(Path(sdk)/"BUILD").read_text().strip(),
          archive_sha256=hashlib.sha256(z.read_bytes()).hexdigest(),recipe_sha256=recipe,hooks_sha256=hooks)
(d/"BUILD-PROVENANCE.json").write_text(json.dumps(info,indent=2)+"\n")
PY
(cd "$dest" && sha256sum *.zip *.json *.txt > SHA256SUMS && sha256sum --strict -c SHA256SUMS)
