"""Check exact frozen companion manifests, not publication/signature status."""
import json
from pathlib import Path
root = Path(__file__).resolve().parents[2]
def load(path):
    return json.loads((root / path).read_text())
ncpu = load("source/mod/mod.json")
nwp = load(".nwp/nyx-wireless-projection/mod.json")
pps = load(".pps/mod.json")
assert ncpu["id"] == "nyx-carplay-ultra" and ncpu["version"] == "1.0.0"
assert ncpu["requires"] == [nwp["id"]] == ["nyx-wireless-projection"]
assert nwp["version"] == "1.0.0" and nwp["hmgapi"] == ncpu["hmgapi"] == ">=1.1.0"
assert "hmgapi.mods.wireless.api" in nwp["api"]["packages"]
assert any("DL322" in ([s["model"]] if isinstance(s["model"], str) else s["model"])
           and s["region"] == "USA" and s["firmware"] == "260507"
           and "hmgapi.wifi" in s.get("features", []) for s in nwp["system"])
assert pps["id"] == "phone-projection-scaling" and pps["version"] == "1.0.1"
scale = next(s for s in load(".pps/settings.json")["settings"] if s["key"] == "carplay_scale")
assert scale["default"] == "100" and scale["apply"] == "restart"
assert [s["value"] for s in scale["options"]] == [str(v) for v in range(50, 101, 5)]
print("Frozen companion manifest and scale contract verified")
