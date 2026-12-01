import json
from pathlib import Path
root = Path(__file__).resolve().parents[1] / "mod"
settings = json.loads((root / "settings.json").read_text())["settings"]
expected = {"k5_integration": True, "suppress_stock_volume": True, "fm_discovery": False,
            "sxm_schema_test": False, "ultra_theme": True, "ultra_sidebars": True,
            "ultra_ui_sync": False, "diagnostic_logging": False}
assert len(settings) == len(expected)
assert {s["key"]: s["default"] for s in settings} == expected
assert all(s["type"] == "toggle" and s["apply"] == "restart" for s in settings)
startup = (root / "src/ioniq6/cpclimate/CpClimate.java").read_text()
for obsolete in ("parked_video", "video_audio", "suppress_stock_media", "VideoMessages.startEngine", "VideoUi.install", "new IapChannel"):
    assert obsolete not in startup, obsolete
assert "StableRuntime.clearExperimentalFlags(dir)" in startup
print("Stable settings and experimental entry-point checks passed")
