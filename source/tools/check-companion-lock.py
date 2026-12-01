#!/usr/bin/env python3
"""Validate the frozen input lock and exact checkout; no keys or network."""
import argparse
import json
import re
import subprocess
from pathlib import Path

def require(ok, text):
    if not ok:
        raise SystemExit(text)

def load(path):
    return json.loads(path.read_text())

root = Path(__file__).resolve().parents[2]
lock = load(root / "release/companion-lock.json")
rows = lock["companions"]
require(lock["schema"] == 1 and len(rows) == 7, "expected seven companion archives")
require(len({r["slot"] for r in rows}) == len({r["artifact"] for r in rows}) == 7, "duplicate output slots")
require(len({r["id"] for r in rows}) == 6, "expected six independent companions")
for row in rows:
    require(re.fullmatch(r"[0-9a-f]{40}", row["commit"]), "non-exact pin")
    require(row["sdk"] in (lock["sdk_final"], lock["sdk_rc10"]), "unknown SDK")
    require(row["ci"] and all(type(i) is int and i > 0 for i in row["ci"]), "missing verified run references")
    require(row["artifact"].endswith(".zip") and "/" not in row["artifact"], "invalid artifact name")
stable, trial = [next(r for r in rows if r["slot"] == s) for s in ("nwp-stable", "nwp-spp-log")]
require(stable["id"] == trial["id"] and stable["version"] == trial["version"] == "1.0.0", "NWP alternatives must share ID/version")
require(stable["commit"] != trial["commit"] and not stable["alternative"] and trial["alternative"], "NWP isolation lost")
require(sum(r["alternative"] for r in rows) == 1, "unexpected alternative")
ncpu = load(root / "source/mod/mod.json")
require(ncpu["id"] == lock["ncpu"]["id"] and ncpu["version"] == lock["ncpu"]["version"], "NCPU metadata drift")

parser = argparse.ArgumentParser()
parser.add_argument("--matrix", action="store_true")
parser.add_argument("--slot")
parser.add_argument("--checkout", type=Path)
args = parser.parse_args()
if args.matrix:
    print(json.dumps({"include":[{k:r[k] for k in ("slot","repository","commit")} for r in rows]}, separators=(",",":")))
elif args.slot:
    require(args.checkout is not None, "checkout required")
    row = next((r for r in rows if r["slot"] == args.slot), None)
    require(row is not None, "unknown slot")
    base = args.checkout.resolve()
    head = subprocess.check_output(["git","-C",str(base),"rev-parse","HEAD"], text=True).strip()
    require(head == row["commit"], "checkout SHA mismatch")
    require(not subprocess.check_output(["git","-C",str(base),"status","--porcelain"], text=True), "dirty checkout")
    m = load(base / row["manifest"])
    require(all(m[k] == row[k] for k in ("id","version","name")), "manifest mismatch")
    require((base / row["handoff"]).is_file(), "handoff missing")
    print(row["slot"] + ": exact source/manifest verified")
else:
    print("Coordinated input lock verified (not a package signature)")
