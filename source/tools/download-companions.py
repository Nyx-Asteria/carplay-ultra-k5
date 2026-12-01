#!/usr/bin/env python3
"""Download exact signed Actions artifacts with the owner's authenticated gh.
No private signing keys needed. Never download a disposable build by name."""
import hashlib,json,subprocess,sys
from pathlib import Path
root=Path(__file__).resolve().parents[2]
dest=Path(sys.argv[1]).resolve()
lock=json.loads((root/"release/companion-lock.json").read_text())
for row in lock["companions"]:
    out=dest/row["slot"]
    out.mkdir(parents=True,exist_ok=True)
    archive=out/row["signed_archive_filename"]
    if not archive.exists():
        subprocess.run(["gh","run","download",str(row["ci"][0]),"--repo",row["repository"],
                        "--name",row["actions_artifact"],"--dir",str(out)],check=True)
    with archive.open("rb") as f:
        actual=hashlib.file_digest(f,"sha256").hexdigest()
    if actual!=row["signed_archive_sha256"]:
        raise SystemExit("Wrong signed archive: "+row["slot"])
    print(row["slot"]+": exact archive hash verified")
