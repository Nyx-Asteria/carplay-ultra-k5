## 2026-12-15 — 1.0.1 recovery scope

Target DL322 USA 260903 and HMG-API >=1.1.0. Correct manifest; remove global whole-binary fingerprint startup gates, retaining individual native patch-site verification. Preserve API v2 and current features. Initialize diagnostics before compatibility checks; retain detailed logs, split folders, standardized short/long names and [Status]/[Warning]/[Error] Core messages; update SPARK manifest to match actual output. Restore hosted PPS. Move original acceptance/reliability work to 1.0.2; Ultra Sidebars remains hard gate before 1.1.0. No speculative feature fixes or publication.

# Nyx CarPlay Ultra — roadmap (2026-12-08)
Owner-approved planning. Published 1.0.0 is a permanently signed vehicle-testing candidate, not physical acceptance. Source manifest currently gates DL322 USA 260507; latest K5 firmware is the forward target, not yet verified. Preserve historical RC5 reconstruction and exact evidence below.

## 1.0.x — vehicle acceptance and reliability
- Test the published 1.0.0 NCPU/NWP pair on the latest K5 firmware; first verify exact firmware, manifest, maps, native fingerprints and recipe windows. If unsupported, obtain matching evidence and build a signed compatibility candidate before activation. No assumption of 260903 compatibility or commitment to older firmware maintenance.
- **Hard gate for 1.1.0: working Ultra Sidebars.** Stay on 1.0.x until physically confirmed. Test Classic fallback, generic/themed Ultra, reconnect and native return.
- Test existing climate, volume, FM/HD, SXM, Bose, odometer, fuel range, UI Sync and PPS/STBT coexistence; distinguish actual regression from untested reconstructed behavior. Use existing acceptance checklist and diagnostic exports.
- P1 projection loss: correlate NWP/NCPU logs, compare upstream Open-HMG Wireless, native UI/audio/silence versus active phone audio/video and navigation-only traffic. Suspected intentional inactivity/resource policy edge case, not proven. Isolate first teardown initiator; file upstream issue/PR with sanitized reproduction if established. No synthetic traffic or speculative timeout bypass.
- StartSession matched internal NWP/NCPU experiments (existing, disabled extension, event-driven candidate); validated reliability fixes eligible for 1.0.x. Preserve API v2, single writer and paired testing.
- Audit actual 1.0.0 log flooding and missing signals before redesign. No premature feature rewrite.

## 1.1.0 — feature development after sidebars pass
Radio and themes are primary feature priorities; scope may be reassessed after 1.0 tests.
- FM/HD: retain known tuning/seek/source switching; test reconstructed SIS/ID3/RDS, station logos and album art, cached station catalog. Finish ordinary FM first, then HD discovery and selection (HD1–HD4 where available), no proactive scans or guessed mapping.
- SiriusXM: test first with normal confirmed subscription/entitlement. Historical abnormal subscription behavior is a hypothesis, not a cause or authorization to bypass entitlement. Retain existing roadmap: correct ID/display-number mapping, direct tune/seek, eligible catalog, live metadata/art, favorites investigation. Change only what evidence shows remains broken.
- Bose: retain Centerpoint status, trace OEM toggle and confirm writable route/feedback using logs; no broader equalizer expansion planned.
- Themes: only after sidebars verified, resume center-display wallpapers/theme research and UI Sync validation; experimental controls stay opt-in. Virtual cluster negotiation only; do not claim wallpaper capability prematurely.
- Core climate: prioritize SYNC read/write and both front heated/ventilated seats, investigate wheel heat. Compare Core #525/#527 and existing seat/wheel commands against native implementation on exact K5 map; optional experimental climate and seat backend toggles default off, retain legacy fallback, no duplicate commands. No broad Core API migration approved.
- Fuel range has never worked on owner's vehicle: investigate K5 gasoline distance-to-empty hook, data source, encoding and schema; retain odometer.
- Vehicle app: user-invoked Discover Applications button in Shortcuts; NCPU discovers enabled non-stock apps with launchable activities via PackageManager, no app-side registration. Retain Home, Vehicle Settings, HMG-API; add Engineering/Dealer only after verifying same launch method as standalone Menus mod, respecting OEM access restrictions. Comfort and future Brake Indicator fork/other launchable apps discovered automatically when present. Stable IDs, exclude service-only/disabled/uninstalled apps, verify safe schema refresh or reconnect.
- Adjusted Mileage below OEM odometer: user editable independent reading, persist offset and last valid OEM sample; increment by OEM delta including startup catch-up (5000→5497, adjusted 2000→2497). Never write OEM odometer; handle invalid/decreasing samples and cluster replacement explicitly. Local persistence, unit consistency, atomic updates. Numeric entry feasibility to verify.
- Oil Change Tracker in Vehicle app: user-configurable last service mileage and interval/goal, remaining mileage, reset; use adjusted mileage if enabled otherwise OEM. Verify actual CarPlay controls.
- Notifications are included in 1.1.0: investigate CPUL notification list/badge/dismissal and whether transient banners exist. NCPU hardcodes integrations using useful state/event APIs we implement in our own Comfort and STBT, not a universal notification API. Comfort automatic confirmed adjustments, STBT route-level delivery/failure, NCPU meaningful vehicle/audio events (Centerpoint), maintenance reminders. No Canvas/NWP notifications. Per-category preferences in Vehicle app Notifications page; deduplicate, meaningful state transitions only, no diagnostic spam, missing companion gracefully unavailable. Companion APIs separately coordinated, no NCPU dependency for them.
- Settings: retain eight current Core toggles plus two experimental Core climate/seat toggles; user-facing discovery, adjusted mileage, maintenance and notification preferences in Vehicle app. No standalone NCPU settings APK. Validate numeric entry and dynamic schema limits before choosing implementation.
- Logging: single opt-in Diagnostic Logging toggle; concise HMG-API activity feed with [Status], [Warning], [Error] and stable error codes, meaningful transitions rather than polling/protocol dumps. More useful statuses acceptable. Detailed local logs bounded, expiring, clear previous cold-boot logs, manual USB export, no secrets; audit 1.0.0 evidence first. Coordinate timestamps/builds/session IDs across NWP/STBT.
- Distribution: only independently signed NCPU package going forward. Preserve historical bundles/assets; SPARK manifests, future collections and USB tooling handle bundling. Maintain required NWP relationship; simplify future CI to exact-source build/sign/verify/publish independently, explicit release authorization. No release workflow edits in this planning checkpoint.

## 1.1.5 — coordinated optional CPI adoption
NCPU INFO contributions (SETUP/vehicle stream remains with NCPU unless actual overlap requires coordination), NWP Identity/StartSession, PPS scaling/INFO. CPI 1.0.0 independently developed; no 1.1.0 dependency. Single native writer, capability preflight, optional legacy paths and safe rollback/restart. No mandatory CPI dependency. Comfort/STBT not CPI consumers unless evidence changes. FileTransfer research now belongs to CPI; preserve existing NCPU archived source/tests and provenance, no speculative activation or assumed theme role.

## Deferred
Parked AirPlay audio/video after 1.1, dependent on codec plugin; preserve historical experiments and ParkCast/CPUL/EV6 references. No iAP/HID activation, broader audio controls or physical cluster weather/theme implementation committed to 1.1.

## Historical 1.0 reconstruction roadmap (2026-11-30; superseded where above differs)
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
