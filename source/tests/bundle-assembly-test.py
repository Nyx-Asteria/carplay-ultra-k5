#!/usr/bin/env python3
"""Exercise production bundle assembler with real SDK signatures and synthetic archives."""
import copy,importlib.util,json,subprocess,sys,tempfile,zipfile
from pathlib import Path
root=Path(__file__).resolve().parents[2]
spec=importlib.util.spec_from_file_location("bundle",root/"source/tools/assemble-bundles.py")
b=importlib.util.module_from_spec(spec);spec.loader.exec_module(b)
sdk=Path(sys.argv[1]).resolve()
lock=json.loads((root/"release/companion-lock.json").read_text())
def sign(*args):
    return subprocess.check_output(["java","-cp",str(sdk/"lib/hmgapi-engine.jar"),"hmgapi.engine.Signing",*map(str,args)],text=True).strip()
def reject(fn, label):
    try: fn()
    except (ValueError,subprocess.CalledProcessError,FileNotFoundError): return
    raise AssertionError(label)
with tempfile.TemporaryDirectory() as tmp:
    w=Path(tmp);key=w/"key";sign("keygen",key)
    uuid=sign("uuid",str(key)+".pub");lock["expected_author_uuid"]=uuid
    inputs=w/"inputs";ncpu=w/"ncpu";ncpu.mkdir()
    def fixture(row,target):
        mod=w/("mod-"+row["slot"]);mod.mkdir()
        (mod/"mod.json").write_text(json.dumps({k:row[k] for k in ("id","version","name")}))
        if row["slot"]=="ncpu":
            (mod/"recipes").mkdir()
            (mod/"recipes/carplay-climate-m1.recipe").write_text("synthetic recipe")
            (mod/"hooks.jar").write_text("synthetic hooks")
        sign("sign",mod,key)
        target.parent.mkdir(parents=True,exist_ok=True)
        with zipfile.ZipFile(target,"w") as z:
            for f in mod.rglob("*"):
                if f.is_file(): z.write(f,f.relative_to(mod).as_posix())
        return b.digest(target)
    for row in lock["companions"]:
        row["signed_archive_sha256"]=fixture(row,inputs/row["slot"]/row["signed_archive_filename"])
    row=dict(lock["ncpu"],slot="ncpu",name="Nyx CarPlay Ultra")
    sha="a"*40
    hash_=fixture(row,ncpu/row["artifact"])
    import hashlib
    proof=dict(source_commit=sha,author_uuid=uuid,sdk_build=lock["sdk_final"],archive_sha256=hash_,
               recipe_sha256=hashlib.sha256(b"synthetic recipe").hexdigest(),
               hooks_sha256=hashlib.sha256(b"synthetic hooks").hexdigest())
    (ncpu/"BUILD-PROVENANCE.json").write_text(json.dumps(proof))
    guide=root/"docs/installation-1.0.md"
    out=w/"result";b.assemble(lock,inputs,ncpu,sdk,out,sha,guide)
    with zipfile.ZipFile(out/"Nyx-Complete-Bundle.zip") as z:
        assert len([n for n in z.namelist() if n.endswith(".zip")])==7
        assert not any("spp-log" in n for n in z.namelist())
        assert {"COMPATIBILITY.json","SHA256SUMS","INSTALLATION.md","CHANGELOG.md","TESTING.md"} <= set(z.namelist())
    with zipfile.ZipFile(out/"NCPU-Required-Bundle-1.0.0.zip") as z:
        assert {n for n in z.namelist() if n.endswith(".zip")}=={"nyx-carplay-ultra-1.0.0.zip","nyx-wireless-projection-1.0.0.zip"}
    assert len(list((out/"individual").glob("*.zip")))==7
    assert len(list((out/"internal-experimental").glob("*.zip")))==1
    reject(lambda:b.assemble(lock,inputs,ncpu,sdk,out,sha,guide),"overwrite")
    reject(lambda:b.assemble(lock,inputs,ncpu,sdk,w/"wrong-sha","b"*40,guide),"wrong source")
    wrong=copy.deepcopy(lock);wrong["companions"][0]["signed_archive_sha256"]="0"*64
    reject(lambda:b.assemble(wrong,inputs,ncpu,sdk,w/"wrong-hash",sha,guide),"wrong hash")
    wrong=copy.deepcopy(lock);wrong["expected_author_uuid"]="00000000-0000-8000-8000-000000000000"
    # Make proof agree, so cryptographic verification is exercised.
    (ncpu/"BUILD-PROVENANCE.json").write_text(json.dumps(dict(proof,author_uuid=wrong["expected_author_uuid"])))
    reject(lambda:b.assemble(wrong,inputs,ncpu,sdk,w/"wrong-author",sha,guide),"wrong signer")
    (ncpu/"BUILD-PROVENANCE.json").write_text(json.dumps(proof))
    stable,trial=lock["companions"][:2]
    (inputs/stable["slot"]/stable["signed_archive_filename"]).write_bytes((inputs/trial["slot"]/trial["signed_archive_filename"]).read_bytes())
    wrong=copy.deepcopy(lock);wrong["companions"][0]["signed_archive_sha256"]=trial["signed_archive_sha256"]
    reject(lambda:b.assemble(wrong,inputs,ncpu,sdk,w/"wrong-variant",sha,guide),"SPP substitution")
    bad=w/"bad.zip"
    with zipfile.ZipFile(bad,"w") as z:z.writestr("../escape","bad")
    target=w/"extract";target.mkdir()
    reject(lambda:b.extract_mod(bad,target),"path traversal")
    assert not (w/"escape").exists()
print("Bundle assembly signatures, exact membership, provenance and rejection tests passed")
