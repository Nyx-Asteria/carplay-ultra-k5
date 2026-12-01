#!/usr/bin/env python3
"""Assemble original independently signed mod archives. No signing or publication."""
import argparse
import hashlib
import json
import re
import shutil
import stat
import subprocess
import tempfile
import zipfile
from pathlib import Path, PurePosixPath

ROOT = Path(__file__).resolve().parents[2]
MAX_UNPACKED = 128 * 1024 * 1024

def require(ok, why):
    if not ok:
        raise ValueError(why)

def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()

def extract_mod(archive, target):
    # HMG-API ZIPs use root-level files. Never extract traversal, aliases,
    # duplicate names, symlinks or unbounded payloads before verifying.
    with zipfile.ZipFile(archive) as z:
        seen = set()
        total = 0
        for item in z.infolist():
            name = item.filename
            p = PurePosixPath(name)
            require(name and "\\" not in name and not p.is_absolute() and
                    not any(v in ("", ".", "..") for v in name.rstrip("/").split("/")) and
                    ":" not in name, "unsafe ZIP path")
            key = name.rstrip("/").casefold()
            require(key not in seen, "duplicate ZIP path")
            seen.add(key)
            mode = (item.external_attr >> 16) & 0xffff
            require(stat.S_IFMT(mode) in (0, stat.S_IFREG, stat.S_IFDIR), "special ZIP file")
            total += item.file_size
            require(total <= MAX_UNPACKED and len(seen) <= 4096, "ZIP exceeds limits")
            path = target.joinpath(*p.parts)
            if item.is_dir():
                path.mkdir(parents=True, exist_ok=True)
            else:
                path.parent.mkdir(parents=True, exist_ok=True)
                with z.open(item) as src, path.open("xb") as dst:
                    shutil.copyfileobj(src, dst)

def verify_archive(path, row, sdk, uuid, expected_hash):
    require(path.is_file() and digest(path) == expected_hash, "archive hash mismatch: " + row["slot"])
    with tempfile.TemporaryDirectory() as tmp:
        target = Path(tmp)
        extract_mod(path, target)
        subprocess.run(["java", "-cp", str(sdk/"lib/hmgapi-engine.jar"),
                        "hmgapi.engine.Signing", "verify", str(target), uuid], check=True)
        m = json.loads((target/"mod.json").read_text())
        require(all(m[k] == row[k] for k in ("id","version","name")), "manifest mismatch: " + row["slot"])
        return {k:digest(target/k) for k in ("recipes/carplay-climate-m1.recipe","hooks.jar") if (target/k).is_file()}

def write_bundle(dest, selected, sources, manifest, guide):
    subset = [manifest[k] for k in selected]
    with tempfile.TemporaryDirectory() as tmp:
        base = Path(tmp)
        for k in selected:
            shutil.copyfile(sources[k], base/manifest[k]["artifact"])
        (base/"COMPATIBILITY.json").write_text(json.dumps({"schema":1,"packages":subset},indent=2)+"\n")
        shutil.copyfile(guide, base/"INSTALLATION.md")
        shutil.copyfile(ROOT/"CHANGELOG.md",base/"CHANGELOG.md")
        shutil.copyfile(ROOT/"docs/vehicle-acceptance-1.0.md",base/"TESTING.md")
        files = sorted(base.iterdir())
        (base/"SHA256SUMS").write_text("".join(digest(f)+"  "+f.name+"\n" for f in files))
        with zipfile.ZipFile(dest, "x", zipfile.ZIP_DEFLATED) as z:
            for f in sorted(base.iterdir()):
                z.write(f,f.name)
        with zipfile.ZipFile(dest) as z:
            require(z.testzip() is None, "bundle ZIP CRC failed")
            require(set(z.namelist()) == {f.name for f in base.iterdir()}, "bundle member mismatch")
            for f in base.iterdir():
                require(hashlib.sha256(z.read(f.name)).hexdigest() == digest(f), "bundle readback mismatch")

def assemble(lock, inputs, ncpu_dir, sdk, dest, source_commit, guide):
    uuid = lock["expected_author_uuid"]
    require((sdk/"BUILD").read_text().strip()==lock["sdk_final"], "SDK pin mismatch")
    require((sdk/"VERSION").read_text().strip()=="1.1.0", "SDK version mismatch")
    require(not dest.exists(), "output exists; refusing overwrite")
    require(re.fullmatch("[0-9a-f]{40}", source_commit), "invalid NCPU source commit")
    proof = json.loads((ncpu_dir/"BUILD-PROVENANCE.json").read_text())
    require(proof["source_commit"]==source_commit and proof["author_uuid"]==uuid and
            proof["sdk_build"]==lock["sdk_final"], "NCPU build provenance mismatch")
    ncpu=dict(lock["ncpu"], slot="ncpu", name="Nyx CarPlay Ultra",commit=source_commit,
              signed_archive_sha256=proof["archive_sha256"],alternative=False)
    rows=[ncpu]+lock["companions"]
    require(len(rows)==8 and len({r["slot"] for r in rows})==8 and
            len({r["artifact"] for r in rows})==8, "invalid bundle slots")
    require({r["slot"] for r in rows if r["alternative"]}=={"nwp-spp-log"}, "invalid variant policy")
    require(len({r["id"] for r in rows if not r["alternative"]})==7, "stable ID collision")
    sources={}; manifest={}
    for row in rows:
        k=row["slot"]
        filename=row["artifact"]
        require(Path(filename).name==filename and filename.endswith(".zip"), "invalid output filename")
        source=ncpu_dir/filename if k=="ncpu" else inputs/k/row["signed_archive_filename"]
        hashes=verify_archive(source,row,sdk,uuid,row["signed_archive_sha256"])
        if k=="ncpu":
            require(hashes.get("recipes/carplay-climate-m1.recipe")==proof["recipe_sha256"] and
                    hashes.get("hooks.jar")==proof["hooks_sha256"], "NCPU payload provenance mismatch")
        sources[k]=source
        manifest[k]=dict(row,author_uuid=uuid)
    stable=[r["slot"] for r in rows if not r["alternative"]]
    require("nwp-stable" in stable and "ncpu" in stable, "required packages missing")
    # Build beside final directory; no partial output if any check fails.
    dest.parent.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory(dir=dest.parent) as tmp:
        stage=Path(tmp)/"release";stage.mkdir()
        individual=stage/"individual";individual.mkdir()
        for k in stable:
            shutil.copyfile(sources[k],individual/manifest[k]["artifact"])
        experimental=stage/"internal-experimental";experimental.mkdir()
        shutil.copyfile(sources["nwp-spp-log"],experimental/manifest["nwp-spp-log"]["artifact"])
        write_bundle(stage/"Nyx-Complete-Bundle.zip",stable,sources,manifest,guide)
        write_bundle(stage/("NCPU-Required-Bundle-"+ncpu["version"]+".zip"),
                     ["ncpu","nwp-stable"],sources,manifest,guide)
        (stage/"COMPATIBILITY.json").write_text(json.dumps({"schema":1,"packages":list(manifest.values())},indent=2)+"\n")
        shutil.copyfile(guide,stage/"INSTALLATION.md")
        shutil.copyfile(ROOT/"CHANGELOG.md",stage/"CHANGELOG.md")
        shutil.copyfile(ROOT/"docs/vehicle-acceptance-1.0.md",stage/"TESTING.md")
        shutil.copyfile(ncpu_dir/"BUILD-PROVENANCE.json",stage/"NCPU-BUILD-PROVENANCE.json")
        files=sorted(f for f in stage.rglob("*") if f.is_file())
        (stage/"SHA256SUMS").write_text("".join(digest(f)+"  "+f.relative_to(stage).as_posix()+"\n" for f in files))
        stage.rename(dest)

def main():
    p=argparse.ArgumentParser()
    p.add_argument("--inputs",type=Path,required=True)
    p.add_argument("--ncpu",type=Path,required=True)
    p.add_argument("--sdk",type=Path,required=True)
    p.add_argument("--output",type=Path,required=True)
    a=p.parse_args()
    lock=json.loads((ROOT/"release/companion-lock.json").read_text())
    sha=subprocess.check_output(["git","-C",str(ROOT),"rev-parse","HEAD"],text=True).strip()
    assemble(lock,a.inputs,a.ncpu,a.sdk.resolve(),a.output,sha,ROOT/"docs/installation-1.0.md")
    print("Verified internal bundles; no publication")

if __name__=="__main__":
    main()
