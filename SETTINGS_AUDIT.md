# Settings audit — stable 1.0 boundary

| Proposed setting | Proposed default | Policy |
|---|---|---|
| K5 Vehicle Integration | On | Climate and native vehicle services |
| CarPlay Volume Panel | On | Independent of Ultra/Sidebars; attempt independence of vehicle integration. Fail open to OEM if feedback unavailable |
| FM / HD Radio Discovery | Off | Catalog and subchannel discovery only; normal FM tune/seek remain |
| SiriusXM Integration | Off | Native entitled radio, catalog, mapping and metadata; no full-band tuning scan |
| CarPlay Ultra | On | Consolidated known-good profile |
| Ultra Sidebars | On | Themed display negotiation, dependent on Ultra |
| UI Synchronization | Off | Preserve validated existing behavior only; default off consistent with RC7; revisit after vehicle tests, no new theme features |
| Diagnostic Logging | Off | Single toggle for bounded asynchronous recording, USB export, startup, interrupted recovery, integrity; ordinary errors remain |

RC5 suppress_stock_volume preference is the historical behavior reference. Keep its safe foreground/connected/feedback-ready checks; do not consume stock keys. Disabled volume option should be defined precisely before implementation (OEM default vs both overlays). RC6 hardcodes suppression. Remove emergency seat arbitration and feedback switches only after a proven replacement. Retire forced theme and speculative feature toggles. Preserve latest parked video for internal test, no decision to ship. No manifest change yet. New IDs and legacy preference migration need explicit test; avoid enabling previously disabled experiments.

Cycle 2 implemented Ultra Sidebars and UI Sync gate/default on the historical settings file; other settings are intentionally not yet migrated. Native flags are cleared when disabled; legacy experimental UI Sync/area flags are withheld. No new theme behavior.

Cycle 5: CarPlay Volume Panel uses legacy suppress_stock_volume key, default on, restart required. Off disables volume backend and advertised audio accessory, not merely OEM popup suppression. With vehicle disabled, candidate schema retains only mapped audio and read-only Ultra variant if required. Classic phone acceptance remains a release gate. Follow-up native strict dynamic-schema requirement implemented; CI pending.

Cycle 8: FM / HD Radio Discovery default off implemented as fm_discovery. Reads OEM cached BSM and observed frequencies only, no active scan, HD subchannels pending. Independent of volume, ordinary FM tuning and seek. SiriusXM toggle remains schema-only until full integration is restored.

Cycle 9: retained sxm_schema_test preference key renamed SiriusXM Integration (experimental), default off; decoded asynchronous catalog and live metadata candidate. No numeric channel mapping or tune yet. Native source ownership independent of toggle.

Cycle 9 follow-up: explicit SXM source/tune now implemented on historical mode13/tuneDirect path with per-request live sub/skip/lock gating. Opaque catalog identifiers only; displayed number, Apple acceptance, actual tune and live metadata still vehicle validation. Default off.

Cycle 11: Diagnostic Logging default off added; one setting controls local session/startup spool and USB export, NCPU-LOGS. Exact event allowlist; no packet body. Remaining settings consolidation after logging integration; old parked video/media popup experiments still present.

Cycle 15: all eight public toggles implemented with original keys and agreed defaults. Removed parked video/audio and media OSD experiments from startup, preserved historical sources for internal research; legacy native flags cleared or patch withheld. Removed obsolete radio diagnostic page controls; single Diagnostic Logging switch remains. AirPlay not available in stable 1.0. UI Sync and SXM still opt-in, actual functionality requires vehicle acceptance. CI pending.
