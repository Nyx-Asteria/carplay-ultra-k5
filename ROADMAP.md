# NCPU 1.0 roadmap — owner-approved scope
Target 2022 Kia K5 EX USA DL322 Gen5W_M, Android 4.4.2 ARMv7, 1920x720, firmware 260507, HMG-API 1.1.0/Nemesis 1.17.1. 260903 future evidence-only. Public release 1.0.0 only after vehicle acceptance; commit-identified internal artifacts, no RC train. Minor family branches 1.0, 1.1, etc.

| Workstream | Weight | Acceptance |
|---|---:|---|
| Source audit | 10% | Provenance and per-subsystem decision |
| Repository/NWP integration | 10% | New ID safe migration, verified API v2 and single serializer |
| Projection/Ultra Sidebars | 20% | Fresh and existing pairing, Classic fallback, reconnect, native apps, Siri, virtual cluster; P1 exit-to-native projection-loss investigation |
| Climate/vehicle | 15% | RC5 known-good behavior, driver/passenger seats and temps, physical feedback, retained Home/HMG-API/Vehicle settings shortcuts (where resolvable), no Nemesis shortcut |
| Independent volume | 10% | Classic, Ultra no sidebars, full Ultra; native UI outside CarPlay, safe fallback |
| Radio/audio/Bose | 20% | Preserve tuning/seek/source switch, restore FM metadata, discovery, correct SXM ID mapping/metadata, HD and Bose |
| Settings/logging/research | 10% | Eight proposed toggles, bounded single-switch logging/export, provenance of deferred work |
| Final regression/package | 5% | Exact companion pins, native ownership, signed package, migration and rollback, test report |

Owner correction: RC5-era behavior was preferred; later radio and SXM source switching worked relatively well. Manual tune/seek never really regressed; FM metadata regressed, channel discovery incomplete, SXM channel mismatch and absent metadata; HD/Bose incomplete. Retain newest effective subsystem code selectively. Do not claim RC5 release notes prove every feature on vehicle.

Theme feature freeze: sidebars and known-good negotiation are release priorities; no new wallpaper/theme functionality in 1.0.0. Research permitted outside production. FileTransfer relocates from WCP to NCPU research, default inactive, no unknown capabilities. AirPlay final implementation insufficiently tested, preserve for isolated internal tests with Park interlock. Shared INFO ownership future 1.1 coordination; PPS standalone must remain independent.

Release gate: exact NWP contract, no overlapping recipes, all advertised controls validated or withheld, Classic fallback, projection/reconnect, PPS/STBT, diagnostics USB export, privacy, signature and migration. No publication on this checkpoint. Permanent author UUID is e3d2f300-2896-8a8b-ad51-107fa116267d (replaces historical d515981b-afc8-8230-ae0f-62d32de366bc). 

Owner-approved (2026-11-30) high-priority cross-package investigation: projection loss with inactive iPhone media, native audio or silence. Test navigation-only traffic, correlate NCPU/NWP/STBT diagnostics and isolate teardown initiator. See [investigation](docs/projection-loss-investigation.md). No unverified idle workaround; no version rename.

Cycle 6 companion contract: NWP 1.0 original API v2 and RC6 StartSession preparation, no event-driven redesign in 1.0.x. Matched internal 1.1.0-StS-log deferred until 1.1 workstream; independent request switch only for future comparison. PPS 1.0.1 supports new and legacy Ultra IDs. New package identity and final HMG-API SDK floor implemented; runtime integration and staged native payload provenance remain release gates.

Owner scope update (2026-11-30): remove Nemesis shortcut for 1.0.0; retain manifest-confirmed explicit HMG-API MainActivity entry and validate actual launch/return while parked. Engineering Mode activities are an investigation/test item only, no advertised shortcut or assumed accessibility; respect existing OEM access restrictions. Not a release gate by itself. See HANDOFF.md.

Cycle 15: eight-setting stable boundary implemented; old AirPlay/iAP/HID activation paths disabled, OEM media popup retained, old radio diagnostics button removed. Preserve research at RC12-final and 74ec1ec, no runtime AirPlay until isolated later testing. FileTransfer research relocation remains outstanding. Diagnostic-only all-features-off and PPS ownership audit still required.

Cycle 15 follow-up: six FileTransfer helpers and six original tests preserved under research/filetransfer, outside production module, with original WCP blob IDs and GPL provenance. No runtime activation, no unknown stream admission. Future integration only on evidence; no 1.0 release dependency.

Cycle 16: owner-approved PPS ownership resolution, scaling-only native mode when NCPU enabled with vehicle/volume/Ultra disabled. No VSP or alternate displays; diagnostic-only observations supported. Explicit mode snapshot and strict scale parser; standalone PPS when NCPU disabled after restart. Runtime phone and scaling acceptance still required.

Cycle 16 follow-up: CI pins frozen NWP 4fff2f4 and PPS b8bffca; actual API/ownership tests and manifest contracts, no companion changes. Require physical combined/standalone testing at 50/75/100%, restart transitions and diagnostic-only mode. Incompatible NCPU preflight or patch failure still means explicit disable/restart for standalone PPS.

Cycle 19: independent signing, exact artifact reuse and two approved bundles; NCPU required two mods, Nyx Complete seven stable mods, SPP separate internal alternative. Auxiliary stream bounded ownership implemented pending CI. Final acceptance checklist in docs/vehicle-acceptance-1.0.md; all vehicle items untested. No public release until acceptance and explicit authorization.
